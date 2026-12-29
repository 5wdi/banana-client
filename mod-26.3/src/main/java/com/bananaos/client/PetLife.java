package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** One pet and what it is up to. It walks by itself here, as the game never ticks a mob that isn't in the world. */
public final class PetLife {
	private static final RandomSource RANDOM = RandomSource.create();
	/** Further away than this it is brought back at once. */
	private static final double TOO_FAR = 12;
	private static final double TOO_HIGH = 8;
	/** What it can step onto without a jump. */
	private static final double STEP = 0.6;
	/** Just enough for a whole block. */
	private static final double JUMP = 0.51;
	/** Places around the player to appear at: to the side and to the back. */
	private static final double[][] PLACES = {{1.5, 0.4}, {-1.5, 0.4}, {0, 1.6}, {1.2, -1.2}, {-1.2, -1.2}, {0, -1.7}, {0.8, 0}, {-0.8, 0}, {0, 0}};

	final Pets.Kind kind;
	final LivingEntity mob;
	/** Whether its owner is still around with it. Set every tick by {@link Pets}. */
	boolean wanted;
	@Nullable
	private Player owner;
	/** 1 or -1: on which side of its owner it walks. */
	private int side;

	private float size;
	private float sizeOld;
	/** From 0 to 1 while it appears. */
	private float grown;
	private float grownOld;
	/** There is no room for it near its owner right now. */
	private boolean away = true;
	private int nextTry;

	private double speedX;
	private double speedY;
	private double speedZ;
	private boolean onGround;
	private boolean going;
	private int stuck;
	/** Ticks it has been standing on another floor than its owner. */
	private int apart;
	private int nextHop;
	private double hopX;
	private double hopZ;
	/** The last hop ended against something, so the next one is higher. */
	private boolean bumped;
	/** Where it strolls to while its owner stands still. */
	@Nullable
	private Vec3 stroll;
	private int nextStroll = 100;

	private int nextLook = 60;
	private int lookAround;
	private float lookYaw;
	private float lookPitch;

	PetLife(Pets.Kind kind, LivingEntity mob, UUID owner) {
		this.kind = kind;
		this.mob = mob;
		this.side = (owner.hashCode() & 1) == 0 ? 1 : -1;
	}

	boolean isShown() {
		return !this.away && this.owner != null && !this.owner.isInvisible() && !this.owner.isSpectator();
	}

	// --- every tick ---

	void tick(Player owner, float share) {
		this.owner = owner;
		this.sizeOld = this.size;
		this.size = this.size == 0 ? share : this.size + (share - this.size) * 0.3F;
		this.sizeOld = this.sizeOld == 0 ? this.size : this.sizeOld;
		this.grownOld = this.grown;
		this.grown = Math.min(1F, this.grown + 0.14F);
		LivingEntity mob = this.mob;
		mob.tickCount++;
		remember(mob);

		double far = Math.hypot(owner.getX() - mob.getX(), owner.getZ() - mob.getZ());
		if (this.away || far > TOO_FAR || Math.abs(owner.getY() - mob.getY()) > TOO_HIGH || this.stuck > 50 && far > 3 || this.apart > 60) {
			this.come(owner);
			if (this.away) {
				return;
			}
			far = Math.hypot(owner.getX() - mob.getX(), owner.getZ() - mob.getZ());
		}
		this.apart = !this.going && owner.onGround() && Math.abs(owner.getY() - mob.getY()) > 2.5 ? this.apart + 1 : 0;
		double x = mob.getX();
		double z = mob.getZ();
		boolean wasOnGround = this.onGround;
		if (this.kind.moves == Pets.Moves.FLY) {
			this.fly(owner);
		} else {
			this.walk(owner, far);
		}
		double movedX = mob.getX() - x;
		double movedZ = mob.getZ() - z;
		float moved = (float) Math.hypot(movedX, movedZ);
		this.stuck = this.going && moved < 0.02F ? this.stuck + 1 : 0;
		this.look(owner, movedX, movedZ, moved);
		// Short legs take more steps.
		boolean walks = this.kind.moves != Pets.Moves.HOP;
		mob.walkAnimation.update(walks ? Math.min(1F, moved * 4F / Mth.sqrt(Math.max(0.1F, this.scale(1F)))) : 0F, 0.4F, 1F);
		animate(mob, moved > 0.02F, wasOnGround && !this.onGround, !wasOnGround && this.onGround);
	}

	/** Where it was, so the frames in between can be worked out. */
	private static void remember(LivingEntity mob) {
		mob.setOldPosAndRot();
		mob.yBodyRotO = mob.yBodyRot;
		mob.yHeadRotO = mob.yHeadRot;
	}

	/** How much smaller or bigger than usual it is. */
	private float scale(float partial) {
		return this.kind.limit() * Mth.lerp(partial, this.sizeOld, this.size);
	}

	/** The room it needs. A bit less than it looks like, so it fits through doors. */
	private AABB box(double x, double y, double z) {
		float scale = this.scale(1F);
		double half = Mth.clamp(this.mob.getBbWidth() * scale, 0.1F, 0.6F) / 2;
		return new AABB(x - half, y, z - half, x + half, y + Mth.clamp(this.mob.getBbHeight() * scale, 0.1F, 0.85F), z + half);
	}

	private Vec3 collide(Vec3 move, AABB box) {
		return Entity.collideBoundingBox(this.mob, move, box, this.mob.level(), List.of());
	}

	private boolean wet(double x, double y, double z) {
		return !this.mob.level().getFluidState(BlockPos.containing(x, y, z)).isEmpty();
	}

	/** Appears next to its owner, if there is room. While its owner is high up in the air it stays away. */
	private void come(Player owner) {
		if (this.nextTry-- > 0) {
			return;
		}
		boolean flies = this.kind.moves == Pets.Moves.FLY;
		float yaw = owner.getYRot() * Mth.DEG_TO_RAD;
		for (double[] place : PLACES) {
			double right = place[0] * this.side;
			double x = owner.getX() - Mth.cos(yaw) * right + Mth.sin(yaw) * place[1];
			double z = owner.getZ() - Mth.sin(yaw) * right - Mth.cos(yaw) * place[1];
			for (int up = 0; up < 2; up++) {
				double y = owner.getY() + (flies ? 1.2 : 0.01) + up;
				AABB box = this.box(x, y, z);
				if (!this.mob.level().noBlockCollision(this.mob, box)) {
					continue;
				}
				if (!flies) {
					double down = this.collide(new Vec3(0, -6, 0), box).y;
					if (down <= -5.99 && !this.wet(x, y, z)) {
						continue;
					}
					y += this.wet(x, y, z) ? 0 : down;
				}
				this.appear(x, y, z, owner);
				return;
			}
		}
		this.away = true;
		this.nextTry = 8;
	}

	private void appear(double x, double y, double z, Player owner) {
		LivingEntity mob = this.mob;
		mob.setPos(x, y, z);
		float yaw = yaw(owner.getX() - x, owner.getZ() - z);
		mob.setYRot(yaw);
		mob.setXRot(0F);
		mob.yBodyRot = yaw;
		mob.yHeadRot = yaw;
		remember(mob);
		mob.walkAnimation.stop();
		this.away = false;
		this.grown = 0F;
		this.grownOld = 0F;
		this.speedX = 0;
		this.speedY = 0;
		this.speedZ = 0;
		this.stuck = 0;
		this.apart = 0;
		this.going = false;
		this.stroll = null;
	}

	private static float yaw(double x, double z) {
		return (float) Math.toDegrees(Mth.atan2(z, x)) - 90F;
	}

	/** Now and then it goes somewhere else near its owner, mostly where they can see it. */
	private void strolls(Player owner) {
		if (this.stroll != null && owner.distanceToSqr(this.stroll) > 3.5 * 3.5) {
			this.stroll = null;
		}
		if (--this.nextStroll <= 0) {
			this.nextStroll = 120 + RANDOM.nextInt(200);
			double angle = (owner.getYRot() + (RANDOM.nextFloat() - 0.5F) * 150F) * Mth.DEG_TO_RAD;
			double away = 1.7 + RANDOM.nextFloat();
			this.stroll = owner.position().add(-Math.sin(angle) * away, 0, Math.cos(angle) * away);
			this.going = true;
		}
	}

	/** The spot beside its owner. */
	private Vec3 beside(Player owner, double right, double front) {
		float yaw = owner.getYRot() * Mth.DEG_TO_RAD;
		right *= this.side;
		return owner.position().add(-Mth.cos(yaw) * right - Mth.sin(yaw) * front, 0, -Mth.sin(yaw) * right + Mth.cos(yaw) * front);
	}

	private void walk(Player owner, double far) {
		LivingEntity mob = this.mob;
		this.strolls(owner);
		Vec3 goal = this.stroll != null ? this.stroll : this.beside(owner, 1.4, -0.5);
		double x = goal.x - mob.getX();
		double z = goal.z - mob.getZ();
		double left = Math.hypot(x, z);
		if (this.going) {
			if (left < 0.4 || this.stuck > 12 && far < 3) {
				this.going = false;
				this.nextStroll = Math.max(this.nextStroll, 60);
			}
		} else if (far > 3 || far < 0.7) {
			this.going = true;
			this.stroll = null;
		}

		boolean wet = this.wet(mob.getX(), mob.getY() + 0.2, mob.getZ());
		double pace = this.going ? Math.min(left, this.stroll != null ? 0.11 : Math.min(0.75, 0.07 + 0.11 * left) * (wet ? 0.7 : 1)) : 0;
		double toX = left < 0.001 ? 0 : x / left * pace;
		double toZ = left < 0.001 ? 0 : z / left * pace;
		if (this.kind.moves == Pets.Moves.HOP && !wet) {
			if (!this.onGround) {
				// It can't turn in the air.
				toX = this.hopX;
				toZ = this.hopZ;
			} else if (pace > 0 && --this.nextHop <= 0) {
				this.nextHop = far > 4 ? 1 : 2 + RANDOM.nextInt(5);
				this.speedY = this.bumped ? JUMP : 0.3;
				this.bumped = false;
				this.onGround = false;
				// Not so far that it lands behind where it wants to be.
				double push = Math.min(1.4, left / 6 / pace);
				toX *= push;
				toZ *= push;
				this.hopX = toX;
				this.hopZ = toZ;
				this.speedX = toX;
				this.speedZ = toZ;
			} else {
				toX = 0;
				toZ = 0;
			}
		}
		double grip = this.onGround || wet ? 0.45 : 0.2;
		this.speedX += (toX - this.speedX) * grip;
		this.speedZ += (toZ - this.speedZ) * grip;
		this.speedY = wet ? Math.min(0.12, this.speedY + 0.05) : (this.speedY - 0.08) * 0.98;
		this.move(wet);
	}

	/** Moves as far as the blocks let it, up a step or with a jump when something is in the way. */
	private void move(boolean wet) {
		LivingEntity mob = this.mob;
		AABB box = this.box(mob.getX(), mob.getY(), mob.getZ());
		Vec3 wanted = new Vec3(this.speedX, this.speedY, this.speedZ);
		Vec3 moved = this.collide(wanted, box);
		boolean landed = this.speedY < 0 && moved.y > this.speedY + 1.0E-5;
		boolean blocked = blocked(wanted, moved);
		if (blocked && (this.onGround || landed || wet)) {
			Vec3 up = this.collide(new Vec3(0, STEP, 0), box);
			AABB above = box.move(up);
			Vec3 along = this.collide(new Vec3(this.speedX, 0, this.speedZ), above);
			if (along.horizontalDistanceSqr() > moved.horizontalDistanceSqr() + 1.0E-6) {
				Vec3 down = this.collide(new Vec3(0, -up.y, 0), above.move(along));
				moved = new Vec3(along.x, up.y + down.y, along.z);
				blocked = blocked(wanted, moved);
				landed = true;
			}
		}
		mob.setPos(mob.getX() + moved.x, mob.getY() + moved.y, mob.getZ() + moved.z);
		this.onGround = landed;
		if (landed || this.speedY > 0 && moved.y < this.speedY - 1.0E-5) {
			this.speedY = 0;
		}
		if (blocked) {
			this.speedX = moved.x;
			this.speedZ = moved.z;
			this.bumped = true;
			if (this.going && landed && this.kind.moves == Pets.Moves.WALK) {
				this.speedY = JUMP;
			}
		}
	}

	private static boolean blocked(Vec3 wanted, Vec3 moved) {
		return Math.abs(wanted.x - moved.x) > 1.0E-5 || Math.abs(wanted.z - moved.z) > 1.0E-5;
	}

	/** Hovers near a shoulder of its owner. */
	private void fly(Player owner) {
		LivingEntity mob = this.mob;
		this.strolls(owner);
		if (this.stroll != null && this.nextStroll < 40) {
			// It doesn't stay in front of you for long.
			this.stroll = null;
		}
		Vec3 goal = this.stroll != null ? this.stroll : this.beside(owner, 1.1, 0.25);
		double x = goal.x - mob.getX();
		double y = goal.y + owner.getBbHeight() * 0.7 + 0.12 * Math.sin(mob.tickCount / 9.0) - mob.getY();
		double z = goal.z - mob.getZ();
		double left = Math.sqrt(x * x + y * y + z * z);
		this.going = left > 1.5;
		double pace = Math.min(this.stroll != null ? 0.15 : 0.9, left * 0.22) / Math.max(0.001, left);
		this.speedX += (x * pace - this.speedX) * 0.35;
		this.speedY += (y * pace - this.speedY) * 0.35;
		this.speedZ += (z * pace - this.speedZ) * 0.35;
		Vec3 wanted = new Vec3(this.speedX, this.speedY, this.speedZ);
		Vec3 moved = this.collide(wanted, this.box(mob.getX(), mob.getY(), mob.getZ()));
		mob.setPos(mob.getX() + moved.x, mob.getY() + moved.y, mob.getZ() + moved.z);
		if (blocked(wanted, moved)) {
			// Over or under what is in the way.
			this.speedX = moved.x;
			this.speedZ = moved.z;
			this.speedY += y < 0 ? -0.08 : 0.08;
		}
	}

	/** Turns to where it goes, or to its owner while it stands. Sometimes it looks around instead. */
	private void look(Player owner, double movedX, double movedZ, float moved) {
		LivingEntity mob = this.mob;
		boolean moves = moved > (this.kind.moves == Pets.Moves.FLY ? 0.07F : 0.025F);
		double x = owner.getX() - mob.getX();
		double z = owner.getZ() - mob.getZ();
		float wantedYaw = mob.yHeadRot;
		float wantedPitch = 0F;
		if (--this.nextLook <= 0) {
			this.nextLook = 70 + RANDOM.nextInt(110);
			if (RANDOM.nextInt(5) < 2) {
				this.lookAround = 25 + RANDOM.nextInt(30);
				this.lookYaw = mob.yBodyRot + (RANDOM.nextFloat() - 0.5F) * 130F;
				this.lookPitch = (RANDOM.nextFloat() - 0.5F) * 35F;
			}
		}
		this.lookAround--;
		if (moves) {
			wantedYaw = yaw(movedX, movedZ);
			mob.yBodyRot = Mth.rotLerp(0.35F, mob.yBodyRot, wantedYaw);
		} else {
			if (this.lookAround > 0) {
				wantedYaw = this.lookYaw;
				wantedPitch = this.lookPitch;
			} else if (x * x + z * z > 0.04) {
				double y = owner.getEyeY() - mob.getY() - this.kind.tall * this.scale(1F) * 0.8;
				wantedYaw = yaw(x, z);
				wantedPitch = Mth.clamp((float) -Math.toDegrees(Mth.atan2(y, Math.sqrt(x * x + z * z))), -40F, 35F);
			}
			if (Math.abs(Mth.wrapDegrees(wantedYaw - mob.yBodyRot)) > 45F) {
				mob.yBodyRot = Mth.rotLerp(0.15F, mob.yBodyRot, wantedYaw);
			}
		}
		float head = Mth.rotLerp(0.3F, mob.yHeadRot, wantedYaw);
		mob.yHeadRot = mob.yBodyRot + Mth.clamp(Mth.wrapDegrees(head - mob.yBodyRot), -70F, 70F);
		mob.setYRot(mob.yBodyRot);
		mob.setXRot(mob.getXRot() + (wantedPitch - mob.getXRot()) * 0.25F);
	}

	// --- small movements ---

	/** One tick of what some mobs do on their own. Which ones have what is different between Minecraft versions. */
	public static void animate(LivingEntity mob, boolean moves, boolean jumped, boolean landed) {
		int tick = mob.tickCount;
		switch (mob) {
			case Bat bat -> bat.flyAnimationState.startIfStopped(tick);
			case Breeze breeze -> breeze.idle.startIfStopped(tick);
			case Camel camel -> {
				if (tick % 130 == 1) {
					camel.idleAnimationState.start(tick);
				}
			}
			case CopperGolem golem -> {
				if (tick % 220 == 90) {
					golem.getIdleAnimationState().start(tick);
				}
			}
			case Sniffer sniffer -> {
				if (tick % 240 == 100 && !moves) {
					sniffer.sniffingAnimationState.start(tick);
				} else if (tick % 240 == 120 || moves) {
					sniffer.sniffingAnimationState.stop();
				}
			}
			case Frog frog -> {
				if (jumped) {
					frog.jumpAnimationState.start(tick);
				} else if (landed) {
					frog.jumpAnimationState.stop();
				}
				if (tick % 200 == 80 && !moves) {
					frog.croakAnimationState.start(tick);
				} else if (tick % 200 == 140 || moves) {
					frog.croakAnimationState.stop();
				}
			}
			case Rabbit rabbit -> {
				if (jumped) {
					rabbit.idleHeadTiltAnimationState.stop();
					rabbit.hopAnimationState.start(tick);
				} else if (landed) {
					rabbit.hopAnimationState.stop();
				} else if (tick % 200 == 80 && !moves) {
					rabbit.idleHeadTiltAnimationState.start(tick);
				}
			}
			case Axolotl axolotl -> {
				axolotl.onGroundAnimator.tick(true);
				axolotl.inWaterAnimator.tick(false);
				axolotl.movingAnimator.tick(moves);
			}
			case AbstractCubeMob cube -> {
				cube.oSquish = cube.squish;
				cube.targetSquish = jumped ? 1F : landed ? -0.5F : cube.targetSquish * 0.6F;
				cube.squish += (cube.targetSquish - cube.squish) * 0.5F;
			}
			case Parrot parrot -> {
				parrot.oFlap = parrot.flap;
				parrot.oFlapSpeed = parrot.flapSpeed;
				parrot.flapSpeed = 1F;
				parrot.flap += 1.6F;
			}
			case Chicken chicken -> {
				chicken.oFlap = chicken.flap;
				chicken.oFlapSpeed = chicken.flapSpeed;
				chicken.flapSpeed = Mth.clamp(chicken.flapSpeed + (jumped ? 1F : -0.1F), 0F, 1F);
				chicken.flap += 1.6F * chicken.flapSpeed;
			}
			default -> {
			}
		}
	}

	// --- drawing ---

	/** What the game needs to draw a mob, without its name, fire and the like. */
	public static EntityRenderState state(LivingEntity mob, float partial) {
		EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(mob, partial);
		state.nameTag = null;
		state.scoreText = null;
		state.leashStates = null;
		state.displayFireAnimation = false;
		state.outlineColor = 0;
		return state;
	}

	void draw(PoseStack pose, SubmitNodeCollector collector, CameraRenderState view, Vec3 camera, float partial) {
		float grown = Mth.lerp(partial, this.grownOld, this.grown);
		float scale = this.scale(partial) * grown * (2F - grown);
		Level level = this.mob.level();
		if (scale <= 0.001F || !(level instanceof ClientLevel world)) {
			return;
		}
		Vec3 at = this.mob.getPosition(partial);
		EntityRenderState state = state(this.mob, partial);
		// The game would look where its eyes are at its real size, and that may be inside the ceiling.
		int light = Compat.light(world, BlockPos.containing(at.x, at.y + 0.3, at.z));
		state.lightCoords = this.kind.bright ? light & 0xFFFF0000 | 0xF0 : light;
		List<EntityRenderState.ShadowPiece> shadow = List.copyOf(state.shadowPieces);
		state.shadowPieces.clear();

		// One of its own, so nothing is left behind on the game's when a mob can't be drawn.
		PoseStack own = new PoseStack();
		own.mulPose(new Matrix4f(pose.last().pose()));
		own.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
		if (!shadow.isEmpty()) {
			collector.submitShadow(own, state.shadowRadius * scale, shadow);
		}
		own.scale(scale, scale, scale);
		EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.submit(state, view, 0, 0, 0, own, collector);
	}
}

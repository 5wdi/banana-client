package com.bananaos.client;

import com.bananaos.BananaOs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Where the cat is: it lives on your head, visits a shoulder now and then, sits in your arms while you hold it, and
 * stays where you sat it down. Others with Banana Client see it in the same place, see {@link OtherCats}.
 */
public final class CatLife {
	public enum Place {
		HEAD, SHOULDER, ARMS, GROUND
	}

	/** Seconds a hop from one place to another takes. */
	private static final float HOP = 0.6F;
	/** How long it is petted for each time, in milliseconds. */
	private static final long PET = 1500;
	/** Further away than this it comes back by itself. */
	private static final double TOO_FAR = 48;
	private static final double REACH = 4.5;
	private static final RandomSource RANDOM = RandomSource.create();
	private static final SoundEvent PURR = SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace("entity.cat.purr"));
	private static final SoundEvent HAPPY = SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace("entity.cat.purreow"));

	/** Where a cat is and what it does there: yours, or that of somebody else. */
	static class Cat {
		Place from = Place.HEAD;
		Place to = Place.HEAD;
		/** 1 for the left shoulder and -1 for the right one. */
		int side = 1;
		/** Where it sits in the world. */
		Vec3 spot = Vec3.ZERO;
		float facing;
		private long hoppedAt = Util.getMillis() - 5000;
		/** How long it had been on the head when it left. */
		private float before;
		final CatBody.Rest rest = new CatBody.Rest();

		long hoppedAt() {
			return this.hoppedAt;
		}

		void hoppedAt(long time) {
			this.hoppedAt = time;
		}

		/** How much it is being petted, from 0 to 1. */
		float petted() {
			return 0F;
		}

		boolean hopping() {
			return Util.getMillis() - this.hoppedAt() < HOP * 1000;
		}

		void hop(Place place, long now) {
			if (this.to == Place.HEAD) {
				this.before = this.since();
			}
			this.from = this.to;
			this.to = place;
			this.hoppedAt(now);
			if (place == Place.SHOULDER) {
				this.side = RANDOM.nextBoolean() ? 1 : -1;
			} else if (place == Place.GROUND) {
				this.rest.start(now);
			}
		}

		private float hopped() {
			return Cosmetics.ease((Util.getMillis() - this.hoppedAt()) / 1000F, 0F, HOP);
		}

		/** How much of it is at a place, from 0 to 1. */
		float at(Place place) {
			float there = this.hopped();
			return (this.to == place ? there : 0F) + (this.from == place ? 1F - there : 0F);
		}

		/** Whether it is out in the world, or on its way there or back, and not on the player. */
		boolean inWorld() {
			return this.to == Place.GROUND || this.from == Place.GROUND && this.hopping();
		}

		/** How high it is in the air: 0 while sitting somewhere, 1 in the middle of a hop. */
		float air() {
			return Mth.sin(this.hopped() * (float) Math.PI);
		}

		boolean hoppingBy(Place place) {
			return this.from == place || this.to == place;
		}

		/** Seconds since it came to where it is now. */
		private float since() {
			return (Util.getMillis() - this.hoppedAt()) / 1000F;
		}

		/** Adds what it does on the head and on the ground. What it did where it left fades out while it hops. */
		void act(CatBody.Mood mood) {
			CatBody.routine(mood, this.to == Place.HEAD ? this.since() : this.before, this.at(Place.HEAD));
			if (this.inWorld()) {
				this.rest.apply(mood, this.to == Place.GROUND ? Util.getMillis() : this.hoppedAt(), this.at(Place.GROUND));
			}
			// In your arms it lies still. While it hops, what it did fades out.
			CatBody.act(mood, this.to == Place.ARMS ? 0F : this.since(), this.to == Place.ARMS ? 0F : this.at(this.to));
		}

		/** Where it is out in the world, on its way between its player and its seat. */
		Vec3 position(Vec3 feet, boolean throughYourEyes) {
			Place other = this.to == Place.GROUND ? this.from : this.to;
			// Through your own eyes it comes from below, or it would jump right through them.
			Vec3 player = feet.add(0, throughYourEyes ? 0.7 : other == Place.HEAD ? 1.9 : other == Place.SHOULDER ? 1.45 : 1.05, 0);
			return player.lerp(this.spot, this.at(Place.GROUND)).add(0, 0.45 * this.air(), 0);
		}
	}

	static final Cat YOURS = new Cat() {
		@Override
		long hoppedAt() {
			return hoppedAt;
		}

		@Override
		void hoppedAt(long time) {
			hoppedAt = time;
		}

		@Override
		float petted() {
			return CatLife.petted();
		}
	};

	private static boolean held;
	private static long hoppedAt = Util.getMillis() - 5000;
	/** When it wants to go somewhere else by itself. */
	private static long restless = Util.getMillis() + 22_000;

	/** The world it sits in. */
	@Nullable
	private static Level world;

	private static long pettedFrom;
	private static long pettedUntil;
	private static long nextHeart;
	private static long nextPurr;

	private CatLife() {
	}

	public static boolean hasCat() {
		return Modules.BANANAS.isOn() || Modules.JAKES_CAT.isOn() || Modules.FIVES_CAT.isOn();
	}

	public static boolean isHeld() {
		return held;
	}

	/** Whether it was sat down somewhere. */
	public static boolean isSitting() {
		return YOURS.to == Place.GROUND;
	}

	/** Picks the cat up or puts it back on your head; without a cat there is nothing to pick up. */
	public static boolean pickUp() {
		if (!hasCat()) {
			held = false;
			return false;
		}
		held = !held;
		if (held) {
			Pets.letGo();
		}
		tick();
		return true;
	}

	/** Makes room in your arms for the pet: the cat goes back onto your head. */
	static void letGo() {
		held = false;
	}

	/** Sits the cat down on the block you look at, or calls it back. Returns whether it did. */
	public static boolean sitDown() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (!hasCat() || player == null || hopping()) {
			return false;
		}
		if (YOURS.to == Place.GROUND) {
			hop(Place.HEAD, Util.getMillis());
			return true;
		}
		Vec3 found = seat(player.level(), minecraft.hitResult);
		if (found == null) {
			Compat.hint(BananaOs.text("client.cat.nowhere"));
			return false;
		}
		held = false;
		YOURS.spot = found;
		world = player.level();
		// It turns around to look at you.
		YOURS.facing = (float) Math.toDegrees(Mth.atan2(player.getZ() - found.z, player.getX() - found.x)) - 90F;
		hop(Place.GROUND, Util.getMillis());
		return true;
	}

	/** The top of the block someone looks at, if there is room for a cat or a pet. */
	@Nullable
	static Vec3 seat(Level level, @Nullable HitResult hit) {
		if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		BlockPos pos = block.getBlockPos();
		VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
		if (shape.isEmpty() || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
			return null;
		}
		Vec3 at = hit.getLocation();
		boolean top = block.getDirection() == Direction.UP;
		double y = top ? at.y : pos.getY() + shape.max(Direction.Axis.Y);
		// Not over the edge.
		return new Vec3(pos.getX() + Mth.clamp(at.x - pos.getX(), 0.25, 0.75), y, pos.getZ() + Mth.clamp(at.z - pos.getZ(), 0.25, 0.75));
	}

	/** Pets the cat, wherever it is. Returns whether it felt that. */
	public static boolean pet() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!hasCat() || player == null) {
			return false;
		}
		if (YOURS.to == Place.GROUND && YOURS.spot.distanceTo(player.position()) > REACH + 1) {
			Compat.hint(BananaOs.text("client.cat.far"));
			return false;
		}
		long now = Util.getMillis();
		if (now >= pettedUntil) {
			pettedFrom = now;
			nextHeart = now + 150;
		}
		pettedUntil = now + PET;
		if (YOURS.to == Place.GROUND) {
			YOURS.rest.petted(now, player.isCrouching());
		}
		if (now >= nextPurr) {
			nextPurr = now + 2600;
			Vec3 at = where(player);
			player.level().playLocalSound(at.x, at.y, at.z, RANDOM.nextInt(4) == 0 ? HAPPY : PURR, SoundSource.NEUTRAL, 0.7F, 0.95F + 0.1F * RANDOM.nextFloat(), false);
		}
		return true;
	}

	/** Pets the cat when it sits right where you look. */
	public static boolean petLookedAt() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!hasCat() || YOURS.to != Place.GROUND || hopping() || player == null || player.level() != world) {
			return false;
		}
		return looksAt(player, new AABB(YOURS.spot.x - 0.3, YOURS.spot.y, YOURS.spot.z - 0.3, YOURS.spot.x + 0.3, YOURS.spot.y + 0.75, YOURS.spot.z + 0.3)) && pet();
	}

	/** Whether you look at something within reach, with nothing in between. */
	static boolean looksAt(LocalPlayer player, AABB box) {
		HitResult between = Minecraft.getInstance().hitResult;
		Vec3 eyes = player.getEyePosition();
		Vec3 hit = box.clip(eyes, eyes.add(player.getViewVector(1F).scale(REACH))).orElse(null);
		return hit != null && (between == null || between.getType() == HitResult.Type.MISS || between.getLocation().distanceTo(eyes) >= hit.distanceTo(eyes));
	}

	/** Starts the next hop when it is time for one. A hop is always finished first. */
	public static void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		OtherCats.tick(player);
		if (!hasCat() || player == null) {
			held = false;
			pettedUntil = 0;
			if (YOURS.from == Place.GROUND || YOURS.to == Place.GROUND) {
				home();
			}
		}
		long now = Util.getMillis();
		if (player != null && now < pettedUntil && now >= nextHeart) {
			nextHeart = now + 260;
			Vec3 at = where(player);
			player.level().addParticle(ParticleTypes.HEART, at.x + (RANDOM.nextFloat() - 0.5) * 0.5, at.y + 0.2 + RANDOM.nextFloat() * 0.2, at.z + (RANDOM.nextFloat() - 0.5) * 0.5, 0, 0.02, 0);
		}
		if (YOURS.to == Place.GROUND && player != null) {
			if (player.level() != world || YOURS.spot.distanceTo(player.position()) > TOO_FAR) {
				home();
			}
		}
		if (hopping()) {
			return;
		}
		if (YOURS.to == Place.GROUND && !held && player != null && gone(player.level(), YOURS.spot.x, YOURS.spot.y, YOURS.spot.z)) {
			hop(Place.HEAD, now);
		} else if (held != (YOURS.to == Place.ARMS)) {
			hop(held ? Place.ARMS : Place.HEAD, now);
		} else if (!held && YOURS.to != Place.GROUND && now >= restless) {
			hop(YOURS.to == Place.HEAD ? Place.SHOULDER : Place.HEAD, now);
		}
	}

	/** Whether the block below a seat isn't there anymore. */
	static boolean gone(Level level, double x, double y, double z) {
		BlockPos below = BlockPos.containing(x, y - 0.05, z);
		return level.hasChunkAt(below) && level.getBlockState(below).getCollisionShape(level, below).isEmpty();
	}

	/** Back on your head at once. */
	private static void home() {
		YOURS.from = Place.HEAD;
		YOURS.to = Place.HEAD;
		world = null;
		hoppedAt = Util.getMillis() - 5000;
		restless = Util.getMillis() + 22_000;
	}

	private static boolean hopping() {
		return YOURS.hopping();
	}

	private static void hop(Place place, long now) {
		YOURS.hop(place, now);
		if (place == Place.SHOULDER) {
			restless = now + 12_000 + RANDOM.nextInt(10_000);
		} else {
			// On the head it is sitting up at these times, not in the middle of a roll.
			restless = now + (RANDOM.nextBoolean() ? 22_000 : 40_000);
		}
	}

	/** Where it is or goes to, for {@link Looks}. */
	static String placeName() {
		return YOURS.to.name();
	}

	/** Where it sits in the world and the way it faces, or null while it is with you. */
	static double @Nullable [] shownSpot() {
		return YOURS.to == Place.GROUND ? new double[] {YOURS.spot.x, YOURS.spot.y, YOURS.spot.z, YOURS.facing} : null;
	}

	/** How much it is being petted, from 0 to 1. */
	static float petted() {
		long now = Util.getMillis();
		return Cosmetics.ease((now - pettedFrom) / 1000F, 0F, 0.25F) * (1F - Cosmetics.ease((now - pettedUntil) / 1000F, -0.3F, 0F));
	}

	/** Roughly where its head is, for hearts and sounds. */
	private static Vec3 where(LocalPlayer player) {
		if (YOURS.to == Place.GROUND) {
			return YOURS.spot.add(0, 0.55, 0);
		}
		if (Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			// Where you can see it yourself.
			return player.getEyePosition().add(player.getViewVector(1F).scale(1.3)).add(0, YOURS.to == Place.ARMS ? -0.35 : 0.1, 0);
		}
		return player.position().add(0, YOURS.to == Place.HEAD ? 2.3 : YOURS.to == Place.SHOULDER ? 1.9 : 1.4, 0);
	}
}

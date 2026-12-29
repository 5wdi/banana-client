package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/** One effect on its way: a totem that popped or something that was beaten. {@link EffectScenes} has what each looks like. */
public abstract class EffectShow {
	private static final int MOST = 10;
	private static final int MOST_PARTICLES = 350;
	private static final int MOST_PIECES = 160;
	private static final double TOO_FAR = 96;
	private static final List<EffectShow> RUNNING = new ArrayList<>();
	private static final EffectMesh MESH = new EffectMesh();
	private static final BlockPos.MutableBlockPos BLOCK = new BlockPos.MutableBlockPos();

	static final float TURN = (float) (Math.PI * 2);
	static final float GOLDEN = (float) (Math.PI * (3 - Math.sqrt(5)));
	static final Vector3f EAST = new Vector3f(1, 0, 0);
	static final Vector3f SOUTH = new Vector3f(0, 0, 1);

	@Nullable
	private ClientLevel level;
	@Nullable
	private Entity target;
	boolean follow;
	/** Whether you are looking out of the middle of it, where it would only be in your way. */
	boolean inside;
	/** Fewer things, as chosen in the video settings. */
	boolean few;
	/** No quick flashes, as chosen in the accessibility settings. */
	boolean calm;
	/** Half as wide as the victim. */
	float width = 0.3F;
	float height = 1.8F;
	/** 1 for a player, less for a chicken and more for a ravager. */
	float size = 1;
	/** How much further out things are, so they aren't in your face when it is yours. */
	float room;
	double x;
	double y;
	double z;
	/** Where the ground is below it, and a tick ago. */
	private double ground;
	private double groundOld;
	int age;
	/** Added up over the whole effect. */
	int particles;
	/** How bright it is there, but never dark. */
	int light = EffectMesh.FULL_BRIGHT;
	final Random random = new Random();
	final float turned = this.random.nextFloat() * TURN;
	final List<Piece> pieces = new ArrayList<>();
	final Quaternionf rotation = new Quaternionf();

	/** Something loose that flies off, bounces and gets smaller at the end. */
	static final class Piece {
		EffectShape shape;
		double x;
		double y;
		double z;
		private double oldX;
		private double oldY;
		private double oldZ;
		double speedX;
		double speedY;
		double speedZ;
		/** Which way it was turned at first, and around what it spins. */
		final Quaternionf start = new Quaternionf();
		final Vector3f axis = new Vector3f(0, 1, 0);
		float spin;
		private float angle;
		private float angleOld;
		float size = 0.3F;
		int color = 0xFFFFFFFF;
		/** What it cools down to, if it glows. */
		int cold;
		float gravity = 0.045F;
		float drag = 0.98F;
		float bounce = 0.45F;
		/** Swings from side to side as it falls. */
		float sway;
		/** Falls over the way it was turned at first when it lands. */
		boolean rests;
		/** The color of the light it leaves behind, or 0. */
		int trail;
		int life = 40;
		int age;
		private boolean lies;

		/** Starts somewhere in the middle of its spin. */
		void turn(float angle) {
			this.angle = angle;
			this.angleOld = angle;
		}
	}

	// --- all of them ---

	/** Starts an effect by its name; false for none and for names only a newer version knows. */
	static boolean start(String name, Entity where, boolean follow, boolean big) {
		EffectShow show = EffectScenes.of(name);
		if (show == null || !(where.level() instanceof ClientLevel level)) {
			return false;
		}
		while (RUNNING.size() >= MOST) {
			RUNNING.removeFirst();
		}
		Minecraft minecraft = Minecraft.getInstance();
		show.level = level;
		show.target = where;
		show.follow = follow;
		show.few = minecraft.options.particles().get() == ParticleStatus.MINIMAL;
		show.calm = minecraft.options.hideLightningFlash().get();
		show.measure(where.getBbWidth(), where.getBbHeight(), big);
		show.inside = where == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
		show.room = show.inside ? 1.1F : 0;
		show.move();
		show.groundOld = show.ground;
		RUNNING.add(show);
		return true;
	}

	static boolean isIdle() {
		return RUNNING.isEmpty();
	}

	static void tickAll() {
		ClientLevel now = Minecraft.getInstance().level;
		RUNNING.removeIf(show -> show.level != now || !show.next());
	}

	static void clear() {
		RUNNING.clear();
		MESH.clear();
	}

	/** Draws them all, together with what else lives in the world. Called once a frame. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
		if (RUNNING.isEmpty()) {
			return;
		}
		try {
			Minecraft minecraft = Minecraft.getInstance();
			float partial = Cosmetics.partialTick();
			MESH.clear();
			for (int i = 0; i < RUNNING.size(); i++) {
				EffectShow show = RUNNING.get(i);
				boolean yours = show.target == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
				if (yours) {
					Vec3 look = minecraft.player.getViewVector(partial);
					MESH.look(true, (float) look.x, (float) look.y, (float) look.z);
				} else {
					MESH.look(false, 0, 0, 0);
				}
				show.frame(MESH, camera.x, camera.y, camera.z, partial);
			}
			MESH.submit(pose, collector);
		} catch (RuntimeException e) {
			Effects.broke(e);
		}
	}

	// --- one of them ---

	void measure(float wide, float tall, boolean big) {
		// A ghast or the dragon shouldn't fill the sky.
		this.width = Math.max(0.2F, Math.min(2.4F, wide)) / 2;
		this.height = Math.max(0.4F, Math.min(4, tall));
		this.size = Math.max(0.65F, Math.min(2, (wide + tall) / 2.4F)) * (big ? 1.4F : 1);
	}

	private void move() {
		if (this.target != null) {
			this.x = this.target.getX();
			this.y = this.target.getY();
			this.z = this.target.getZ();
		}
		this.groundOld = this.ground;
		double found = this.top(this.x, this.y, this.z, 4);
		// High up in the air it uses the feet instead.
		this.ground = Double.isNaN(found) ? this.y : found;
		if (Math.abs(this.ground - this.groundOld) > 3) {
			this.groundOld = this.ground;
		}
		if (this.level != null) {
			int there = Compat.light(this.level, BlockPos.containing(this.x, this.y + 0.5, this.z));
			this.light = there & 0xFF0000 | Math.max(there & 0xF0, 0xB0);
		}
	}

	/** Gives false when it is over. */
	boolean next() {
		if (this.follow && this.target != null && !this.target.isRemoved()) {
			this.move();
		} else {
			this.groundOld = this.ground;
		}
		this.tick(this.age);
		for (int i = this.pieces.size() - 1; i >= 0; i--) {
			Piece piece = this.pieces.get(i);
			if (++piece.age >= piece.life) {
				this.pieces.remove(i);
			} else {
				this.fly(piece);
			}
		}
		return ++this.age < this.length();
	}

	/** How high the floor is below it, in the world. */
	double ground() {
		return this.ground;
	}

	abstract int length();

	/** Sounds, particles and loose pieces. */
	abstract void tick(int age);

	/**
	 * Everything that is drawn by its time alone.
	 *
	 * @param x where the feet are, seen from the camera
	 * @param ground the height of the floor, seen from the camera
	 * @param time ticks since it started
	 */
	abstract void draw(EffectMesh mesh, float x, float y, float z, float ground, float time);

	void frame(EffectMesh mesh, double cameraX, double cameraY, double cameraZ, float partial) {
		double atX = this.x;
		double atY = this.y;
		double atZ = this.z;
		if (this.follow && this.target != null && !this.target.isRemoved()) {
			Vec3 now = this.target.getPosition(partial);
			atX = now.x;
			atY = now.y;
			atZ = now.z;
		}
		float x = (float) (atX - cameraX);
		float y = (float) (atY - cameraY);
		float z = (float) (atZ - cameraZ);
		if (x * x + y * y + z * z > TOO_FAR * TOO_FAR) {
			return;
		}
		this.draw(mesh, x, y, z, (float) (this.groundOld + (this.ground - this.groundOld) * partial - cameraY) + 0.03F, this.age + partial);
		for (int i = 0; i < this.pieces.size(); i++) {
			this.drawPiece(mesh, this.pieces.get(i), cameraX, cameraY, cameraZ, partial);
		}
	}

	private void drawPiece(EffectMesh mesh, Piece piece, double cameraX, double cameraY, double cameraZ, float partial) {
		float x = (float) (piece.oldX + (piece.x - piece.oldX) * partial - cameraX);
		float y = (float) (piece.oldY + (piece.y - piece.oldY) * partial - cameraY);
		float z = (float) (piece.oldZ + (piece.z - piece.oldZ) * partial - cameraZ);
		float time = piece.age + partial;
		float size = piece.size * smooth(piece.life, piece.life - 11, time);
		int color = piece.color;
		int light = this.light;
		if (piece.cold != 0) {
			float cooled = phase(time, 6, piece.life * 0.75F);
			color = mix(color, piece.cold, cooled);
			light = cooled < 0.6F ? EffectMesh.FULL_BRIGHT : this.light;
		}
		this.rotation.rotationAxis(piece.angleOld + (piece.angle - piece.angleOld) * partial, piece.axis).mul(piece.start);
		mesh.shape(piece.shape, x, y, z, this.rotation, size, color, light);
		if (piece.trail != 0) {
			float left = 1 - phase(time, piece.life * 0.3F, piece.life * 0.7F);
			float fast = (float) Math.sqrt(piece.speedX * piece.speedX + piece.speedY * piece.speedY + piece.speedZ * piece.speedZ);
			if (left > 0 && fast > 0.02F) {
				float back = Math.min(2.6F, time);
				mesh.line(x, y, z, x - (float) piece.speedX * back, y - (float) piece.speedY * back, z - (float) piece.speedZ * back, size * 0.9F, size * 0.2F, fade(piece.trail, 0.8F * left), piece.trail & 0xFFFFFF);
				mesh.dot(EffectMesh.DOT, x, y, z, size * 2.6F, 0, fade(piece.trail, 0.5F * left));
			}
		}
	}

	/** Adds something loose, if there is still room for it. */
	@Nullable
	Piece piece(EffectShape shape, double x, double y, double z, double speedX, double speedY, double speedZ, float size, int life) {
		if (this.pieces.size() >= MOST_PIECES) {
			return null;
		}
		Piece piece = new Piece();
		piece.shape = shape;
		piece.x = piece.oldX = x;
		piece.y = piece.oldY = y;
		piece.z = piece.oldZ = z;
		piece.speedX = speedX;
		piece.speedY = speedY;
		piece.speedZ = speedZ;
		piece.size = size;
		piece.life = Math.min(life, this.length() - this.age);
		piece.start.rotationXYZ(this.random.nextFloat() * TURN, this.random.nextFloat() * TURN, this.random.nextFloat() * TURN);
		piece.axis.set(this.random.nextFloat() - 0.5F, this.random.nextFloat() - 0.5F, this.random.nextFloat() - 0.49F).normalize();
		piece.spin = this.range(0.25F, 0.6F);
		this.pieces.add(piece);
		return piece;
	}

	private void fly(Piece piece) {
		piece.oldX = piece.x;
		piece.oldY = piece.y;
		piece.oldZ = piece.z;
		piece.angleOld = piece.angle;
		if (piece.lies) {
			return;
		}
		piece.angle += piece.spin;
		piece.speedY -= piece.gravity;
		piece.speedX *= piece.drag;
		piece.speedY *= piece.drag;
		piece.speedZ *= piece.drag;
		double x = piece.x + piece.speedX;
		double z = piece.z + piece.speedZ;
		if (piece.sway > 0) {
			double swing = piece.age * 0.28 + piece.axis.x * 9;
			x += Math.cos(swing) * piece.sway;
			z += Math.sin(swing * 0.8) * piece.sway;
		}
		// Low things lie on the floor instead of halfway in it.
		double under = piece.size * 0.14;
		double floor = piece.speedY < 0 ? this.top(x, piece.y - under, z, 1) : Double.NaN;
		piece.x = x;
		piece.z = z;
		piece.y += piece.speedY;
		if (!Double.isNaN(floor) && piece.y - under <= floor) {
			piece.y = floor + under;
			if (piece.speedY < -0.09 && piece.bounce > 0) {
				piece.speedY *= -piece.bounce;
				piece.speedX *= 0.7;
				piece.speedZ *= 0.7;
				piece.spin *= 0.7F;
			} else {
				piece.lies = true;
				if (piece.rests) {
					piece.angle = Math.round(piece.angle / TURN) * TURN;
				}
				piece.speedX = 0;
				piece.speedY = 0;
				piece.speedZ = 0;
			}
		}
	}

	/** The top of the first block at or below a place, at most so many blocks down; not a number if there is none. */
	private double top(double x, double y, double z, int down) {
		if (this.level == null) {
			// Only while trying it out without a world.
			return 0;
		}
		int from = (int) Math.floor(y + 0.4);
		for (int block = from; block >= from - down; block--) {
			BLOCK.set((int) Math.floor(x), block, (int) Math.floor(z));
			VoxelShape shape = this.level.getBlockState(BLOCK).getCollisionShape(this.level, BLOCK);
			if (!shape.isEmpty()) {
				double top = block + shape.max(Direction.Axis.Y);
				if (top <= y + 0.4) {
					return top;
				}
			}
		}
		return Double.NaN;
	}

	/** Goes through the level, so the particle setting of the game counts. Places are measured from the feet. */
	void add(ParticleOptions particle, double x, double y, double z, double speedX, double speedY, double speedZ) {
		if (this.level == null || ++this.particles > MOST_PARTICLES || this.inside && x * x + z * z < 1.2 && y > 0.7 && y < 2.7) {
			return;
		}
		this.level.addParticle(particle, this.x + x, this.y + y, this.z + z, speedX, speedY, speedZ);
	}

	/** Particles that fly off evenly to all sides. */
	void ball(ParticleOptions particle, int count, double middle, double from, double speed) {
		for (int i = 0; i < count; i++) {
			double up = 1 - (i + 0.5) * 2 / count;
			double flat = Math.sqrt(1 - up * up);
			double angle = this.turned + i * GOLDEN;
			double fast = speed * this.range(0.7F, 1.1F);
			double outX = Math.cos(angle) * flat;
			double outZ = Math.sin(angle) * flat;
			this.add(particle, outX * from, middle + up * from, outZ * from, outX * fast, up * fast, outZ * fast);
		}
	}

	/** Particles that run outwards over the floor. */
	void dust(ParticleOptions particle, int count, double from, double speed, double up) {
		for (int i = 0; i < count; i++) {
			double angle = this.turned + i * TURN / count + this.range(-0.1F, 0.1F);
			double fast = speed * this.range(0.7F, 1.2F);
			this.add(particle, Math.cos(angle) * from, this.ground - this.y + 0.12, Math.sin(angle) * from, Math.cos(angle) * fast, up, Math.sin(angle) * fast);
		}
	}

	void sound(SoundEvent sound, float volume, float pitch) {
		if (this.level != null) {
			this.level.playLocalSound(this.x, this.y + this.height / 2, this.z, sound, SoundSource.PLAYERS, volume, pitch, false);
		}
	}

	float range(float from, float to) {
		return from + this.random.nextFloat() * (to - from);
	}

	/** Always the same number from 0 to 1 for the same thing, so nothing jumps between frames. */
	float fixed(int number) {
		int mixed = (number + Float.floatToIntBits(this.turned)) * 0x9E3779B1;
		mixed = (mixed ^ mixed >>> 15) * 0x85EBCA77;
		return ((mixed ^ mixed >>> 13) & 0xFFFF) / 65535F;
	}

	// --- timing ---

	/** From 0 to 1 between two moments. */
	static float phase(float time, float from, float to) {
		return Math.max(0, Math.min(1, (time - from) / (to - from)));
	}

	/** Fast at first, then slower. */
	static float out(float part) {
		float left = 1 - part;
		return 1 - left * left * left;
	}

	/** Grows a bit too far and then settles. */
	static float back(float part) {
		float left = part - 1;
		return 1 + 2.7F * left * left * left + 1.7F * left * left;
	}

	static float smooth(float from, float to, float value) {
		return EffectMesh.smooth(from, to, value);
	}

	static int mix(int from, int to, float part) {
		return EffectMesh.mix(from, to, part);
	}

	static int fade(int color, float part) {
		return EffectMesh.fade(color, part);
	}
}

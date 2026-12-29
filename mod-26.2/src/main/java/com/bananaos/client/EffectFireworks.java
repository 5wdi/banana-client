package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import org.joml.Vector3f;

/** A spinning ring of sparks sends up six rockets one after the other, then a big one that bursts into a banana. */
final class EffectFireworks extends EffectShow {
	private static final int FLIGHT = 11;
	private static final int LAST = 6;
	private static final int[] LAUNCH = {4, 7, 10, 13, 16, 19, 31};
	private static final int FINALE = LAUNCH[LAST] + FLIGHT;
	private static final int GOLD = 0xFFFFD23A;
	private static final int ORANGE = 0xFFFF8A1F;
	private static final int AQUA = 0xFF3FD8FF;
	private static final int PINK = 0xFFFF5FC4;
	private static final int CREAM = 0xFFFFF3C0;
	/** Ball, willow, rings, star, palm, ball and the banana. */
	private static final int[] FIRST = {AQUA, GOLD, PINK, ORANGE, GOLD, PINK, 0xFFFFE23A};
	private static final int[] SECOND = {PINK, ORANGE, AQUA, CREAM, 0xFFFF6A2A, GOLD, ORANGE};
	private static final float[] HIGH = {1.1F, 2.3F, 0.9F, 2.6F, 1.7F, 2.9F, 1.9F};
	private static final int[] COLORS = {GOLD, ORANGE, AQUA, PINK, WHITE};
	private final float[] spot = new float[3];
	private final Vector3f along = new Vector3f();
	private final Vector3f one = new Vector3f();
	private final Vector3f other = new Vector3f();

	@Override
	int length() {
		return 80;
	}

	/** Where a rocket is. They wind around whoever stands there. */
	private void rocket(int rocket, float flown) {
		float done = phase(flown, 0, FLIGHT);
		boolean last = rocket == LAST;
		// Opposite sides take turns.
		float angle = this.turned + rocket * TURN * 0.4F + done * (last ? 9 : 1.9F);
		float wide = this.width + this.room + (last ? 0.9F * (1 - smooth(0.4F, 1, done)) - (this.width + this.room) * smooth(0.6F, 1, done) : 0.8F + 1.1F * done) * (last ? 1 : this.size);
		float top = this.height + HIGH[rocket] * this.size + (last ? this.room : 0);
		// A small wobble makes the tail a spiral.
		float curl = 0.13F * this.size * (1 - done);
		this.spot[0] = (float) Math.cos(angle) * wide + curl * (float) Math.cos(flown * 1.7F);
		this.spot[1] = 0.2F + (top - 0.2F) * (float) Math.pow(done, 1.25);
		this.spot[2] = (float) Math.sin(angle) * wide + curl * (float) Math.sin(flown * 1.7F);
	}

	@Override
	void tick(int age) {
		if (age == LAUNCH[0] || age == LAUNCH[3] || age == LAUNCH[LAST]) {
			this.sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.35F, age == LAUNCH[LAST] ? 0.8F : 1.2F);
			this.dust(ParticleTypes.POOF, 8, this.width + this.room + 0.6, 0.09, 0.02);
		}
		for (int i = 0; i <= LAST; i++) {
			int flown = age - LAUNCH[i];
			if (flown >= 0 && flown < FLIGHT) {
				this.rocket(i, flown);
				if (flown % 2 == 0) {
					this.add(ParticleTypes.FIREWORK, this.spot[0], this.spot[1] - 0.4, this.spot[2], 0, -0.08, 0);
				}
				if (i == LAST) {
					this.add(ParticleTypes.SMOKE, this.spot[0], this.spot[1] - 0.5, this.spot[2], 0, 0, 0);
				}
			} else if (flown == FLIGHT) {
				this.rocket(i, FLIGHT);
				this.sound(i == LAST || i == 3 ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_BLAST, i == LAST ? 0.5F : 0.25F, i == LAST ? 0.9F : 1 + 0.08F * i);
				this.sparks(i == LAST ? 40 : 12, i == LAST ? 0.24 : 0.12);
			}
		}
		if (age == FINALE) {
			int count = this.few ? 7 : 14;
			for (int i = 0; i < count; i++) {
				double angle = this.turned + i * TURN / count;
				double fast = this.range(0.16F, 0.3F) * this.size;
				Piece banana = this.piece(EffectShape.SMALL_BANANA, this.x + this.spot[0], this.y + this.spot[1], this.z + this.spot[2], Math.cos(angle) * fast, this.range(0.08F, 0.34F), Math.sin(angle) * fast, this.range(0.35F, 0.6F) * this.size, 34);
				if (banana != null) {
					banana.trail = i % 2 == 0 ? GOLD : ORANGE;
					banana.gravity = 0.032F;
				}
			}
		}
		if (age == FINALE + 8 || age == FINALE + 15) {
			// The crackling.
			this.sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.16F, age == FINALE + 8 ? 1.7F : 1.95F);
			this.rocket(LAST, FLIGHT);
			this.sparks(18, 0.17);
		}
	}

	private void sparks(int count, double speed) {
		for (int j = 0; j < count; j++) {
			double up = 1 - (j + 0.5) * 2 / count;
			double flat = Math.sqrt(1 - up * up);
			this.add(ParticleTypes.FIREWORK, this.spot[0], this.spot[1], this.spot[2], Math.cos(j * GOLDEN) * flat * speed, up * speed, Math.sin(j * GOLDEN) * flat * speed);
		}
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		breakUp(this, mesh, x, ground, z, time, 2, 28, COLORS);
		this.launcher(mesh, x, ground, z, time);
		wave(this, mesh, x, ground, z, 3 * this.size, time - LAUNCH[0], 14, ORANGE);
		wave(this, mesh, x, ground, z, 1.8F * this.size, time - LAUNCH[0] - 2, 16, GOLD);
		wave(this, mesh, x, ground, z, 2.6F * this.size, time - LAUNCH[LAST], 13, GOLD);
		wave(this, mesh, x, ground, z, 4 * this.size, time - FINALE - 1, 18, ORANGE);
		wave(this, mesh, x, ground, z, 2.7F * this.size, time - FINALE - 4, 18, PINK);
		flash(this, mesh, x, ground + 0.3F, z, 2.4F * this.size, time - LAUNCH[0], 5, ORANGE);
		for (int i = 0; i <= LAST; i++) {
			float flown = time - LAUNCH[i];
			if (flown < 0) {
				continue;
			}
			if (flown < FLIGHT) {
				this.climb(mesh, i, x, y, z, flown);
			} else {
				this.rocket(i, FLIGHT);
				float after = flown - FLIGHT;
				floorLight(mesh, x + this.spot[0] * 0.7F, ground, z + this.spot[2] * 0.7F, (i == LAST ? 8 : 4.5F) * this.size, (i == LAST ? 0.8F : 0.55F) * (1 - phase(after, 0, i == LAST ? 30 : 13)), FIRST[i]);
				this.burst(mesh, i, x + this.spot[0], y + this.spot[1], z + this.spot[2], after);
			}
		}
	}

	/** Sparks are pulled in, then a wheel of fire turns on the floor and sprays upwards. */
	private void launcher(EffectMesh mesh, float x, float ground, float z, float time) {
		float left = 1 - phase(time, LAUNCH[LAST] + 2, LAUNCH[LAST] + 10);
		if (left <= 0) {
			return;
		}
		float in = phase(time, 0, LAUNCH[0]);
		float wide = this.width + this.room + (0.75F + 2.6F * (1 - in * in)) * this.size;
		float strong = left * in;
		int color = mix(ORANGE, GOLD, 0.5F + 0.5F * (float) Math.sin(time * 0.5F));
		mesh.ring(x, ground, z, EAST, SOUTH, wide, 0.45F * this.size, 0.2F * this.size, 40, fade(color, strong));
		mesh.ring(x, ground + 0.02F, z, EAST, SOUTH, wide * 0.97F, 0.06F * this.size, 0.06F * this.size, 40, fade(CREAM, strong));
		mesh.wall(x, ground, z, wide, (0.5F + 0.12F * (float) Math.sin(time)) * this.size, 32, fade(ORANGE, strong * 0.55F));
		floorLight(mesh, x, ground, z, 4.6F * this.size + this.room * 2, strong * 0.7F, ORANGE);
		int count = this.few ? 10 : 20;
		for (int i = 0; i < count; i++) {
			// Around the wheel, each one again and again.
			float own = (time * 0.09F + this.fixed(i + 40)) % 1;
			float angle = this.turned + i * TURN / count + time * 0.42F;
			float before = angle - 0.42F;
			float spray = in * own;
			float out = wide + 0.7F * spray * this.size;
			float up = (0.1F + (1.5F + this.fixed(i + 60)) * spray * (1.25F - spray)) * this.size;
			float upBefore = up * 0.6F;
			int own2 = COLORS[i % 2 == 0 ? 0 : 1];
			float bright = strong * (1 - spray);
			float headX = x + (float) Math.cos(angle) * out;
			float headZ = z + (float) Math.sin(angle) * out;
			mesh.line(headX, ground + up, headZ, x + (float) Math.cos(before) * wide, ground + upBefore, z + (float) Math.sin(before) * wide, 0.13F * this.size, 0.03F, fade(mix(own2, WHITE, 0.4F), bright), own2 & 0xFFFFFF);
			mesh.dot(EffectMesh.SPARKLE, headX, ground + up, headZ, 0.38F * this.size, time * 0.5F + i, fade(CREAM, bright));
		}
	}

	private void climb(EffectMesh mesh, int rocket, float x, float y, float z, float flown) {
		boolean last = rocket == LAST;
		this.rocket(rocket, flown);
		float headX = this.spot[0];
		float headY = this.spot[1];
		float headZ = this.spot[2];
		float oldX = headX;
		float oldY = headY;
		float oldZ = headZ;
		int parts = last ? 20 : 13;
		float wide = (last ? 0.34F : 0.24F) * this.size;
		for (int i = 1; i <= parts; i++) {
			this.rocket(rocket, Math.max(0, flown - i * 0.45F));
			float from = 1 - (i - 1) / (float) parts;
			float to = 1 - i / (float) parts;
			int color = mix(FIRST[rocket], SECOND[rocket], i / (float) parts);
			mesh.line(x + oldX, y + oldY, z + oldZ, x + this.spot[0], y + this.spot[1], z + this.spot[2], wide * 2.6F * from, wide * 2.6F * to, fade(color, 0.45F * from), fade(color, 0.45F * to));
			mesh.line(x + oldX, y + oldY, z + oldZ, x + this.spot[0], y + this.spot[1], z + this.spot[2], wide * from, wide * to, fade(mix(color, CREAM, from), from), fade(mix(color, CREAM, to), to));
			if (i == 2) {
				// It points where it flies.
				this.along.set(headX - this.spot[0], headY - this.spot[1] + 0.01F, headZ - this.spot[2]).normalize();
				this.rotation.rotationTo(0, 1, 0, this.along.x, this.along.y, this.along.z);
			}
			if (i % 3 == 0) {
				float spread = 0.22F * this.size * (1 - from);
				mesh.dot(EffectMesh.SPARKLE, x + this.spot[0] + spread * (float) Math.cos(i * 2.4F + flown), y + this.spot[1] - spread, z + this.spot[2] + spread * (float) Math.sin(i * 2.4F + flown), 0.4F * this.size * from, i + flown, fade(CREAM, from));
			}
			oldX = this.spot[0];
			oldY = this.spot[1];
			oldZ = this.spot[2];
		}
		float big = (last ? 1.15F : 0.7F) * this.size * back(phase(flown, 0, 3));
		bloom(this, mesh, x + headX, y + headY - 0.4F * big, z + headZ, big * 0.9F, 0.8F, SECOND[rocket]);
		mesh.shape(EffectShape.ROCKET, x + headX, y + headY, z + headZ, this.rotation.rotateY(flown * 0.5F), big, mix(FIRST[rocket], WHITE, 0.25F), EffectMesh.FULL_BRIGHT);
	}

	private void burst(EffectMesh mesh, int rocket, float x, float y, float z, float time) {
		float ends = rocket == LAST ? 38 : 32;
		if (time > ends) {
			return;
		}
		float big = (rocket == LAST ? 2.7F : rocket == 1 || rocket == 4 ? 1.75F : 1.55F) * this.size;
		int first = FIRST[rocket];
		int second = SECOND[rocket];
		flash(this, mesh, x, y, z, big * 1.7F, time, 5, first);
		bloom(this, mesh, x, y, z, big * 1.1F, 0.9F * (1 - phase(time, 0, 13)), second);
		float flat = (float) Math.sqrt(x * x + z * z);
		// Shapes always face the one who looks.
		float rightX = flat < 0.01F ? 1 : -z / flat;
		float rightZ = flat < 0.01F ? 0 : x / flat;
		this.one.set(rightX, 0, rightZ);
		this.other.set(0, 1, 0);
		if (time < 9) {
			mesh.ring(x, y, z, this.one, this.other, big * (0.3F + 1.05F * out(time / 9)), 0.4F * big, 0.05F * big, 36, fade(first, 0.55F * (1 - time / 9)));
		}
		switch (rocket) {
			case 0, 5 -> {
				this.shell(mesh, x, y, z, big, time, 40, first, 0.0022F, 3, 0);
				this.shell(mesh, x, y, z, big * 0.5F, time, 18, second, 0.0022F, 2, 60);
			}
			case 1 -> {
				this.shell(mesh, x, y, z, big, time, 26, first, 0.0062F, 7, 0);
				this.shell(mesh, x, y, z, big * 0.45F, time, 12, CREAM, 0.003F, 2, 60);
			}
			case 2 -> {
				this.hoop(mesh, x, y, z, rightX, rightZ, 0.5F, big, time, 28, first, 0);
				this.hoop(mesh, x, y, z, rightX, rightZ, -0.9F, big, time, 28, second, 40);
				this.shell(mesh, x, y, z, big * 0.4F, time, 14, CREAM, 0.0022F, 2, 60);
			}
			case 3 -> {
				this.star(mesh, x, y, z, rightX, rightZ, big * 1.05F, time, first, 0);
				this.star(mesh, x, y, z, rightX, rightZ, big * 0.55F, time, second, 50);
			}
			case 4 -> {
				int leaves = this.few ? 7 : 11;
				for (int i = 0; i < leaves; i++) {
					float angle = this.turned + i * TURN / leaves;
					float up = i % 2 == 0 ? 0.55F : 0.95F;
					this.spark(mesh, x, y, z, (float) Math.cos(angle) * 0.95F, up, (float) Math.sin(angle) * 0.95F, big, time, i, i % 2 == 0 ? first : second, 2.1F, 0.0058F, 7);
				}
				this.shell(mesh, x, y, z, big * 0.4F, time, 12, PINK, 0.0022F, 2, 60);
			}
			default -> this.finale(mesh, x, y, z, rightX, rightZ, big, time);
		}
		// Glitter that hangs in the air and twinkles as it falls.
		int glitter = (rocket == LAST ? 56 : 16) / (this.few ? 2 : 1);
		for (int i = 0; i < glitter; i++) {
			float own = time - 4 - this.fixed(i + 130 + rocket * 60) * (rocket == LAST ? 14 : 7);
			if (own <= 0 || own > 20) {
				continue;
			}
			float angle = i * GOLDEN + this.turned;
			float wide = big * (0.25F + 0.95F * this.fixed(i + 1150 + rocket * 60));
			float blink = 0.5F + 0.5F * (float) Math.sin(own * 1.5F + i * 2);
			float atY = y + big * (0.8F - 1.4F * this.fixed(i + 2170 + rocket * 60)) - 0.05F * own * this.size;
			mesh.dot(EffectMesh.SPARKLE, x + (float) Math.cos(angle) * wide, atY, z + (float) Math.sin(angle) * wide, 0.48F * this.size * (0.3F + 0.7F * blink), i + own * 0.1F, fade(i % 3 == 0 ? CREAM : i % 3 == 1 ? first : second, (1 - own / 20) * (0.3F + 0.7F * blink)));
		}
	}

	/** A round shell of sparks. */
	private void shell(EffectMesh mesh, float x, float y, float z, float big, float time, int count, int color, float fall, int tail, int number) {
		if (this.few) {
			count /= 2;
		}
		for (int i = 0; i < count; i++) {
			float outY = 1 - (i + 0.5F) * 2 / count;
			float wide = (float) Math.sqrt(1 - outY * outY);
			this.spark(mesh, x, y, z, (float) Math.cos(i * GOLDEN) * wide, outY, (float) Math.sin(i * GOLDEN) * wide, big, time, i + number, color, 1, fall, tail);
		}
	}

	/** A ring of sparks that leans to one side. */
	private void hoop(EffectMesh mesh, float x, float y, float z, float rightX, float rightZ, float lean, float big, float time, int count, int color, int number) {
		if (this.few) {
			count /= 2;
		}
		float cos = (float) Math.cos(lean);
		float sin = (float) Math.sin(lean);
		for (int i = 0; i < count; i++) {
			float across = (float) Math.cos(i * TURN / count);
			float deep = (float) Math.sin(i * TURN / count);
			float side = across * cos - deep * 0.35F * sin;
			float up = across * sin + deep * 0.35F * cos;
			this.spark(mesh, x, y, z, rightX * side - rightZ * deep * 0.93F, up, rightZ * side + rightX * deep * 0.93F, big, time, i + number, color, 1, 0.0018F, 2);
		}
	}

	/** Five points: along the edge from the tips to the corners between them. */
	private void star(EffectMesh mesh, float x, float y, float z, float rightX, float rightZ, float big, float time, int color, int number) {
		int count = this.few ? 20 : 40;
		for (int i = 0; i < count; i++) {
			float at = i * 10F / count;
			int corner = (int) at;
			float part = at - corner;
			double from = corner * Math.PI / 5;
			double to = (corner + 1) * Math.PI / 5;
			float near = corner % 2 == 0 ? 1.1F : 0.46F;
			float next = corner % 2 == 0 ? 0.46F : 1.1F;
			float across = (float) (Math.sin(from) * near * (1 - part) + Math.sin(to) * next * part);
			float up = (float) (Math.cos(from) * near * (1 - part) + Math.cos(to) * next * part);
			this.spark(mesh, x, y, z, rightX * across, up, rightZ * across, big, time, i + number, color, 1, 0.0016F, 2);
		}
	}

	/** The banana, long rays around it and the crackling. */
	private void finale(EffectMesh mesh, float x, float y, float z, float rightX, float rightZ, float big, float time) {
		flash(this, mesh, x, y, z, big * 2, time - 1, 8, GOLD);
		if (time < 16) {
			float done = time / 16;
			mesh.ring(x, y, z, EAST, SOUTH, this.room + big * 1.35F * out(done), 0.35F * big, 0.05F * big, 40, fade(ORANGE, 0.8F * (1 - done)));
			mesh.ring(x, y, z, this.one, this.other, big * 1.4F * out(done), 0.12F * big, 0.04F * big, 40, fade(PINK, 0.8F * (1 - done)));
		}
		int rays = this.few ? 14 : 30;
		for (int i = 0; i < rays; i++) {
			float angle = i * TURN / rays;
			float far = i % 3 == 0 ? 1.35F : i % 3 == 1 ? 0.95F : 1.1F;
			float across = (float) Math.sin(angle) * far;
			float deep = (this.fixed(i + 700) - 0.5F) * 1.2F;
			this.spark(mesh, x, y, z, rightX * across - rightZ * deep, (float) Math.cos(angle) * far, rightZ * across + rightX * deep, big, time, i, COLORS[i % COLORS.length], 1.7F, 0.0034F, 5);
		}
		// It is drawn with one thick line of light that pops open and sinks a little.
		float left = 1 - phase(time, 25, 37);
		float open = big * 0.98F * back(phase(time, 0.5F, 9)) * (1 + 0.03F * (float) Math.sin(time * 0.5F));
		float down = 0.0007F * time * time * this.size;
		int parts = 44;
		float oldX = 0;
		float oldY = 0;
		for (int i = 0; i <= parts; i++) {
			float turn = i % parts / (float) parts;
			boolean outside = turn < 0.55F;
			float along = outside ? turn / 0.55F : 1 - (turn - 0.55F) / 0.45F;
			double angle = (along - 0.5) * 2.5;
			double thick = 0.05 + 0.27 * Math.sin(Math.PI * along);
			double wide = 1 + (outside ? thick : -thick * 0.8);
			float across = (float) (Math.sin(angle) * wide * 1.05);
			float up = (float) (0.75 - Math.cos(angle) * wide);
			float nextX = (across * 0.94F - up * 0.34F) * open;
			float nextY = (across * 0.34F + up * 0.94F) * open - down;
			if (i > 0) {
				int color = along < 0.06F || along > 0.94F ? 0xFFC07A28 : mix(GOLD, ORANGE, 0.35F + 0.35F * (float) Math.sin(i * 0.57F - time * 0.6F));
				float ax = x + rightX * oldX;
				float az = z + rightZ * oldX;
				float bx = x + rightX * nextX;
				float bz = z + rightZ * nextX;
				mesh.line(ax, y + oldY, az, bx, y + nextY, bz, 0.75F * this.size, 0.75F * this.size, fade(color, 0.45F * left), fade(color, 0.45F * left));
				mesh.line(ax, y + oldY, az, bx, y + nextY, bz, 0.2F * this.size, 0.2F * this.size, fade(mix(color, CREAM, 0.6F), left), fade(mix(color, CREAM, 0.6F), left));
				if (i % 2 == 0) {
					float blink = 0.5F + 0.5F * (float) Math.sin(time * 1.2F + i * 1.9F);
					mesh.dot(EffectMesh.SPARKLE, bx, y + nextY, bz, (0.3F + 0.4F * blink) * this.size, i, fade(CREAM, left * blink));
				}
			}
			oldX = nextX;
			oldY = nextY;
		}
		int pops = this.few ? 20 : 44;
		for (int i = 0; i < pops; i++) {
			float own = time - 6 - 24 * this.fixed(i + 800);
			if (own <= 0 || own >= 4) {
				continue;
			}
			float angle = i * GOLDEN;
			float up = 1.9F * this.fixed(i + 860) - 0.9F;
			float wide = big * (0.5F + 0.8F * this.fixed(i + 920));
			float atX = x + (float) Math.cos(angle) * wide;
			float atZ = z + (float) Math.sin(angle) * wide;
			float shine = (1 - own / 4) * (this.calm ? 0.5F : 1);
			mesh.dot(EffectMesh.SPARKLE, atX, y + up * big, atZ, (0.5F + 0.2F * own) * this.size, i, fade(WHITE, shine));
			mesh.dot(EffectMesh.DOT, atX, y + up * big, atZ, 0.7F * this.size, 0, fade(COLORS[i % COLORS.length], shine * 0.7F));
		}
	}

	/** One glowing dot with a bent tail: shoots out, slows down, then sinks and goes out. */
	private void spark(EffectMesh mesh, float x, float y, float z, float outX, float outY, float outZ, float big, float time, int number, int color, float thick, float fall, int tail) {
		float life = (tail > 4 ? 25 : 19) + 7 * this.fixed(number + 200);
		if (time >= life) {
			return;
		}
		float left = 1 - phase(time, life - 10, life);
		int now = mix(WHITE, color, phase(time, 1, 5));
		float far = big * (1 - (float) Math.exp(-0.26F * time));
		float oldX = x + outX * far;
		float oldY = y + outY * far - fall * time * time * this.size;
		float oldZ = z + outZ * far;
		mesh.dot(EffectMesh.DOT, oldX, oldY, oldZ, 0.36F * thick * this.size, 0, fade(now, left));
		mesh.dot(EffectMesh.SPARKLE, oldX, oldY, oldZ, 0.42F * thick * this.size, number + time * 0.2F, fade(mix(now, WHITE, 0.5F), left * 0.8F));
		float step = 1.5F + phase(time, 6, 14) * 0.9F;
		for (int i = 1; i <= tail; i++) {
			float before = Math.max(0, time - i * step);
			far = big * (1 - (float) Math.exp(-0.26F * before));
			float nextX = x + outX * far;
			float nextY = y + outY * far - fall * before * before * this.size;
			float nextZ = z + outZ * far;
			float from = 1 - (i - 1) / (float) tail;
			float to = 1 - i / (float) tail;
			mesh.line(oldX, oldY, oldZ, nextX, nextY, nextZ, 0.17F * thick * this.size * from, 0.17F * thick * this.size * to, fade(now, left * from), fade(color, left * to));
			if (before <= 0) {
				break;
			}
			oldX = nextX;
			oldY = nextY;
			oldZ = nextZ;
		}
	}
}

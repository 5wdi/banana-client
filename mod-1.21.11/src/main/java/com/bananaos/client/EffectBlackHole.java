package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import org.joml.Vector3f;

/** Swallows light from all around, folds together to nothing and comes back as an exploding star. */
final class EffectBlackHole extends EffectShow {
	private static final int COLLAPSE = 33;
	private static final int NOTHING = 39;
	private static final int BURST = 42;
	/** From the hot inside of the disc to its cold edge. */
	private static final int[] HEAT = {0xFFFFF2CC, 0xFFFFC25A, 0xFFFF8A3C, 0xFFFF5A9E, 0xFFA85CFF, 0xFF4F7DFF};
	private static final int[] NEBULA = {0xFF8A3DFF, 0xFFFF4FB0, 0xFF35C8E8, 0xFF5A4DFF};
	/** How the disc lies: two directions along it and one straight out of it. */
	private final Vector3f one = new Vector3f();
	private final Vector3f other = new Vector3f();
	private final Vector3f axis = new Vector3f();
	/** To the right and up, as seen from the camera. */
	private final Vector3f right = new Vector3f();
	private final Vector3f up = new Vector3f();

	@Override
	int length() {
		return 80;
	}

	/** Above the head of a player who goes on fighting, or where the victim was. */
	private float middle() {
		return this.follow ? this.height + (this.inside ? 1.9F : 1.35F) * this.size : 1.9F * this.size;
	}

	@Override
	void tick(int age) {
		if (age == 0) {
			this.sound(SoundEvents.BEACON_DEACTIVATE, 0.4F, 0.6F);
		}
		if (age == COLLAPSE) {
			this.sound(SoundEvents.ENDERMAN_TELEPORT, 0.2F, 0.5F);
		}
		if (age < COLLAPSE) {
			for (int i = 0; i < 2; i++) {
				double angle = this.range(0, TURN);
				double wide = this.range(1.6F, 3) * this.size;
				double high = this.range(-1, 1) * this.size;
				this.add(ParticleTypes.SMOKE, Math.cos(angle) * wide, this.middle() + high, Math.sin(angle) * wide, -Math.cos(angle) * 0.1, -high * 0.06, -Math.sin(angle) * 0.1);
			}
		}
		if (age == BURST) {
			this.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.45F, 0.6F);
			this.sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.12F, 0.7F);
			this.ball(ParticleTypes.END_ROD, this.few ? 20 : 46, this.middle(), 0.2, 0.3);
			this.ball(ParticleTypes.REVERSE_PORTAL, this.few ? 20 : 50, this.middle(), 0.4, 0.4);
			this.dust(ParticleTypes.POOF, this.few ? 8 : 18, this.width + 0.4, 0.3, 0.02);
			int count = this.few ? 20 : 52;
			for (int i = 0; i < count; i++) {
				double high = 1 - (i + 0.5) * 2 / count;
				double flat = Math.sqrt(1 - high * high);
				double fast = this.range(0.25F, 0.62F) * Math.sqrt(this.size);
				Piece shard = this.piece(EffectShape.CUBE, this.x, this.y + this.middle(), this.z, Math.cos(i * GOLDEN) * flat * fast, high * fast + 0.1, Math.sin(i * GOLDEN) * flat * fast, this.range(0.07F, i % 6 == 0 ? 0.3F : 0.17F) * this.size, 20 + this.random.nextInt(14));
				if (shard != null) {
					shard.color = mix(HEAT[i % HEAT.length], WHITE, 0.45F);
					shard.cold = 0xFF3A1D66;
					shard.trail = HEAT[i % HEAT.length];
					shard.gravity = 0.022F;
					shard.drag = 0.92F;
				}
			}
		}
	}

	private static int heat(float part) {
		float at = Math.max(0, Math.min(0.999F, part)) * (HEAT.length - 1);
		return mix(HEAT[(int) at], HEAT[(int) at + 1], at % 1);
	}

	/** A bent streak of light with a bright head and a thin tail, along a circle that lies like the two directions. */
	private void streak(EffectMesh mesh, float x, float y, float z, Vector3f a, Vector3f b, float radius, float tail, float angle, float length, float high, float wide, int parts, int color, float strong) {
		float oldX = 0;
		float oldY = 0;
		float oldZ = 0;
		for (int j = 0; j <= parts; j++) {
			float part = j / (float) parts;
			float far = radius + (tail - radius) * part;
			float cos = (float) Math.cos(angle - length * part) * far;
			float sin = (float) Math.sin(angle - length * part) * far;
			float nowX = x + a.x * cos + b.x * sin;
			float nowY = y + a.y * cos + b.y * sin + high;
			float nowZ = z + a.z * cos + b.z * sin;
			if (j > 0) {
				float before = 1 - (j - 1) / (float) parts;
				mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, wide * before, wide * (1 - part), fade(color, strong * before), fade(color, strong * (1 - part)));
			}
			oldX = nowX;
			oldY = nowY;
			oldZ = nowZ;
		}
	}

	private void hole(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float pull = 1 - smooth(COLLAPSE, NOTHING, time);
		float grown = back(phase(time, 2, 10)) * pull * (1 + 0.03F * (float) Math.sin(time * 0.9F));
		float hole = 1.35F * this.size * grown;
		float faster = 6 * (1 - pull);
		// Behind it all: a wide violet glow.
		bloom(this, mesh, x, y, z, 3 * this.size * grown, 0.7F, 0xFF6A2BD8);
		mesh.dot(EffectMesh.DOT, x, y, z, hole * 2.3F, 0, fade(0xFFFF9A4A, 0.75F));
		floorLight(mesh, x, ground, z, 6.5F * this.size, 0.45F * Math.min(1, grown), mix(0xFFFF8A3C, 0xFF8A4DFF, 0.5F + 0.5F * (float) Math.sin(time * 0.2F)));
		this.rotation.identity();
		mesh.shape(EffectShape.BALL, x, y, z, this.rotation, hole, 0xFF050208, 0);

		// The disc: soft rings below, and many streaks on top that run faster further inside.
		for (int i = 0; i < 6; i++) {
			float part = i / 5F;
			float radius = hole * 0.72F + part * 1.95F * this.size * grown;
			mesh.ring(x, y, z, this.one, this.other, radius, 0.3F * this.size * grown, 0.42F * this.size * grown, 44, fade(heat(part), 0.62F - 0.42F * part));
		}
		int streaks = this.few ? 34 : 84;
		for (int i = 0; i < streaks; i++) {
			float cycle = (time * 0.022F + this.fixed(i)) % 1;
			float part = (1 - cycle) * (1 - cycle);
			float radius = hole * 0.64F + part * 2.35F * this.size * grown;
			float angle = this.turned + i * GOLDEN + 7 * cycle * cycle + time * 0.11F + faster;
			// What comes towards you is brighter than what runs away.
			float side = 0.72F + 0.28F * (float) Math.cos(angle);
			float strong = smooth(0, 0.15F, cycle) * side * Math.min(1, grown * 1.4F);
			float high = (this.fixed(i + 100) - 0.5F) * 0.16F * this.size * part;
			this.streak(mesh, x, y, z, this.one, this.other, radius, radius + 0.08F * this.size, angle, 0.45F + 0.75F * cycle, high, (0.07F + 0.09F * this.fixed(i + 200)) * this.size, 5, mix(heat(part * 1.05F), WHITE, 0.25F * cycle), strong);
		}

		// The far side of the disc, bent up over the top, and the thin bright edge of the ball. Both face the camera.
		float edge = hole * 0.535F;
		mesh.ring(x, y, z, this.right, this.up, edge, hole * 0.03F, hole * 0.16F, 48, fade(0xFFFFB45A, 0.9F));
		mesh.ring(x, y, z, this.right, this.up, edge, hole * 0.015F, hole * 0.035F, 48, fade(0xFFFFFBEE, 1));
		for (int layer = 0; layer < 4; layer++) {
			float radius = hole * (0.62F + 0.11F * layer);
			int color = heat(0.05F + 0.17F * layer);
			float oldX = 0;
			float oldY = 0;
			float oldStrong = 0;
			for (int j = 0; j <= 18; j++) {
				double angle = Math.PI * (j / 18.0 * 1.3 - 0.15);
				float cos = (float) Math.cos(angle) * radius * (1.04F + 0.05F * layer);
				float sin = (float) Math.sin(angle) * radius;
				float strong = smooth(-0.35F, 0.6F, (float) Math.sin(angle)) * (0.72F + 0.28F * (float) Math.sin(j * 1.3F - time * 0.9F + layer * 2)) * (0.95F - 0.17F * layer);
				if (j > 0) {
					mesh.line(x + this.right.x * oldX + this.up.x * oldY, y + this.right.y * oldX + this.up.y * oldY, z + this.right.z * oldX + this.up.z * oldY, x + this.right.x * cos + this.up.x * sin, y + this.right.y * cos + this.up.y * sin, z + this.right.z * cos + this.up.z * sin, hole * 0.17F, hole * 0.17F, fade(color, oldStrong), fade(color, strong));
				}
				oldX = cos;
				oldY = sin;
				oldStrong = strong;
			}
		}

		// Two thin jets with knots of light that run along them.
		float jet = 2.7F * this.size * out(phase(time, 8, 15)) * pull;
		for (int way = -1; way <= 1 && jet > 0.05F; way += 2) {
			float farX = this.axis.x * jet * way;
			float farY = this.axis.y * jet * way;
			float farZ = this.axis.z * jet * way;
			float from = hole * 0.45F / jet;
			mesh.line(x + farX * from, y + farY * from, z + farZ * from, x + farX, y + farY, z + farZ, 0.42F * this.size, 0.1F, fade(0xFF7A5CFF, 0.7F), 0x004F7DFF);
			mesh.line(x + farX * from, y + farY * from, z + farZ * from, x + farX, y + farY, z + farZ, 0.12F * this.size, 0.03F, fade(0xFFEDE6FF, 0.95F), 0x00A6C8FF);
			for (int i = 0; i < 3; i++) {
				float part = (time * 0.07F + i / 3F) % 1;
				if (part > from) {
					mesh.dot(EffectMesh.DOT, x + farX * part, y + farY * part, z + farZ * part, 0.45F * this.size * (1 - 0.6F * part), 0, fade(0xFFC9B8FF, 1 - part));
				}
			}
		}

		// Rubble and stars from far away that spiral in from all sides.
		int rubble = this.few ? 14 : 34;
		for (int i = 0; i < rubble; i++) {
			float cycle = (time * 0.034F + this.fixed(i + 300)) % 1;
			float near = 1 - cycle;
			float far = (0.35F + 3.4F * near * (0.4F + 0.6F * near)) * this.size * (0.15F + 0.85F * pull);
			float angle = this.turned * 2 + i * GOLDEN + 6 * cycle * cycle + faster;
			float high = (this.fixed(i + 400) - 0.5F) * 3.6F * this.size * near * pull;
			float strong = smooth(0, 0.18F, cycle) * smooth(0, 3, time);
			int color = i % 3 == 0 ? 0xFFFFD79A : NEBULA[i % NEBULA.length];
			this.streak(mesh, x, y, z, EAST, SOUTH, far, far + 0.3F * this.size, angle, 0.35F + 0.5F * cycle, high, 0.13F * this.size, 4, color, strong);
			float atX = x + (float) Math.cos(angle) * far;
			float atZ = z + (float) Math.sin(angle) * far;
			if (i % 2 == 0) {
				this.rotation.rotationYXZ(time * 0.3F + i, time * 0.2F, 0);
				mesh.shape(EffectShape.CUBE, atX, y + high, atZ, this.rotation, (0.09F + 0.17F * this.fixed(i + 500)) * this.size * strong * smooth(0, 0.3F, near), mix(0xFF4A3A78, 0xFFFFC890, cycle), EffectMesh.FULL_BRIGHT);
			} else {
				mesh.dot(EffectMesh.SPARKLE, atX, y + high, atZ, 0.45F * this.size, angle, fade(color | 0x505050, strong));
			}
		}
		float shrink = phase(time, COLLAPSE, NOTHING);
		if (shrink > 0) {
			// The last light rushes in as closing rings.
			for (int i = 0; i < 3; i++) {
				float own = phase(shrink, i * 0.15F, 0.7F + i * 0.15F);
				mesh.ring(x, y, z, this.right, this.up, 3.4F * this.size * (1 - own * own), 0.1F * this.size, 0.5F * this.size * (1 - own), 40, fade(NEBULA[i], own * (1 - own) * 3));
			}
		}
	}

	private void star(EffectMesh mesh, float x, float y, float z, float ground, float after) {
		float size = this.size;
		// Clouds of colored gas that drift apart slowly.
		float open = out(phase(after, 0, 15));
		float gone = 1 - smooth(22, 37, after);
		int clouds = this.few ? 20 : 44;
		for (int i = 0; i < clouds; i++) {
			float part = (i + 0.5F) / clouds;
			float high = 1 - part * 2;
			float flat = (float) Math.sqrt(1 - high * high);
			float angle = this.turned + i * GOLDEN + after * (0.012F + 0.02F * this.fixed(i + 600)) + open * 0.8F;
			float far = (0.7F + 2 * this.fixed(i + 610)) * size * open + after * 0.012F * size;
			float big = (1.3F + 1.5F * this.fixed(i + 620)) * size * (0.35F + 0.65F * open);
			int color = mix(NEBULA[i % NEBULA.length], NEBULA[(i + 1) % NEBULA.length], phase(after, 6, 32));
			mesh.dot(EffectMesh.DOT, x + (float) Math.cos(angle) * flat * far, y + high * far * 0.75F, z + (float) Math.sin(angle) * flat * far, big, 0, fade(color, (0.3F + 0.14F * this.fixed(i + 630)) * gone * phase(after, 0, 2)));
		}
		int stars = this.few ? 26 : 64;
		for (int i = 0; i < stars; i++) {
			float high = 1 - (i + 0.5F) * 2 / stars;
			float flat = (float) Math.sqrt(1 - high * high);
			float angle = this.turned * 3 + i * GOLDEN + after * 0.012F;
			float far = (0.9F + 2.6F * this.fixed(i + 700)) * size * out(phase(after, 0, 12 + 8 * this.fixed(i + 710)));
			float twinkle = 0.5F + 0.5F * (float) Math.sin(after * (0.35F + 0.4F * this.fixed(i + 720)) + i * 1.7F);
			float strong = (0.25F + 0.75F * twinkle) * (1 - smooth(27, 38, after + 5 * this.fixed(i + 730)));
			mesh.dot(EffectMesh.SPARKLE, x + (float) Math.cos(angle) * flat * far, y + high * far, z + (float) Math.sin(angle) * flat * far, (0.2F + 0.42F * this.fixed(i + 740)) * size * (0.6F + 0.4F * twinkle), i, fade(i % 4 == 0 ? 0xFFFFE0A8 : i % 4 == 1 ? 0xFFFFB8E4 : 0xFFDCE8FF, strong));
		}
		// A small star stays in the middle and beats.
		float beat = 1 + 0.18F * (float) Math.sin(after * 0.8F);
		bloom(this, mesh, x, y, z, 1.5F * size * beat, gone, mix(0xFFFFB0E8, 0xFF7FD4FF, phase(after, 5, 30)));
		mesh.dot(EffectMesh.SPARKLE, x, y, z, 2.1F * size * beat, after * 0.03F, fade(WHITE, 0.85F * gone));
		floorLight(mesh, x, ground, z, 7 * size, 0.7F * gone, mix(0xFFFF9AD8, 0xFF6A4DFF, phase(after, 2, 20)));

		flash(this, mesh, x, y, z, 7 * size, after, 8, 0xFFE0C0FF);
		wave(this, mesh, x, ground, z, 4 * size, after - 1, 14, 0xFFC08CFF);
		wave(this, mesh, x, ground + 0.02F, z, 3.1F * size, after - 4, 18, 0xFF4FC8F0);
		float burst = phase(after, 0, 16);
		if (burst < 1) {
			float left = 1 - burst;
			float far = 3.5F * size * out(burst);
			// The shell: rings in three directions, and light that runs outwards on all sides.
			mesh.ring(x, y, z, this.one, this.other, far, 1.1F * size * left, 0.14F * size, 48, fade(0xFFC79BFF, left));
			mesh.ring(x, y, z, this.one, this.other, far * 0.74F, 0.5F * size * left, 0.12F * size, 48, fade(0xFFFFC46A, left));
			mesh.ring(x, y, z, this.right, this.up, far * 0.9F, 0.7F * size * left, 0.08F * size, 48, fade(0xFF6FD0FF, 0.7F * left));
			mesh.ring(x, y, z, this.right, this.up, far * 0.55F, 0.4F * size * left, 0.08F * size, 48, fade(0xFFFF7AC8, 0.8F * left));
			int rays = this.few ? 20 : 46;
			for (int i = 0; i < rays; i++) {
				float high = 1 - (i + 0.5F) * 2 / rays;
				float flat = (float) Math.sqrt(1 - high * high);
				float angle = this.turned + i * GOLDEN;
				float end = far * (0.75F + 0.6F * this.fixed(i + 800));
				float start = end * (0.15F + 0.75F * burst);
				float outX = (float) Math.cos(angle) * flat;
				float outZ = (float) Math.sin(angle) * flat;
				int color = HEAT[i % HEAT.length];
				mesh.line(x + outX * start, y + high * start, z + outZ * start, x + outX * end, y + high * end, z + outZ * end, 0.03F, (0.14F + 0.2F * this.fixed(i + 810)) * size * left, fade(color, 0.25F * left), fade(mix(color, WHITE, 0.4F * left), left));
			}
		}
		float blow = 1 - phase(after, 0, 19);
		if (blow > 0) {
			// Two big jets with a spiral of light around each.
			float reach = 3.9F * size * out(phase(after, 0, 7));
			for (int way = -1; way <= 1; way += 2) {
				float farX = this.axis.x * reach * way;
				float farY = this.axis.y * reach * way;
				float farZ = this.axis.z * reach * way;
				mesh.line(x, y, z, x + farX, y + farY, z + farZ, 0.8F * size * blow, 1.5F * size * blow, fade(0xFF8A4DFF, 0.75F * blow), 0x004FA0FF);
				mesh.line(x, y, z, x + farX, y + farY, z + farZ, 0.4F * size * blow, 0.5F * size * blow, fade(0xFFFF9AE0, blow), 0x00B08CFF);
				mesh.line(x, y, z, x + farX * 0.9F, y + farY * 0.9F, z + farZ * 0.9F, 0.2F * size * blow, 0.04F, fade(WHITE, blow), 0x00FFFFFF);
				for (int turn = 0; turn < 2; turn++) {
					float oldX = x;
					float oldY = y;
					float oldZ = z;
					for (int j = 1; j <= 12; j++) {
						float part = j / 12F;
						float angle = part * 8 - after * 0.6F + turn * TURN / 2;
						float wide = 0.55F * size * (float) Math.sqrt(part);
						float cos = (float) Math.cos(angle) * wide;
						float sin = (float) Math.sin(angle) * wide;
						float nowX = x + farX * part + this.one.x * cos + this.other.x * sin;
						float nowY = y + farY * part + this.one.y * cos + this.other.y * sin;
						float nowZ = z + farZ * part + this.one.z * cos + this.other.z * sin;
						int color = turn == 0 ? 0xFF6FD8FF : 0xFFFFC46A;
						mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.13F * size, 0.13F * size, fade(color, blow * (1.08F - part)), fade(color, blow * (1 - part)));
						oldX = nowX;
						oldY = nowY;
						oldZ = nowZ;
					}
				}
			}
		}
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		breakUp(this, mesh, x, ground, z, time, 2, 30, 0xFFFFC46A, 0xFFFF7AC8, 0xFFA66BFF, 0xFF6FC8FF);
		y += this.middle() + 0.05F * this.size * (float) Math.sin(time * 0.25F);
		this.rotation.rotationXYZ(0.36F, 0, 0.24F);
		this.rotation.transform(this.one.set(1, 0, 0));
		this.rotation.transform(this.other.set(0, 0, 1));
		this.rotation.transform(this.axis.set(0, 1, 0));
		float flat = Math.max(0.001F, (float) Math.sqrt(x * x + z * z));
		float far = Math.max(0.001F, (float) Math.sqrt(flat * flat + y * y));
		this.right.set(-z / flat, 0, x / flat);
		this.up.set(-x / flat * y / far, flat / far, -z / flat * y / far);
		if (time < NOTHING) {
			flash(this, mesh, x, y, z, 2.8F * this.size, time - 2, 6, 0xFFB98AFF);
			wave(this, mesh, x, ground, z, 2.8F * this.size, time - 3, 13, 0xFF8A4DFF);
			this.hole(mesh, x, y, z, ground, time);
		}
		if (time >= NOTHING - 2 && time < BURST) {
			// Half a breath of silence: only one point is left, and a thin glint.
			float tiny = phase(time, NOTHING - 2, BURST);
			bloom(this, mesh, x, y, z, (0.9F - 0.5F * tiny) * this.size, 1, 0xFFC9A0FF);
			float wide = 3 * this.size * (1 - tiny * tiny);
			mesh.line(x, y, z, x + this.right.x * wide, y, z + this.right.z * wide, 0.12F * this.size, 0, WHITE, 0x00A66BFF);
			mesh.line(x, y, z, x - this.right.x * wide, y, z - this.right.z * wide, 0.12F * this.size, 0, WHITE, 0x00A66BFF);
		}
		if (time >= BURST) {
			this.star(mesh, x, y, z, ground, time - BURST);
		}
	}
}

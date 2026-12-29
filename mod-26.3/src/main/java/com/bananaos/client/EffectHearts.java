package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;

/** Two ribbons of light draw a huge heart, a crystal heart beats in it, shatters, and small ones wind up around it. */
final class EffectHearts extends EffectShow {
	private static final int HIT = 5;
	private static final int DRAWN = 16;
	private static final int BEAT = 18;
	private static final int SECOND_BEAT = 25;
	private static final int BURST = 33;
	private static final int GATHER = 56;
	private static final int FINALE = 63;
	private static final int ROSE = 0xFFFF4B8E;
	private static final int PINK = 0xFFFF8FC0;
	private static final int LILAC = 0xFFC77BFF;
	private static final int RED = 0xFFFF2F55;
	private static final int GOLD = 0xFFFFD9A0;
	private static final int[] COLORS = {ROSE, WHITE, PINK, RED, LILAC};
	private static final ParticleOptions DUST = new DustParticleOptions(0xFF6FA5, 0.9F);
	private final float[] spot = new float[3];
	/** Where the last small heart of each strand was, to draw the light between them. */
	private final float[] strands = new float[6];

	@Override
	int length() {
		return 78;
	}

	/** The middle of the big heart. */
	private float top() {
		return this.height + 1.45F * this.size + this.room;
	}

	@Override
	void tick(int age) {
		double wide = this.width + this.room + 1.3 * this.size;
		if (age == 0) {
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 0.7F);
		}
		if (age == HIT) {
			this.dust(DUST, 24, this.width + this.room + 0.5, 0.12, 0.02);
			this.ball(DUST, 20, this.height / 2, 0.8 * this.size, 0);
		}
		if (age > HIT && age < DRAWN && age % 2 == 0) {
			for (int i = 0; i < 4; i++) {
				double angle = this.turned + i * TURN / 4 + age * 0.4;
				this.add(DUST, Math.cos(angle) * wide, this.height * (age - HIT) / 8.0, Math.sin(angle) * wide, 0, 0.02, 0);
			}
		}
		if (age == BEAT || age == SECOND_BEAT || age == BURST - 2) {
			this.sound(SoundEvents.WARDEN_HEARTBEAT, 0.7F, age == BEAT ? 1.3F : 1.55F);
		}
		if (age == BURST) {
			this.sound(SoundEvents.GLASS_BREAK, 0.35F, 1.4F);
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1.3F);
			this.ball(DUST, 44, this.top(), 1.2 * this.size, 0);
			for (int i = 0; i < 8; i++) {
				double angle = this.turned + i * TURN / 8;
				this.add(ParticleTypes.HEART, Math.cos(angle) * 1.6 * this.size, this.top() + this.range(-0.8F, 0.8F), Math.sin(angle) * 1.6 * this.size, 0, 0, 0);
			}
			int shards = this.few ? 16 : 34;
			for (int i = 0; i < shards; i++) {
				double up = 1 - (i + 0.5) * 2 / shards;
				double flat = Math.sqrt(1 - up * up);
				double angle = this.turned + i * GOLDEN;
				double fast = this.range(0.2F, 0.42F) * this.size;
				double outX = Math.cos(angle) * flat;
				double outZ = Math.sin(angle) * flat;
				Piece shard = this.piece(EffectShape.CRYSTAL, this.x + outX * 0.5 * this.size, this.y + this.top() + up * 0.5 * this.size, this.z + outZ * 0.5 * this.size, outX * fast, up * fast + 0.12, outZ * fast, (i % 4 == 0 ? 0.75F : this.range(0.25F, 0.5F)) * this.size, 26 + i % 9);
				if (shard != null) {
					shard.color = i % 3 == 0 ? 0xFFFFC4DA : i % 3 == 1 ? 0xFFFF7FA8 : 0xFFFF5A8A;
					shard.trail = i % 3 == 0 ? LILAC : ROSE;
					shard.cold = 0xFFFF9CC4;
					shard.drag = 0.94F;
					shard.gravity = 0.03F;
				}
			}
		}
		if (age > BURST + 4 && age < FINALE && age % 3 == 0) {
			for (int i = 0; i < 3; i++) {
				double angle = this.range(0, TURN);
				double out = this.room + this.range(0.6F, 2.8F) * this.size;
				this.add(DUST, Math.cos(angle) * out, this.top() + this.range(0, 1.6F) * this.size, Math.sin(angle) * out, 0, -0.05, 0);
			}
		}
		if (age == FINALE) {
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.7F);
			this.ball(DUST, 30, this.top(), 2.2 * this.size, 0);
		}
	}

	/** The bump of a heartbeat: a strong one and a weaker one right after. */
	private static float beat(float time) {
		return bump(time - BEAT) + 0.5F * bump(time - BEAT - 3) + 1.2F * bump(time - SECOND_BEAT) + 0.6F * bump(time - SECOND_BEAT - 3);
	}

	private static float bump(float time) {
		return time <= 0 || time > 6 ? 0 : (float) (Math.sin(Math.PI * Math.min(1, time / 3)) * Math.exp(-time * 0.2F));
	}

	/** Light with a white core. */
	private void glow(EffectMesh mesh, float ax, float ay, float az, float bx, float by, float bz, float wide, int color, float strongA, float strongB) {
		mesh.line(ax, ay, az, bx, by, bz, wide * 3.4F, wide * 3.4F, fade(color, strongA * 0.4F), fade(color, strongB * 0.4F));
		mesh.line(ax, ay, az, bx, by, bz, wide, wide, fade(mix(color, WHITE, 0.55F), strongA), fade(mix(color, WHITE, 0.55F), strongB));
	}

	/** The outline of a heart whose colors run around it. */
	private void outline(EffectMesh mesh, float x, float y, float z, float heading, float size, float wide, float time, float strong) {
		if (strong <= 0.01F) {
			return;
		}
		float cos = (float) Math.cos(heading);
		float sin = (float) Math.sin(heading);
		int parts = 40;
		float oldX = 0;
		float oldY = 0;
		for (int i = 0; i <= parts; i++) {
			float nextX = (float) EffectShape.heartX(i / (double) parts) * size;
			float nextY = (float) EffectShape.heartY(i / (double) parts) * size;
			if (i > 0) {
				int color = mix(ROSE, LILAC, 0.5F + 0.5F * (float) Math.sin(i * TURN / 20 - time * 0.35F));
				this.glow(mesh, x + oldX * cos, y + oldY, z - oldX * sin, x + nextX * cos, y + nextY, z - nextX * sin, wide, color, strong, strong);
			}
			oldX = nextX;
			oldY = nextY;
		}
	}

	/** Where a ribbon is: first it winds up from the floor, then it runs along one half of the heart. */
	private void ribbon(int side, float along, float heading, float big) {
		if (along < 0.5F) {
			float up = along * 2;
			float angle = heading + side * TURN / 2 + up * 7;
			float wide = (this.width + 1.4F * this.size + this.room) * (1 - smooth(0.55F, 1, up));
			this.spot[0] = (float) Math.cos(angle) * wide;
			this.spot[1] = (this.top() - 0.47F * big) * up * (0.6F + 0.4F * up) + 0.05F;
			this.spot[2] = (float) Math.sin(angle) * wide;
		} else {
			double turn = 0.5 + (side == 0 ? -1 : 1) * (along - 0.5);
			float across = (float) EffectShape.heartX(turn) * big;
			this.spot[0] = across * (float) Math.cos(heading);
			this.spot[1] = this.top() + (float) EffectShape.heartY(turn) * big;
			this.spot[2] = -across * (float) Math.sin(heading);
		}
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float top = y + this.top();
		float middle = y + this.height / 2;
		// The heart faces whoever looks and only rocks a little.
		float flat = (float) Math.sqrt(x * x + z * z);
		float heading = (flat < 0.05F ? this.turned : (float) Math.atan2(-x, -z)) + 0.3F * (float) Math.sin(time * 0.13F);
		float all = smooth(0, HIT, time) * (1 - smooth(FINALE + 2, 77, time));
		floorLight(mesh, x, ground, z, 7 * this.size, all * (0.5F + 0.4F * beat(time)), mix(ROSE, LILAC, 0.5F + 0.5F * (float) Math.sin(time * 0.12F)));
		breakUp(this, mesh, x, ground, z, time, 2, 28, COLORS);
		this.windUp(mesh, x, middle, z, ground, time);
		flash(this, mesh, x, middle, z, 3.4F * this.size, time - HIT, 6, PINK);
		wave(this, mesh, x, ground, z, 3.4F * this.size, time - HIT, 15, ROSE);
		wave(this, mesh, x, ground, z, 2.1F * this.size, time - HIT - 2, 18, LILAC);
		wave(this, mesh, x, ground, z, 2.7F * this.size, time - BEAT, 11, PINK);
		wave(this, mesh, x, ground, z, 3.1F * this.size, time - SECOND_BEAT, 11, PINK);
		wave(this, mesh, x, ground, z, 4 * this.size, time - BURST, 17, ROSE);
		wave(this, mesh, x, ground, z, 2.6F * this.size, time - BURST - 3, 18, LILAC);
		if (time < BURST + 0.5F) {
			this.bigHeart(mesh, x, y, z, top, heading, time);
		} else {
			this.shattered(mesh, x, y, z, top, heading, time - BURST);
			this.smallHearts(mesh, x, y, z, top, time - BURST);
		}
		this.glitter(mesh, x, y, z, ground, time - BURST - 1);
	}

	/** Specks of light that are pulled in from all sides. */
	private void windUp(EffectMesh mesh, float x, float middle, float z, float ground, float time) {
		if (time >= HIT + 1) {
			return;
		}
		int count = this.few ? 16 : 32;
		for (int i = 0; i < count; i++) {
			float own = phase(time, this.fixed(i) * 1.5F, HIT + 0.5F);
			if (own <= 0 || own >= 1) {
				continue;
			}
			float up = 1 - (i + 0.5F) * 2 / count;
			float wide = (float) Math.sqrt(1 - up * up);
			float far = (3.3F * this.size + this.room) * (1 - own * own);
			float tail = far + 0.9F * this.size * own;
			float angle = i * GOLDEN + this.turned + own;
			float outX = (float) Math.cos(angle) * wide;
			float outZ = (float) Math.sin(angle) * wide;
			int color = COLORS[i % COLORS.length];
			float atY = Math.max(ground + 0.05F, middle + up * far);
			mesh.line(x + outX * far, atY, z + outZ * far, x + outX * tail, Math.max(ground + 0.05F, middle + up * tail), z + outZ * tail, 0.12F * this.size, 0.02F, fade(color, own), color & 0xFFFFFF);
			mesh.dot(EffectMesh.SPARKLE, x + outX * far, atY, z + outZ * far, 0.4F * this.size, time * 0.3F + i, fade(color, own));
		}
		float in = phase(time, 0, HIT);
		mesh.ring(x, ground, z, EAST, SOUTH, this.room + (3.2F - 2.6F * in * in) * this.size, 0.1F * this.size, 0.6F * this.size, 40, fade(PINK, 0.8F * in));
		bloom(this, mesh, x, middle, z, 1.6F * this.size * in, in * (1 - phase(time, HIT, HIT + 1)), ROSE);
	}

	private void bigHeart(EffectMesh mesh, float x, float y, float z, float top, float heading, float time) {
		float beat = beat(time);
		float big = 4.3F * this.size * (1 + 0.07F * beat);
		float head = 1.02F * phase(time, HIT - 1, DRAWN);
		if (time > HIT - 1 && time < DRAWN + 9) {
			int parts = 56;
			for (int side = 0; side < 2; side++) {
				int color = side == 0 ? ROSE : LILAC;
				this.ribbon(side, 0, heading, big);
				float oldX = this.spot[0];
				float oldY = this.spot[1];
				float oldZ = this.spot[2];
				for (int i = 1; i <= parts; i++) {
					float along = Math.min(head, i / (float) parts);
					this.ribbon(side, Math.min(1, along), heading, big);
					// The winding part goes out from below, the heart stays.
					float left = along > 0.5F ? 1 - phase(time, DRAWN, DRAWN + 3) : 1 - phase(time, DRAWN - 5 + along * 14, DRAWN + 1 + along * 14);
					if (left > 0) {
						this.glow(mesh, x + oldX, y + oldY, z + oldZ, x + this.spot[0], y + this.spot[1], z + this.spot[2], 0.13F * this.size, color, left, left);
					}
					oldX = this.spot[0];
					oldY = this.spot[1];
					oldZ = this.spot[2];
					if (along >= head) {
						break;
					}
				}
				float tip = 1 - phase(time, DRAWN, DRAWN + 3);
				bloom(this, mesh, x + oldX, y + oldY, z + oldZ, 0.75F * this.size, tip, color);
				mesh.dot(EffectMesh.SPARKLE, x + oldX, y + oldY, z + oldZ, 1.3F * this.size * tip, time * 0.4F, fade(WHITE, tip));
			}
			flash(this, mesh, x, top + 0.22F * big, z, 2 * this.size, time - DRAWN, 5, PINK);
		}
		float ready = phase(time, DRAWN, DRAWN + 2);
		this.outline(mesh, x, top, z, heading, big, (0.13F + 0.07F * beat) * this.size, time, ready);
		// The crystal heart in the middle. It trembles right before it breaks.
		float grown = back(phase(time, 9, 18));
		if (time > 9) {
			float strain = smooth(BURST - 5, BURST, time);
			float inner = 2 * this.size * grown * (1 + 0.24F * beat) * (1 + 0.3F * strain);
			float shake = strain * 0.06F * this.size;
			float atX = x + shake * (float) Math.sin(time * 5);
			float atY = top + shake * (float) Math.cos(time * 6);
			bloom(this, mesh, atX, atY, z, inner * 1.2F, 0.55F + 0.4F * beat + 0.4F * strain, ROSE);
			this.rotation.rotationY(heading + (1 - phase(time, 9, 20)) * 5 + 0.25F * (float) Math.sin(time * 0.3F));
			mesh.shape(EffectShape.HEART, atX, atY, z, this.rotation, inner, mix(WHITE, 0xFFFFD0E0, strain), EffectMesh.FULL_BRIGHT);
			for (int i = 0; i < 6; i++) {
				float angle = time * 0.22F + i * TURN / 6;
				float wide = 1.25F * this.size * grown;
				mesh.dot(EffectMesh.SPARKLE, atX + (float) Math.cos(angle) * wide, atY + 0.35F * this.size * (float) Math.sin(angle * 2 + i), z + (float) Math.sin(angle) * wide, 0.5F * this.size, angle, fade(i % 2 == 0 ? GOLD : WHITE, grown * 0.9F));
			}
		}
		for (int i = 0; i < 2; i++) {
			float own = time - (i == 0 ? BEAT : SECOND_BEAT);
			if (own > 0 && own < 11) {
				this.outline(mesh, x, top, z, heading, (2 + 4.2F * out(own / 11)) * this.size, 0.16F * this.size, time, 0.9F * (1 - own / 11));
				if (own > 2) {
					this.outline(mesh, x, top, z, heading, (1.6F + 3 * out((own - 2) / 9)) * this.size, 0.08F * this.size, time + 9, 0.7F * (1 - own / 11));
				}
			}
		}
	}

	/** The big light when it breaks: hearts of light, rings and rays. */
	private void shattered(EffectMesh mesh, float x, float y, float z, float top, float heading, float after) {
		flash(this, mesh, x, top, z, 5 * this.size, after, 7, PINK);
		bloom(this, mesh, x, top, z, 2.6F * this.size, 1 - phase(after, 0, 14), ROSE);
		if (after < 15) {
			float left = 1 - after / 15;
			this.outline(mesh, x, top, z, heading, (4.3F + 2.6F * out(after / 15)) * this.size, 0.2F * this.size * left, after, left);
			this.outline(mesh, x, top, z, heading, (2 + 3 * out(after / 15)) * this.size, 0.12F * this.size, after + 9, left * 0.8F);
			mesh.ring(x, top, z, EAST, SOUTH, this.room + (0.5F + 3.1F * out(after / 15)) * this.size, 0.7F * this.size, 0.1F * this.size, 40, fade(LILAC, left * 0.8F));
			int rays = this.few ? 10 : 20;
			for (int i = 0; i < rays; i++) {
				float up = 1 - (i + 0.5F) * 2 / rays;
				float wide = (float) Math.sqrt(1 - up * up);
				float angle = this.turned + i * GOLDEN;
				float outX = (float) Math.cos(angle) * wide;
				float outZ = (float) Math.sin(angle) * wide;
				float far = (0.6F + (2.4F + this.fixed(i + 20)) * out(after / 15)) * this.size;
				float near = far * smooth(0, 14, after);
				int color = COLORS[i % COLORS.length];
				mesh.line(x + outX * far, top + up * far, z + outZ * far, x + outX * near, top + up * near, z + outZ * near, 0.2F * this.size * left, 0.03F, fade(color, left), color & 0xFFFFFF);
			}
		}
	}

	/** They fly onto two strands that wind upwards, gather into a ring and burst softly. */
	private void smallHearts(EffectMesh mesh, float x, float y, float z, float top, float after) {
		int count = this.few ? 20 : 44;
		float gather = smooth(GATHER - BURST, FINALE - BURST, after);
		float last = after - (FINALE - BURST);
		float gone = phase(last, 1, 13);
		if (gone >= 1) {
			return;
		}
		float tall = this.top() + 1.7F * this.size;
		for (int i = 0; i < count; i++) {
			int arm = i % 2;
			float along = i / (float) count;
			float flown = back(phase(after - this.fixed(i) * 3, 0, 11));
			float climb = (along + after * 0.007F) % 1;
			float ends = smooth(0, 0.08F, climb) * (1 - smooth(0.92F, 1, climb));
			ends += (1 - ends) * gather;
			float angle = this.turned + arm * TURN / 2 + climb * TURN * 1.35F + after * 0.12F;
			float wide = (1.75F + 0.35F * (float) Math.sin(climb * 9 + after * 0.15F)) * this.size + this.room;
			float circle = this.turned + along * TURN + after * 0.2F;
			float circleWide = (2.3F - 0.5F * smooth(-4, 0, last) + 2.1F * out(phase(last, 0, 13))) * this.size + this.room;
			float atX = ((float) Math.cos(angle) * wide * (1 - gather) + (float) Math.cos(circle) * circleWide * gather) * flown;
			float atZ = ((float) Math.sin(angle) * wide * (1 - gather) + (float) Math.sin(circle) * circleWide * gather) * flown;
			float home = (0.25F + climb * tall) * (1 - gather) + (this.top() + 0.18F * (float) Math.sin(circle * 2) * this.size * (1 + phase(last, 0, 13))) * gather;
			float atY = this.top() + (home - this.top()) * flown;
			float big = (i % 5 == 0 ? 0.62F : 0.28F + 0.16F * this.fixed(i + 90)) * this.size * phase(after, 0, 4) * ends * (1 - gone * gone);
			int color = COLORS[i % COLORS.length];
			mesh.dot(EffectMesh.DOT, x + atX, y + atY, z + atZ, big * 2.6F, 0, fade(color == WHITE ? PINK : color, 0.55F * (1 - gone)));
			this.rotation.rotationY(after * 0.18F + i).rotateZ(0.3F * (float) Math.sin(after * 0.3F + i));
			mesh.shape(EffectShape.SMALL_HEART, x + atX, y + atY, z + atZ, this.rotation, big, color, EffectMesh.FULL_BRIGHT);
			// Light behind each of them, along the way it came.
			float back = 0.32F;
			float turn = gather > 0.5F ? circle : angle;
			float tailX = atX - (float) -Math.sin(turn) * back * 2.6F * this.size;
			float tailZ = atZ - (float) Math.cos(turn) * back * 2.6F * this.size;
			mesh.line(x + atX, y + atY, z + atZ, x + tailX, y + atY - 0.12F * this.size * (1 - gather), z + tailZ, big * 0.7F, 0.02F, fade(color, 0.7F * (1 - gone)), color & 0xFFFFFF);
		}
		// The two strands themselves.
		float strong = phase(after, 7, 13) * (1 - gather);
		if (strong > 0) {
			for (int arm = 0; arm < 2; arm++) {
				for (int i = 0; i <= 30; i++) {
					float climb = i / 30F;
					float angle = this.turned + arm * TURN / 2 + climb * TURN * 1.35F + after * 0.12F;
					float wide = (1.75F + 0.35F * (float) Math.sin(climb * 9 + after * 0.15F)) * this.size + this.room;
					float atX = x + (float) Math.cos(angle) * wide;
					float atY = y + 0.25F + climb * tall;
					float atZ = z + (float) Math.sin(angle) * wide;
					if (i > 0) {
						float pulse = strong * (float) Math.sin(Math.PI * climb) * (0.55F + 0.45F * (float) Math.sin(climb * 14 - after * 0.6F));
						this.glow(mesh, this.strands[arm * 3], this.strands[arm * 3 + 1], this.strands[arm * 3 + 2], atX, atY, atZ, 0.08F * this.size, arm == 0 ? ROSE : LILAC, pulse, pulse);
					}
					this.strands[arm * 3] = atX;
					this.strands[arm * 3 + 1] = atY;
					this.strands[arm * 3 + 2] = atZ;
				}
			}
		}
		if (last > 0) {
			float left = 1 - phase(last, 0, 12);
			bloom(this, mesh, x, top, z, 3 * this.size, left * 0.8F, PINK);
			mesh.ring(x, top, z, EAST, SOUTH, this.room + (1.6F + 2.4F * out(phase(last, 0, 12))) * this.size, 0.6F * this.size, 0.15F * this.size, 40, fade(PINK, left));
			mesh.ring(x, top, z, EAST, SOUTH, this.room + (1 + 1.6F * out(phase(last, 0, 12))) * this.size, 0.4F * this.size, 0.1F * this.size, 40, fade(LILAC, left * 0.8F));
		}
	}

	/** Rose-colored glitter that rains down and twinkles. */
	private void glitter(EffectMesh mesh, float x, float y, float z, float ground, float after) {
		if (after <= 0) {
			return;
		}
		int count = this.few ? 28 : 60;
		for (int i = 0; i < count; i++) {
			float own = after - this.fixed(i + 300) * 18;
			float left = 1 - phase(own, 16, 25);
			if (own <= 0 || left <= 0) {
				continue;
			}
			float angle = i * GOLDEN + this.turned + own * 0.03F;
			float wide = this.room + (0.4F + 2.9F * this.fixed(i + 400)) * this.size * out(phase(own, 0, 9));
			float atY = y + this.top() + (1.7F * this.fixed(i + 500) - 0.115F * own) * this.size;
			float blink = 0.5F + 0.5F * (float) Math.sin(own * 1.1F + i * 2);
			mesh.dot(EffectMesh.SPARKLE, x + (float) Math.cos(angle) * wide, Math.max(ground + 0.1F, atY), z + (float) Math.sin(angle) * wide, (0.2F + 0.35F * blink) * this.size, i + own * 0.1F, fade(i % 3 == 0 ? GOLD : i % 3 == 1 ? PINK : LILAC, left * (0.35F + 0.65F * blink)));
		}
	}
}

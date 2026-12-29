package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;

/** A tornado of autumn leaves bursts, comes back together as a glowing tree, and the crown blows away between fireflies. */
final class EffectLeaves extends EffectShow {
	private static final int HIT = 5;
	private static final int BURST = 27;
	private static final int TREE = 41;
	private static final int BLOW = 54;
	private static final int GOLD = 0xFFFFC04A;
	private static final int AMBER = 0xFFFF8A2E;
	private static final int[] COLORS = {0xFFFFC02E, 0xFFF2762A, 0xFFD8432B, 0xFFFFDD55, 0xFFC8562A, 0xFFB4C63C};
	private static final ParticleOptions[] SMALL = {ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFF2C230), ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFE0762A), ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFC8452C)};
	private final float[] spot = new float[3];

	@Override
	int length() {
		return 80;
	}

	private int count() {
		return this.few ? 60 : 125;
	}

	/** How high the middle of the crown is above the feet. */
	private float crown() {
		return this.height + 1.65F * this.size;
	}

	private float sway(float along, float time) {
		return 0.32F * along * along * this.size * (float) Math.sin(time * 0.3F + along * 2.4F);
	}

	/** How wide the whirlwind is at a height from 0 to 1. */
	private float funnel(float along, float time) {
		float swell = 1 + 0.25F * smooth(12, BURST - 5, time) - 0.35F * smooth(BURST - 4, BURST, time);
		return this.width + this.room + ((0.3F + 2.1F * along * (0.35F + 0.65F * along)) * swell + 2.4F * (1 - out(phase(time, 0, HIT + 1)))) * this.size;
	}

	private float top() {
		return this.height + 2.9F * this.size;
	}

	/** Where a leaf is: in the whirlwind, thrown outwards or in the crown of the tree. */
	private void place(int i, float time) {
		float share = (i + 0.5F) / this.count();
		float turning = Math.min(time, BURST) + 0.35F * Math.max(0, time - BURST);
		int layer = i % 3;
		float along = Math.max(0, Math.min(1, share + 0.05F * (float) Math.sin(time * 0.25F + i)));
		float wide = this.funnel(along, Math.min(time, BURST)) + (0.45F * this.fixed(i) + 0.22F * layer) * this.size;
		wide += (1.3F + 0.8F * this.fixed(i + 300)) * this.size * out(phase(time, BURST, BURST + 7));
		float angle = this.turned + i * GOLDEN + (layer == 1 ? -1 : 1) * turning * (0.44F - 0.16F * share + 0.04F * layer);
		float x = (float) Math.cos(angle) * wide + this.sway(along, time);
		float y = 0.15F + along * this.top() * (0.35F + 0.65F * smooth(0, 9, time));
		float z = (float) Math.sin(angle) * wide;
		float together = smooth(BURST + 5 + 4 * this.fixed(i + 400), TREE + 2 * this.fixed(i + 400), time);
		if (together > 0) {
			float up = 1 - 2 * share;
			float flat = (float) Math.sqrt(1 - up * up);
			float deep = (0.72F + 0.38F * this.fixed(i + 500)) * (1 + 0.05F * (float) Math.sin(time * 0.35F)) * this.size;
			float around = this.turned + i * GOLDEN + time * 0.025F;
			x += ((float) Math.cos(around) * (flat * 2.35F * deep + this.room * 0.5F) - x) * together;
			y += (this.crown() + Math.max(-0.55F, up) * 1.55F * deep - y) * together;
			z += ((float) Math.sin(around) * (flat * 2.35F * deep + this.room * 0.5F) - z) * together;
		}
		this.spot[0] = x;
		this.spot[1] = y;
		this.spot[2] = z;
	}

	private float big(int i) {
		return (i % 5 == 0 ? 0.72F : i % 2 == 0 ? 0.54F : 0.38F) * (0.85F + 0.3F * this.fixed(i + 100)) * this.size;
	}

	@Override
	void tick(int age) {
		if (age == 0) {
			this.sound(SoundEvents.AZALEA_LEAVES_BREAK, 0.7F, 0.7F);
		}
		if (age == HIT) {
			this.sound(SoundEvents.ENDER_DRAGON_FLAP, 0.2F, 1.3F);
			this.dust(ParticleTypes.POOF, 26, this.width + 0.4, 0.22, 0.03);
		}
		if (age > HIT && age < BURST && age % 3 == 0) {
			this.dust(ParticleTypes.POOF, 5, this.width + this.room + 0.7 * this.size, 0.08, 0.05);
		}
		if (age < BLOW && age % 2 == 0) {
			double angle = this.turned + age * 0.9;
			double wide = this.width + this.room + 1.7 * this.size;
			this.add(SMALL[age / 2 % SMALL.length], Math.cos(angle) * wide, this.height + 0.03 * age, Math.sin(angle) * wide, 0, 0, 0);
		}
		if (age == BURST) {
			this.sound(SoundEvents.AZALEA_LEAVES_BREAK, 0.8F, 1.2F);
			this.dust(ParticleTypes.POOF, 24, this.width + 0.8, 0.3, 0.04);
		}
		if (age == BLOW) {
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.9F);
			for (int i = 0; i < this.count(); i++) {
				this.place(i, BLOW);
				float wide = Math.max(0.1F, (float) Math.sqrt(this.spot[0] * this.spot[0] + this.spot[2] * this.spot[2]));
				float outX = this.spot[0] / wide;
				float outZ = this.spot[2] / wide;
				float fast = this.range(0.1F, 0.38F) * this.size;
				Piece leaf = this.piece(EffectShape.LEAVES[i % 3], this.x + this.spot[0], this.y + this.spot[1], this.z + this.spot[2], outX * fast - outZ * 0.12, this.range(-0.02F, 0.3F), outZ * fast + outX * 0.12, this.big(i), 21 + this.random.nextInt(8));
				if (leaf != null) {
					leaf.color = COLORS[i % COLORS.length];
					leaf.cold = leaf.color;
					leaf.start.rotationYXZ(this.range(0, TURN), this.range(-0.12F, 0.12F), 0);
					leaf.rests = true;
					leaf.turn(this.range(0, TURN));
					leaf.gravity = this.range(0.012F, 0.022F);
					leaf.drag = 0.9F;
					leaf.sway = 0.05F;
					leaf.spin = this.range(0.14F, 0.34F);
					leaf.bounce = 0;
					leaf.trail = i % 6 == 0 ? GOLD : 0;
				}
			}
			for (int i = 0; i < 30; i++) {
				double angle = i * GOLDEN;
				double wide = this.range(0.5F, 2.4F) * this.size + this.room;
				this.add(SMALL[i % SMALL.length], Math.cos(angle) * wide, this.crown() + this.range(-0.8F, 1), Math.sin(angle) * wide, 0, 0, 0);
			}
		}
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		breakUp(this, mesh, x, ground, z, time, 2, 24, GOLD, AMBER, 0xFFE2452E, 0xFFFFE9A0);
		float charge = smooth(0, HIT, time) * (1 - smooth(HIT, HIT + 5, time));
		bloom(this, mesh, x, y + this.height * 0.5F, z, 1.4F * s, charge, GOLD);
		flash(this, mesh, x, y + this.height * 0.5F, z, 2.8F * s, time - HIT, 5, 0xFFFFC765);
		wave(this, mesh, x, ground, z, 3 * s, time - HIT, 13, AMBER);
		float shining = smooth(1, 8, time) * (1 - smooth(68, 80, time));
		floorLight(mesh, x, ground, z, (6.2F + 0.4F * (float) Math.sin(time * 0.3F)) * s + this.room, 0.5F * shining, mix(AMBER, GOLD, 0.5F + 0.5F * (float) Math.sin(time * 0.14F)));
		// The burst: one ring over the floor, others higher up and slower, and a short wall of light.
		float burst = time - BURST;
		wave(this, mesh, x, ground + 0.01F, z, 3.8F * s, burst, 14, GOLD);
		wave(this, mesh, x, y + this.height * 0.8F, z, 3.3F * s, burst - 1, 13, 0xFFFFDC8A);
		wave(this, mesh, x, y + this.height + 1.6F * s, z, 2.8F * s, burst - 2, 13, AMBER);
		flash(this, mesh, x, y + this.height * 0.8F, z, 4 * s, burst, 6, 0xFFFFC04A);
		if (burst > 0 && burst < 9) {
			mesh.wall(x, ground, z, this.width + this.room + (0.4F + 2.6F * out(burst / 9)) * s, 1.7F * s, 36, fade(GOLD, 0.6F * (1 - burst / 9)));
		}
		this.wind(mesh, x, y, z, ground, time);
		this.tree(mesh, x, y, z, ground, time);
		// At the end of that tick they fly on by themselves.
		if (time < BLOW + 1) {
			float calmer = 1 - 0.8F * smooth(BURST + 6, TREE, time);
			for (int i = 0; i < this.count(); i++) {
				this.place(i, Math.min(BLOW, time));
				float size = this.big(i) * back(phase(time, this.fixed(i) * 4, 5 + this.fixed(i) * 4));
				float tumble = Math.min(time, BURST + 6) + (time > BURST + 6 ? 0.2F * (time - BURST - 6) : 0);
				this.rotation.rotationYXZ(tumble * 0.4F + i, 0.35F + (float) Math.sin(tumble * 0.35F + i) * (0.3F + 0.8F * calmer), tumble * 0.3F + i * 2);
				int color = COLORS[i % COLORS.length];
				mesh.shape(EffectShape.LEAVES[i % 3], x + this.spot[0], y + this.spot[1], z + this.spot[2], this.rotation, size, color, i % 4 == 0 || time > TREE - 4 ? EffectMesh.FULL_BRIGHT : this.light);
				if (i % 4 == 0) {
					float oldX = x + this.spot[0];
					float oldY = y + this.spot[1];
					float oldZ = z + this.spot[2];
					mesh.dot(EffectMesh.DOT, oldX, oldY, oldZ, size * 1.9F, 0, fade(color, 0.35F));
					if (time > 2 && time < TREE) {
						this.place(i, time - 1.3F);
						mesh.line(oldX, oldY, oldZ, x + this.spot[0], y + this.spot[1], z + this.spot[2], size * 0.4F, 0.02F, fade(color, 0.6F), color & 0xFFFFFF);
					}
				}
			}
		}
		this.fireflies(mesh, x, y, z, time);
	}

	/** Ribbons of glowing wind around the funnel, some the other way round, and rings of dust at its foot. */
	private void wind(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		float windy = smooth(0, 4, time) * (1 - smooth(BURST, BURST + 6, time));
		if (windy <= 0) {
			return;
		}
		int parts = this.few ? 14 : 24;
		float loose = 1.9F * s * out(phase(time, BURST, BURST + 6));
		for (int arm = 0; arm < 7; arm++) {
			int way = arm % 3 == 2 ? -1 : 1;
			int color = arm % 3 == 0 ? GOLD : arm % 3 == 1 ? 0xFFFFE6AE : AMBER;
			float oldX = 0;
			float oldY = 0;
			float oldZ = 0;
			for (int i = 0; i <= parts; i++) {
				float along = i / (float) parts;
				float angle = this.turned + arm * TURN / 7 + way * (time * (0.42F + 0.02F * arm) - along * 4.4F);
				float wide = this.funnel(along, Math.min(time, BURST)) + loose + 0.12F * arm * s;
				float nowX = x + (float) Math.cos(angle) * wide + this.sway(along, time);
				float nowY = ground + 0.08F + along * this.top() * (0.35F + 0.65F * smooth(0, 9, time));
				float nowZ = z + (float) Math.sin(angle) * wide;
				if (i > 0) {
					float strong = windy * (float) Math.sin(along * Math.PI) * (0.65F + 0.35F * (float) Math.sin(along * 14 - time * 0.8F + arm));
					int now = fade(color, 0.4F * strong);
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.45F * s, 0.45F * s, now, now);
					now = fade(0xFFFFF6DC, 0.7F * strong);
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.06F * s, 0.06F * s, now, now);
				}
				oldX = nowX;
				oldY = nowY;
				oldZ = nowZ;
			}
		}
		for (int i = 0; i < 3; i++) {
			float own = (time * 0.09F + i / 3F) % 1;
			mesh.ring(x, ground + 0.03F + own * 0.2F, z, EAST, SOUTH, this.width + this.room + (0.4F + 1.5F * own) * s, 0.35F * s, 0.35F * s, 32, fade(0xFFD9A35C, 0.5F * windy * (float) Math.sin(own * Math.PI)));
		}
	}

	/** Roots, a hollow twisted trunk and branches, all of light. Whoever stands there is inside the trunk. */
	private void tree(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		float grown = out(phase(time, BURST + 5, TREE + 1));
		float left = 1 - smooth(BLOW + 1, BLOW + 15, time);
		float crownY = y + this.crown();
		flash(this, mesh, x, crownY, z, 4.2F * s, time - BLOW, 7, 0xFFFFC04A);
		wave(this, mesh, x, ground + 0.02F, z, 3.6F * s, time - BLOW, 16, GOLD);
		wave(this, mesh, x, crownY, z, 3.4F * s, time - BLOW, 13, AMBER);
		wave(this, mesh, x, ground + 0.02F, z, 2.2F * s, time - TREE, 10, 0xFFFFE08A);
		if (grown <= 0 || left <= 0) {
			return;
		}
		float pulse = 0.85F + 0.15F * (float) Math.sin(time * 0.45F);
		float full = smooth(BURST + 9, TREE + 2, time) * left * pulse;
		bloom(this, mesh, x, crownY, z, 2.3F * s, 0.8F * full, mix(AMBER, GOLD, 0.6F));
		int strands = this.few ? 6 : 10;
		int parts = 18;
		float neck = this.crown() - 0.9F * s;
		for (int strand = 0; strand < strands; strand++) {
			float oldX = 0;
			float oldY = 0;
			float oldZ = 0;
			float reach = (1.1F + 0.6F * this.fixed(strand + 700)) * s;
			for (int i = 0; i <= parts; i++) {
				float along = i / (float) parts;
				if (along > grown * 1.05F) {
					break;
				}
				// Wide roots, narrow in the middle, and out again into the crown.
				float root = Math.max(0, 1 - along / 0.22F);
				float branch = Math.max(0, (along - 0.58F) / 0.42F);
				float wide = (this.width + 0.1F * s) * (1 - 0.35F * along) + this.room * 0.7F + root * root * 0.95F * s + (float) Math.pow(branch, 1.3) * reach;
				float angle = this.turned + strand * TURN / strands + along * 2.6F + 0.06F * (float) Math.sin(time * 0.2F + strand);
				float nowX = x + (float) Math.cos(angle) * wide;
				float nowY = ground + 0.05F + (along < 0.58F ? along / 0.58F * neck : neck + branch * (0.9F + 0.9F * this.fixed(strand + 720)) * s);
				float nowZ = z + (float) Math.sin(angle) * wide;
				if (i > 0) {
					float strong = left * (0.7F + 0.3F * (float) Math.sin(along * 12 - time * 0.7F + strand));
					float thick = (0.42F - 0.24F * along) * s;
					int color = fade(mix(AMBER, GOLD, along), 0.5F * strong);
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, thick, thick, color, color);
					color = fade(0xFFFFF0C4, 0.85F * strong);
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, thick * 0.28F, thick * 0.28F, color, color);
				}
				oldX = nowX;
				oldY = nowY;
				oldZ = nowZ;
			}
			mesh.dot(EffectMesh.SPARKLE, oldX, oldY, oldZ, 0.7F * s * pulse, time * 0.05F + strand, fade(0xFFFFE9A8, left));
		}
		// Small lights between the leaves.
		int lights = this.few ? 10 : 22;
		for (int i = 0; i < lights; i++) {
			float up = 1 - 2 * (i + 0.5F) / lights;
			float flat = (float) Math.sqrt(1 - up * up) * 2.4F * s + this.room * 0.5F;
			float angle = this.turned - i * GOLDEN - time * 0.03F;
			float blink = full * (0.5F + 0.5F * (float) Math.sin(time * 0.6F + i * 2.4F));
			mesh.dot(i % 3 == 0 ? EffectMesh.SPARKLE : EffectMesh.DOT, x + (float) Math.cos(angle) * flat, crownY + Math.max(-0.5F, up) * 1.5F * s, z + (float) Math.sin(angle) * flat, (i % 3 == 0 ? 0.75F : 0.4F) * s, time * 0.04F, fade(0xFFFFE27A, blink));
		}
	}

	/** They come out of the crown, wander about and blink. */
	private void fireflies(EffectMesh mesh, float x, float y, float z, float time) {
		float there = smooth(BLOW, BLOW + 5, time) * (1 - smooth(74, 80, time));
		if (there <= 0) {
			return;
		}
		float s = this.size;
		int count = this.few ? 18 : 40;
		float spread = out(phase(time, BLOW, BLOW + 16));
		for (int i = 0; i < count; i++) {
			float blink = there * (0.55F + 0.45F * (float) Math.sin(time * (0.35F + 0.2F * this.fixed(i + 600)) + i * 3));
			float oldX = 0;
			float oldY = 0;
			float oldZ = 0;
			for (int step = 0; step < 2; step++) {
				float then = time - step * 2.2F;
				float angle = this.turned + i * GOLDEN + then * (i % 2 == 0 ? 0.05F : -0.04F);
				float wide = this.width + this.room + (0.5F + spread * 2.5F * this.fixed(i + 620) + 0.2F * (float) Math.sin(then * 0.21F + i)) * s;
				float nowX = x + (float) Math.cos(angle) * wide;
				float nowY = y + this.crown() + ((0.25F + this.fixed(i + 660)) * -2.6F * spread + 0.8F * this.fixed(i + 690) + 0.22F * (float) Math.sin(then * 0.27F + i * 2)) * s;
				float nowZ = z + (float) Math.sin(angle) * wide;
				if (step == 0) {
					mesh.dot(EffectMesh.DOT, nowX, nowY, nowZ, 0.5F * s, 0, fade(i % 3 == 0 ? 0xFFD8FF6A : GOLD, 0.65F * blink));
					mesh.dot(EffectMesh.DOT, nowX, nowY, nowZ, 0.17F * s, 0, fade(0xFFFFFBE0, blink));
				} else {
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.1F * s, 0.01F, fade(0xFFFFE27A, 0.55F * blink), 0xFFE27A);
				}
				oldX = nowX;
				oldY = nowY;
				oldZ = nowZ;
			}
		}
	}
}

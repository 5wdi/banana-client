package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/** A big banana spins up into the air and bursts into many small ones that bounce around. */
/** A giant banana slams down, jumps up, peels itself open and becomes a fountain of bananas, and they end as a golden crown. */
final class EffectBananas extends EffectShow {
	private static final int SLAM = 7;
	private static final int BURST = 21;
	private static final int CROWN = 38;
	private static final int POP = 59;
	private static final int GOLD = 0xFFFFC21F;
	private static final int LEMON = 0xFFFFEE7A;
	private static final int AMBER = 0xFFFF8A1C;
	/** How wide a flap of the peel is on its way to the tip. */
	private static final float[] FLAP = {0.3F, 0.4F, 0.42F, 0.36F, 0.25F, 0.12F};
	private static final ParticleOptions[] CRUMBS = {new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GOLD_NUGGET)), new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GLOWSTONE_DUST))};
	private static final ParticleOptions YELLOW = new DustParticleOptions(0xFFD92E, 1.3F);

	@Override
	int length() {
		return 79;
	}

	/** The middle of the peeling banana, above the feet. */
	private float top() {
		return this.height + 1.25F * this.size + (this.inside ? 0.9F : 0);
	}

	private float crown() {
		return this.height + 1.7F * this.size + (this.inside ? 0.6F : 0);
	}

	@Override
	void tick(int age) {
		if (age == 0) {
			this.sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.3F, 0.7F);
		}
		if (age == SLAM) {
			this.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.4F, 0.7F);
			this.dust(ParticleTypes.POOF, 24, this.width + 0.5, 0.3, 0.03);
			this.dust(CRUMBS[0], 26, this.width + 0.4, 0.26, 0.28);
			int count = this.few ? 5 : 10;
			for (int i = 0; i < count; i++) {
				this.toss(i, 0.3, this.range(0.16F, 0.3F), this.range(0.25F, 0.42F), this.range(0.3F, 0.45F), 26);
			}
		}
		if (age == BURST) {
			this.sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.4F, 0.9F);
			this.sound(SoundEvents.CHICKEN_EGG, 0.5F, 1.2F);
			this.ball(CRUMBS[1], 40, this.top(), 0.3, 0.32);
			this.ball(ParticleTypes.FIREWORK, 24, this.top(), 0.3, 0.26);
		}
		if (age >= BURST && age < BURST + 15 && (!this.few || age % 2 == 0)) {
			for (int i = 0; i < (age < BURST + 2 ? 9 : 4); i++) {
				this.toss(age * 9 + i, this.top() + 0.2, this.range(0.1F, 0.36F), this.range(0.26F, 0.56F), this.range(0.35F, 0.85F), 30 + this.random.nextInt(12));
			}
			this.add(CRUMBS[age % 2], 0, this.top(), 0, this.range(-0.2F, 0.2F), 0.4, this.range(-0.2F, 0.2F));
		}
		if (age > CROWN && age < POP) {
			double angle = this.turned + age * 0.75;
			double wide = 1.8 * this.size;
			this.add(YELLOW, Math.cos(angle) * wide, this.crown() - 0.3, Math.sin(angle) * wide, 0, 0, 0);
			this.add(YELLOW, -Math.cos(angle) * wide, this.crown() - 0.3, -Math.sin(angle) * wide, 0, 0, 0);
		}
		if (age == POP) {
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.3F);
			this.sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.3F, 1.3F);
			this.ball(CRUMBS[0], 50, this.crown(), 1.2 * this.size, 0.24);
			this.ball(ParticleTypes.FIREWORK, 34, this.crown(), 0.9 * this.size, 0.2);
		}
	}

	/** Throws one banana, or now and then an empty peel. */
	private void toss(int number, double high, double fast, double up, float big, int life) {
		double angle = this.turned + number * GOLDEN;
		double much = Math.sqrt(this.size);
		boolean peel = number % 6 == 5;
		double from = 0.25 + this.room * 0.7;
		Piece banana = this.piece(peel ? EffectShape.PEEL : EffectShape.SMALL_BANANA, this.x + Math.cos(angle) * from, this.y + high, this.z + Math.sin(angle) * from, Math.cos(angle) * fast * much, up * much, Math.sin(angle) * fast * much, big * this.size, life);
		if (banana != null) {
			banana.rests = true;
			banana.turn(this.range(0, TURN));
			banana.bounce = peel ? 0 : 0.55F;
			banana.trail = number % 5 == 0 ? AMBER : GOLD;
			// Peels land on their flaps, bananas on their side.
			banana.start.rotationY(this.range(0, TURN));
			if (!peel) {
				banana.start.rotateX(TURN / 4);
			}
		}
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		breakUp(this, mesh, x, ground, z, time, 2, 30, GOLD, LEMON, AMBER, 0xFFFFFFFF);
		float glow = smooth(0, 6, time) * (1 - smooth(66, 78, time));
		floorLight(mesh, x, ground, z, 8.5F * s, 0.42F * glow, mix(GOLD, AMBER, 0.5F + 0.5F * (float) Math.sin(time * 0.17F)));
		this.gather(mesh, x, y + this.height * 0.5F, z, time);
		// The slam.
		float hit = time - SLAM;
		wave(this, mesh, x, ground, z, 4.2F * s, hit, 15, GOLD);
		wave(this, mesh, x, ground + 0.03F, z, 2.6F * s, hit - 3, 15, AMBER);
		flash(this, mesh, x, ground + 0.5F * s, z, 4.5F * s, hit, 6, LEMON);
		float left = 1 - phase(hit, 0, 11);
		if (hit > 0 && left > 0) {
			mesh.wall(x, ground, z, this.width + this.room + 2.9F * s * out(phase(hit, 0, 12)), 1.5F * s * left, 36, fade(GOLD, 0.75F * left));
			this.rays(mesh, x, ground + 0.1F, z, 14, 3.6F * s * out(phase(hit, 0, 8)), left, true);
		}
		float top = y + this.top();
		if (time < BURST) {
			this.giant(mesh, x, y, z, ground, top, time);
		}
		if (time > BURST - 7 && time < CROWN + 7) {
			this.flower(mesh, x, top, z, time);
		}
		// The burst.
		float after = time - BURST;
		flash(this, mesh, x, top, z, 6.5F * s, after, 7, LEMON);
		wave(this, mesh, x, ground, z, 3.6F * s, after - 1, 16, LEMON);
		left = 1 - phase(after, 0, 13);
		if (after > 0 && left > 0) {
			float far = 3.3F * s * out(phase(after, 0, 13));
			mesh.ring(x, top, z, EAST, SOUTH, far, 0.6F * s * left, 0.12F * s, 40, fade(GOLD, left));
			mesh.ring(x, top + 0.5F * s, z, EAST, SOUTH, far * 0.6F, 0.4F * s * left, 0.08F * s, 32, fade(LEMON, left));
			this.rays(mesh, x, top, z, 18, far * 1.1F, left, false);
		}
		this.crown(mesh, x, y + this.crown(), z, ground, time);
	}

	/** Light that is sucked in on spirals before it starts. */
	private void gather(EffectMesh mesh, float x, float y, float z, float time) {
		int count = this.few ? 10 : 22;
		for (int i = 0; i < count; i++) {
			float own = phase(time, this.fixed(i) * 3, 5 + this.fixed(i) * 3);
			if (own <= 0 || own >= 1) {
				continue;
			}
			float high = 2 * this.fixed(i + 30) - 0.9F;
			int color = i % 3 == 0 ? LEMON : i % 3 == 1 ? GOLD : AMBER;
			float oldX = 0;
			float oldY = 0;
			float oldZ = 0;
			for (int step = 0; step < 4; step++) {
				float at = Math.max(0, own - step * 0.09F);
				float far = (0.2F + 3.1F * (1 - at * at)) * this.size + this.room;
				float angle = this.turned + i * GOLDEN + at * 2.6F;
				float atX = x + (float) Math.cos(angle) * far;
				float atY = y + high * 1.8F * this.size * (1 - at * at);
				float atZ = z + (float) Math.sin(angle) * far;
				if (step > 0) {
					mesh.line(oldX, oldY, oldZ, atX, atY, atZ, 0.16F * this.size * (1.2F - step * 0.3F), 0.16F * this.size * (0.9F - step * 0.3F), fade(color, 1.2F - step * 0.35F), fade(color, 0.85F - step * 0.35F));
				} else {
					mesh.dot(EffectMesh.SPARKLE, atX, atY, atZ, 0.6F * this.size, time * 0.3F, color);
				}
				oldX = atX;
				oldY = atY;
				oldZ = atZ;
			}
		}
	}

	/** Falls from the sky, is squashed, jumps up and turns. */
	private void giant(EffectMesh mesh, float x, float y, float z, float ground, float top, float time) {
		float s = this.size * (this.inside ? 0.55F : 1);
		float low = this.inside ? top : ground + 0.75F * s;
		float fall = phase(time, 1.5F, SLAM);
		float jump = phase(time, SLAM + 1.5F, BURST - 5);
		float high = fall < 1 ? low + 6 * s * (1 - fall * fall) : low + (top - low) * back(jump);
		float squash = fall < 1 ? -0.12F * fall : 0.45F * (float) Math.exp(-(time - SLAM) * 0.4F) * (float) Math.cos((time - SLAM) * 1.1F);
		float big = 3.3F * s * smooth(0.5F, 4, time) * (1 - 0.25F * jump);
		float open = smooth(BURST - 6, BURST - 3, time);
		bloom(this, mesh, x, high, z, 2.1F * s, 0.5F + 0.5F * jump, GOLD);
		if (fall < 1) {
			mesh.line(x, high, z, x, high + 4.5F * s * fall, z, 1.9F * s, 0.3F, fade(GOLD, 0.8F), GOLD & 0xFFFFFF);
			mesh.line(x, high, z, x, high + 3 * s * fall, z, 0.7F * s, 0.1F, 0xFFFFFFFF, LEMON & 0xFFFFFF);
		} else if (jump > 0 && jump < 1) {
			mesh.line(x, high, z, x, ground, z, 1.3F * s, 0.4F, fade(GOLD, 0.7F * (1 - jump)), GOLD & 0xFFFFFF);
		}
		if (open < 1) {
			// Stands up while it jumps, so the peel can take over.
			this.rotation.rotationY(this.turned + time * 0.12F + 9 * out(jump)).rotateZ(TURN / 4 * smooth(0.2F, 1, jump));
			mesh.shape(EffectShape.BANANA, x, high, z, this.rotation, big * (1 + squash * 0.5F) * (1 - open), big * (1 - squash) * (1 - open), big * (1 + squash * 0.5F) * (1 - open), WHITE, Math.max(this.light, 0xE0));
		}
	}

	/** The peel that opens like a flower, with the fruit and a fountain of light inside. */
	private void flower(EffectMesh mesh, float x, float y, float z, float time) {
		float left = 1 - smooth(CROWN - 3, CROWN + 6, time);
		float s = this.size * (this.inside ? 0.55F : 1) * back(phase(time, BURST - 7, BURST - 3)) * left;
		if (s <= 0.02F) {
			return;
		}
		float pulse = 0.85F + 0.15F * (float) Math.sin(time * 0.9F);
		float bottom = y - 1.05F * s;
		bloom(this, mesh, x, y, z, 2.6F * s * pulse, smooth(BURST - 5, BURST, time), mix(LEMON, AMBER, phase(time, BURST, CROWN) * 0.6F));
		float spin = this.turned + time * 0.09F + 2.5F * out(phase(time, BURST - 6, BURST + 5));
		for (int i = 0; i < 6; i++) {
			// One after the other.
			float open = back(phase(time, BURST - 5 + i * 0.6F, BURST + 2 + i * 0.6F));
			float angle = spin + i * TURN / 6;
			float cos = (float) Math.cos(angle);
			float sin = (float) Math.sin(angle);
			float far = 0.12F * s;
			float high = bottom;
			float flutter = 0.07F * (float) Math.sin(time * 0.5F + i * 2) * open;
			for (int k = 0; k < FLAP.length; k++) {
				float lean = 0.62F - 0.26F * k + open * (0.25F + 0.55F * k) + flutter * k;
				float leanSin = (float) Math.sin(lean);
				float leanCos = (float) Math.cos(lean);
				float half = 0.25F * s;
				far += leanSin * half;
				high += leanCos * half;
				this.rotation.rotationY(-angle).rotateZ(-lean);
				mesh.shape(EffectShape.CUBE, x + cos * far, high, z + sin * far, this.rotation, 0.07F * s, half * 2.15F, FLAP[k] * 1.5F * s, k == FLAP.length - 1 ? 0xFF9A7420 : k % 2 == 0 ? 0xFFFFD42E : 0xFFFFC91F, Math.max(this.light, 0xE0));
				float in = far - leanCos * 0.05F * s;
				mesh.shape(EffectShape.CUBE, x + cos * in, high + leanSin * 0.05F * s, z + sin * in, this.rotation, 0.05F * s, half * 2.05F, FLAP[k] * 1.25F * s, 0xFFFFF6CC, EffectMesh.FULL_BRIGHT);
				far += leanSin * half;
				high += leanCos * half;
			}
			mesh.dot(EffectMesh.SPARKLE, x + cos * far, high, z + sin * far, 0.7F * s * pulse, time * 0.1F + i, fade(LEMON, open));
		}
		// The fruit melts into light when it bursts.
		float fruit = 1 - phase(time, BURST, BURST + 5);
		if (fruit > 0) {
			this.rotation.rotationY(spin);
			mesh.shape(EffectShape.BALL, x, y, z, this.rotation, 0.62F * s, 2.1F * s * fruit, 0.62F * s, 0xFFFFF4C0, EffectMesh.FULL_BRIGHT);
		}
		float flow = smooth(BURST, BURST + 3, time);
		if (flow > 0) {
			float up = 3.1F * s * flow * pulse;
			mesh.line(x, bottom, z, x, y + up, z, 1.3F * s, 0.2F * s, fade(GOLD, 0.75F), GOLD & 0xFFFFFF);
			mesh.line(x, bottom, z, x, y + up * 0.7F, z, 0.45F * s, 0.1F * s, 0xFFFFFFFF, LEMON & 0xFFFFFF);
			// Streams of light that go up and fall over the edge.
			int count = this.few ? 7 : 14;
			for (int i = 0; i < count; i++) {
				float angle = spin * 0.6F + i * TURN / count;
				float cos = (float) Math.cos(angle);
				float sin = (float) Math.sin(angle);
				float wide = (2.3F + 0.8F * (i % 2)) * s * flow;
				float tall = (2 + 0.6F * (i % 3)) * s;
				float move = time * 0.13F + this.fixed(i + 60);
				move -= (int) move;
				for (int k = 0; k < 5; k++) {
					float a = Math.max(0, move * 1.3F - k * 0.07F);
					float b = Math.max(0, a - 0.07F);
					if (a > 1.15F) {
						continue;
					}
					mesh.line(x + cos * wide * a, y + tall * 4 * a * (0.85F - a) , z + sin * wide * a, x + cos * wide * b, y + tall * 4 * b * (0.85F - b), z + sin * wide * b, 0.27F * s * (1 - k * 0.19F), 0.27F * s * (0.8F - k * 0.19F), fade(k == 0 ? WHITE : GOLD, 1 - k * 0.2F), fade(k < 2 ? GOLD : AMBER, 0.8F - k * 0.2F));
				}
			}
		}
	}

	/** Bananas fly in, stand in a ring as a crown and turn faster and faster until it pops. */
	private void crown(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		float pop = time - POP;
		int count = 12;
		if (time > CROWN - 4 && pop < 0) {
			float tight = smooth(POP - 5, POP, time);
			float radius = (2.1F - 0.75F * tight) * s + this.room * 0.4F;
			float spin = this.turned + 0.05F * (time - CROWN) + 0.009F * (time - CROWN) * (time - CROWN);
			float there = smooth(CROWN + 4, CROWN + 11, time);
			float bob = 0.1F * s * (float) Math.sin(time * 0.35F);
			for (int i = 0; i < count; i++) {
				float in = phase(time, CROWN - 4 + i * 0.6F, CROWN + 5 + i * 0.6F);
				if (in <= 0) {
					continue;
				}
				float angle = spin + i * TURN / count - (1 - out(in)) * 2.4F;
				float far = radius + 2.2F * s * (1 - out(in));
				float high = y + bob + (ground - y) * (1 - back(in)) * 0.8F + (i % 2) * 0.22F * s;
				float atX = x + (float) Math.cos(angle) * far;
				float atZ = z + (float) Math.sin(angle) * far;
				this.rotation.rotationY(-angle).rotateZ(TURN / 4 - 0.25F + (1 - in) * 7);
				mesh.shape(EffectShape.BANANA, atX, high, atZ, this.rotation, (i % 2 == 0 ? 1.35F : 1.8F) * s * back(in), WHITE, 0xF000E0);
				mesh.dot(EffectMesh.DOT, atX, high, atZ, 1.7F * s, 0, fade(GOLD, 0.4F * in + 0.3F * tight));
				mesh.dot(EffectMesh.SPARKLE, atX, high + 0.75F * s, atZ, (0.55F + 0.3F * (float) Math.sin(time * 0.7F + i * 2.1F)) * s, time * 0.1F, fade(i % 2 == 0 ? WHITE : LEMON, there));
				// Its light trails behind it on the ring.
				float before = angle - 0.42F;
				mesh.line(atX, high, atZ, x + (float) Math.cos(before) * far, high - 0.12F * s * (1 - in), z + (float) Math.sin(before) * far, 0.4F * s, 0.05F, fade(GOLD, 0.7F * in), AMBER & 0xFFFFFF);
			}
			for (int i = 0; i < 2; i++) {
				mesh.ring(x, y + bob - (0.62F - 0.16F * i) * s, z, EAST, SOUTH, radius * 0.98F, 0.22F * s, 0.1F * s, 36, fade(i == 0 ? AMBER : LEMON, there * 0.9F));
			}
			bloom(this, mesh, x, y + bob, z, (1.4F + 1.2F * tight) * s, there * (0.45F + 0.55F * tight), GOLD);
			mesh.line(x, y, z, x, ground, z, 1.8F * s, 3 * s, fade(GOLD, 0.22F * there), GOLD & 0xFFFFFF);
		}
		flash(this, mesh, x, y, z, 6.5F * s, pop, 7, LEMON);
		wave(this, mesh, x, ground, z, 4 * s, pop, 15, GOLD);
		if (pop <= 0) {
			return;
		}
		float left = 1 - phase(pop, 0, 14);
		if (left > 0) {
			float far = 3.6F * s * out(phase(pop, 0, 14));
			mesh.ring(x, y, z, EAST, SOUTH, far, 0.7F * s * left, 0.12F * s, 40, fade(GOLD, left));
			this.rays(mesh, x, y, z, 20, far, left, false);
		}
		// Gold glitter that hangs in the air, twinkles and sinks.
		int stars = this.few ? 35 : 80;
		for (int i = 0; i < stars; i++) {
			float own = phase(pop, 0, 15 + 4.8F * this.fixed(i + 200));
			if (own >= 1) {
				continue;
			}
			float up = 1 - (i + 0.5F) * 2 / stars;
			float flat = (float) Math.sqrt(1 - up * up);
			float far = (1.7F + 2.1F * this.fixed(i + 300)) * s * out(own) + this.room * 0.4F;
			float angle = this.turned + i * GOLDEN + own * 0.5F;
			float atX = x + (float) Math.cos(angle) * flat * far;
			float atY = y + up * far * 0.8F - 1.5F * s * own * own;
			float atZ = z + (float) Math.sin(angle) * flat * far;
			float shine = 0.6F + 0.4F * (float) Math.sin(time * 1.1F + i * 1.7F);
			int color = i % 4 == 0 ? WHITE : i % 4 == 1 ? AMBER : i % 4 == 2 ? GOLD : LEMON;
			mesh.dot(EffectMesh.SPARKLE, atX, atY, atZ, (0.55F + 0.75F * this.fixed(i + 400)) * s * shine * (1 - own * own * 0.6F), i, fade(color, 2.2F * (1 - own)));
			if (own < 0.5F) {
				float back = 0.75F;
				mesh.line(atX, atY, atZ, x + (atX - x) * back, y + (atY - y) * back, z + (atZ - z) * back, 0.2F * s, 0.02F, fade(color, 1 - own * 2), color & 0xFFFFFF);
			}
		}
	}

	/** Pointed light to all sides, or only over the floor. */
	private void rays(EffectMesh mesh, float x, float y, float z, int count, float far, float strong, boolean low) {
		for (int i = 0; i < count; i++) {
			double angle = this.turned + i * GOLDEN;
			float up = low ? 0.12F + 0.35F * this.fixed(i + 90) : 1 - 2 * (i + 0.5F) / count;
			float flat = (float) Math.sqrt(1 - up * up);
			float own = far * (0.8F + 0.5F * this.fixed(i + 110));
			float outX = (float) Math.cos(angle) * flat;
			float outZ = (float) Math.sin(angle) * flat;
			mesh.line(x + outX * own, y + up * own, z + outZ * own, x + outX * own * 0.45F, y + up * own * 0.45F, z + outZ * own * 0.45F, 0.24F * this.size * strong, 0.03F, fade(i % 3 == 0 ? WHITE : LEMON, strong), GOLD & 0xFFFFFF);
		}
	}
}

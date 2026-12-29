package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/** A big banana spins up into the air and bursts into many small ones that bounce around. */
/** Everything is sucked into a white point, then a ball of fire that rises as a mushroom cloud while embers rain down. */
final class EffectExplosion extends EffectShow {
	private static final int BLAST = 6;
	private static final int SECOND = 13;
	private static final int LAST = 55;
	private static final int[] HEAT = {0xFFFFFFF0, 0xFFFFEE8A, 0xFFFFC02E, 0xFFFF8418, 0xFFE8480F, 0xFF9A2E16, 0xFF6A4438, 0xFF6B6260};
	private static final int FIRE = 0xFFFF7A18;
	private static final int BRIGHT = 0xFFFFD060;

	@Override
	int length() {
		return 78;
	}

	private static int heat(float part) {
		float at = Math.max(0, Math.min(HEAT.length - 1.001F, part * (HEAT.length - 1)));
		return mix(HEAT[(int) at], HEAT[(int) at + 1], at - (int) at);
	}

	@Override
	void tick(int age) {
		double middle = this.height / 2;
		if (age == 0) {
			this.sound(SoundEvents.BLAZE_SHOOT, 0.14F, 0.5F);
		}
		if (age == BLAST) {
			this.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.5F, 0.5F);
			this.rubble(this.few ? 9 : 20, middle, 0.2F, 0.42F, 0.24F, 0.6F);
			this.ball(ParticleTypes.FLAME, 34, middle, 0.6 * this.size, 0.24);
			this.ball(ParticleTypes.FIREWORK, 26, middle, 0.4 * this.size, 0.38);
			this.dust(ParticleTypes.POOF, 30, this.width + 0.5, 0.36, 0.03);
		}
		if (age == SECOND) {
			this.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.35F, 0.75F);
			this.rubble(this.few ? 6 : 14, middle + 1.2 * this.size, 0.1F, 0.3F, 0.4F, 0.72F);
			this.dust(ParticleTypes.LARGE_SMOKE, 20, this.width + 1.1, 0.2, 0.02);
		}
		if (age > BLAST && age < BLAST + 6) {
			this.add(ParticleTypes.LAVA, this.range(-0.6F, 0.6F), middle, this.range(-0.6F, 0.6F), 0, 0, 0);
		}
		if (age > BLAST + 1 && age < 34) {
			for (int i = age % 5; i < this.pieces.size(); i += 5) {
				Piece rubble = this.pieces.get(i);
				this.add(i % 2 == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, rubble.x - this.x, rubble.y - this.y, rubble.z - this.z, 0, 0.015, 0);
			}
		}
		if (age > 24 && age < 62) {
			// Glowing bits that rain out of the cloud.
			for (int i = 0; i < (this.few ? 1 : 2); i++) {
				double angle = this.range(0, TURN);
				double wide = this.range(0.5F, 2.7F) * this.size + this.room * 0.5;
				Piece ember = this.piece(EffectShape.CUBE, this.x + Math.cos(angle) * wide, this.y + this.cloud(age) + this.range(-0.6F, 0.2F) * this.size, this.z + Math.sin(angle) * wide, Math.cos(angle) * 0.05, this.range(-0.02F, 0.12F), Math.sin(angle) * 0.05, this.range(0.06F, 0.14F) * this.size, 26 + this.random.nextInt(10));
				if (ember != null) {
					ember.color = 0xFFFFD45A;
					ember.cold = 0xFFB03A14;
					ember.gravity = 0.016F;
					ember.sway = 0.03F;
					ember.trail = FIRE;
				}
			}
			if (age % 2 == 0) {
				double angle = this.range(0, TURN);
				this.add(ParticleTypes.LARGE_SMOKE, Math.cos(angle) * 1.8 * this.size, this.cloud(age), Math.sin(angle) * 1.8 * this.size, 0, 0.04, 0);
			}
		}
		if (age == LAST) {
			this.sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.25F, 0.6F);
			this.ball(ParticleTypes.FLAME, 30, this.cloud(age), 1.2 * this.size, 0.12);
		}
		if (age == 40) {
			this.sound(SoundEvents.FIRE_EXTINGUISH, 0.06F, 0.6F);
		}
	}

	private void rubble(int count, double high, float slow, float fast, float low, float up) {
		for (int i = 0; i < count; i++) {
			double angle = this.turned + i * GOLDEN;
			double speed = this.range(slow, fast) * Math.sqrt(this.size);
			double from = this.width + this.room * 0.8;
			Piece rubble = this.piece(EffectShape.CUBE, this.x + Math.cos(angle) * from, this.y + high + this.range(-0.2F, 0.3F), this.z + Math.sin(angle) * from, Math.cos(angle) * speed, this.range(low, up) * Math.sqrt(this.size), Math.sin(angle) * speed, this.range(0.12F, 0.34F) * this.size, 40 + this.random.nextInt(16));
			if (rubble != null) {
				rubble.color = 0xFFFFE27A;
				rubble.cold = i % 3 == 0 ? 0xFF6E6660 : 0xFF4A3B36;
				rubble.gravity = 0.05F;
				rubble.trail = i % 2 == 0 ? FIRE : BRIGHT;
			}
		}
	}

	/** How high the middle of the cloud is above the feet. */
	private float cloud(float time) {
		return this.height / 2 + (3.3F * out(phase(time, BLAST + 3, 42)) + 0.012F * Math.max(0, time - 30)) * this.size + (this.inside ? 0.6F : 0);
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		float middle = y + this.height / 2;
		breakUp(this, mesh, x, ground, z, time, 3, 30, BRIGHT, FIRE, 0xFFE8480F, 0xFFFFFFFF);
		float after = time - BLAST;
		float cool = phase(after, 4, 55);
		int fire = mix(BRIGHT, 0xFFE8400C, cool);
		floorLight(mesh, x, ground, z, 9 * s, after < 0 ? 0.3F * time / BLAST : 0.75F * (1 - cool) * (0.9F + 0.1F * (float) Math.sin(time * 1.3F)), fire);
		if (after < 1) {
			this.implode(mesh, x, middle, z, time);
		}
		if (after <= 0) {
			return;
		}
		flash(this, mesh, x, middle, z, 8 * s, after, 7, 0xFFFFE9A8);
		flash(this, mesh, x, middle + 1.4F * s, z, 5.5F * s, time - SECOND, 6, BRIGHT);
		wave(this, mesh, x, ground, z, 5 * s, after, 13, BRIGHT);
		wave(this, mesh, x, ground + 0.03F, z, 3.8F * s, time - SECOND, 18, FIRE);
		this.dome(mesh, x, ground, z, after);
		this.arcs(mesh, x, middle, z, ground, after);
		float cloud = y + this.cloud(time);
		float strong = 1 - phase(after, 10, 52);
		bloom(this, mesh, x, cloud, z, (this.inside ? 1.5F : 3.2F) * s * back(phase(after, 0, 6)), strong, fire);
		this.stem(mesh, x, z, ground, cloud, time, fire);
		this.cap(mesh, x, z, cloud, after);
		this.sparks(mesh, x, cloud, z, ground, time - LAST);
	}

	/** Streaks of light that rush into the middle, and a point there that gets brighter. */
	private void implode(EffectMesh mesh, float x, float y, float z, float time) {
		float s = this.size;
		int count = this.few ? 14 : 34;
		for (int i = 0; i < count; i++) {
			float own = phase(time, this.fixed(i) * 2.5F, BLAST - 1 + this.fixed(i));
			if (own <= 0 || own >= 1) {
				continue;
			}
			float up = 1 - (i + 0.5F) * 2 / count;
			float flat = (float) Math.sqrt(1 - up * up);
			float far = 3.6F * s * (1 - own * own) + this.room;
			float tail = far + (0.4F + 1.4F * own) * s;
			float angle = this.turned + i * GOLDEN + own * 1.1F;
			float cos = (float) Math.cos(angle) * flat;
			float sin = (float) Math.sin(angle) * flat;
			float cosTail = (float) Math.cos(angle - 0.25F) * flat;
			float sinTail = (float) Math.sin(angle - 0.25F) * flat;
			int color = i % 3 == 0 ? WHITE : i % 3 == 1 ? BRIGHT : FIRE;
			mesh.line(x + cos * far, y + up * far, z + sin * far, x + cosTail * tail, y + up * tail, z + sinTail * tail, 0.17F * s, 0.02F, fade(color, 0.4F + own), color & 0xFFFFFF);
		}
		float grow = phase(time, 0, BLAST);
		bloom(this, mesh, x, y, z, (0.5F + 1.6F * grow * grow) * s, grow, BRIGHT);
		float ring = (2.6F * (1 - grow * grow) + 0.3F) * s + this.room;
		mesh.ring(x, y, z, EAST, SOUTH, ring, 0.1F * s, 0.35F * s, 32, fade(FIRE, grow));
	}

	/** A half ball of pressure made of rings, faster than the fire. */
	private void dome(EffectMesh mesh, float x, float ground, float z, float after) {
		float left = 1 - phase(after, 0, 11);
		if (left <= 0) {
			return;
		}
		float far = this.width + this.room + 4.4F * this.size * out(phase(after, 0, 11));
		for (int i = 0; i < 6; i++) {
			float lean = i * TURN / 26;
			mesh.ring(x, ground + (float) Math.sin(lean) * far, z, EAST, SOUTH, (float) Math.cos(lean) * far, 0.45F * this.size, 0.08F * this.size, 36, fade(i < 2 ? BRIGHT : FIRE, left * left * (0.75F - i * 0.09F)));
		}
		mesh.wall(x, ground, z, far, 1.3F * this.size * left, 36, fade(BRIGHT, 0.6F * left));
	}

	/** Burning bits on long arcs with ribbons of fire behind them. */
	private void arcs(EffectMesh mesh, float x, float y, float z, float ground, float after) {
		int count = this.few ? 7 : 14;
		float s = this.size;
		for (int i = 0; i < count; i++) {
			float left = 1 - phase(after, 16 + 8 * this.fixed(i + 500), 26 + 8 * this.fixed(i + 500));
			if (left <= 0) {
				continue;
			}
			float angle = this.turned + i * TURN / count + this.fixed(i + 510);
			float cos = (float) Math.cos(angle);
			float sin = (float) Math.sin(angle);
			float fast = (0.15F + 0.1F * this.fixed(i + 520)) * s;
			float rise = (0.3F + 0.24F * this.fixed(i + 530)) * s;
			float oldX = 0;
			float oldY = 0;
			float oldZ = 0;
			for (int step = 0; step < 8; step++) {
				float at = Math.max(0, after - step * 1.15F);
				float far = this.room + fast * at * (1 - 0.008F * at);
				float atX = x + cos * far;
				float atY = Math.max(ground + 0.1F, y + rise * at - 0.0145F * s * at * at);
				float atZ = z + sin * far;
				if (step == 0) {
					mesh.dot(EffectMesh.DOT, atX, atY, atZ, 0.75F * s * left, 0, fade(BRIGHT, left));
					mesh.dot(EffectMesh.DOT, atX, atY, atZ, 0.3F * s * left, 0, fade(WHITE, left));
				} else {
					float thin = 1 - step / 8F;
					mesh.line(oldX, oldY, oldZ, atX, atY, atZ, 0.38F * s * (thin + 0.125F), 0.38F * s * thin, fade(heat(0.08F * step), left * (thin + 0.125F)), fade(heat(0.08F * step + 0.08F), left * thin));
				}
				oldX = atX;
				oldY = atY;
				oldZ = atZ;
			}
		}
	}

	/** The glowing column below the cloud, and smoke that rolls away over the floor. */
	private void stem(EffectMesh mesh, float x, float z, float ground, float cloud, float time, int fire) {
		float s = this.size;
		float there = smooth(BLAST + 3, BLAST + 12, time);
		float left = 1 - smooth(48, 68, time);
		if (there <= 0 || left <= 0) {
			return;
		}
		if (!this.inside) {
			mesh.line(x, ground, z, x, cloud, z, 2.1F * s * there, 1.5F * s * there, fade(fire, 0.65F * left), fade(fire, 0.75F * left));
			mesh.line(x, ground, z, x, cloud, z, 0.7F * s * there, 0.5F * s * there, fade(BRIGHT, 0.8F * left), fade(BRIGHT, 0.6F * left));
		}
		int count = this.few ? 12 : 26;
		for (int i = 0; i < count; i++) {
			float move = this.fixed(i + 600) + time * 0.022F;
			move -= (int) move;
			float angle = this.turned + i * GOLDEN + time * 0.13F;
			float pinch = 1 - 2 * move;
			float far = (0.3F + 0.5F * pinch * pinch) * s + this.room * 1.2F;
			float big = (0.42F + 0.28F * this.fixed(i + 630)) * s * there * left * smooth(0, 0.12F, move) * smooth(1, 0.88F, move) * (this.inside ? 0.4F : 1);
			float hot = 0.3F + 0.5F * phase(time, BLAST, 56) + 0.22F * this.fixed(i + 660);
			this.puff(mesh, x + (float) Math.cos(angle) * far, ground + (cloud - ground) * move, z + (float) Math.sin(angle) * far, big, hot, i, time);
		}
		int low = this.few ? 9 : 18;
		for (int i = 0; i < low; i++) {
			float angle = this.turned + i * TURN / low + 0.25F * this.fixed(i + 700);
			float far = this.width + this.room + (0.5F + (2.1F + 0.6F * this.fixed(i + 710)) * out(phase(time, BLAST + 1, 40))) * s;
			float gone = smooth(28 + 14 * this.fixed(i + 720), 46 + 14 * this.fixed(i + 720), time);
			float big = (0.5F + 0.35F * this.fixed(i + 730)) * s * there * (1 - gone);
			this.puff(mesh, x + (float) Math.cos(angle) * far, ground + big * 0.4F, z + (float) Math.sin(angle) * far, big, 0.42F + 0.6F * phase(time, BLAST, 32), i + 40, time);
		}
	}

	/** First a ball of fire, then a cap that rolls from the inside out. */
	private void cap(EffectMesh mesh, float x, float z, float cloud, float after) {
		float s = this.size;
		int count = this.few ? 42 : 92;
		float turn = smooth(7, 24, after);
		float wide = (1.25F + 0.75F * out(phase(after, 8, 42))) * s;
		float roll = 0.62F * s * (1 + 0.25F * phase(after, 10, 50));
		for (int i = 0; i < count; i++) {
			float own = after - this.fixed(i) * 2;
			float gone = phase(after, 44 + 10 * this.fixed(i + 40), 56 + 13 * this.fixed(i + 40));
			if (own <= 0 || gone >= 1) {
				continue;
			}
			// Where it is in the ball.
			float up = 1 - (i + 0.5F) * 2 / count;
			float flat = (float) Math.sqrt(1 - up * up);
			float angle = this.turned + i * GOLDEN + after * 0.012F;
			float far = (0.75F + 1.15F * this.fixed(i + 80)) * s * back(phase(own, 0, 8)) * (0.8F + this.width * 0.6F);
			float side = flat * far;
			float high = up * far * 0.9F;
			float hot = own / (30 + 16 * this.fixed(i + 120));
			float mass = this.fixed(i + 160);
			float big = (0.34F + 0.56F * mass * mass) * s;
			// Where it is in the cap: every fourth is on top, the rest rolls in the ring.
			float capSide;
			float capHigh;
			if (i % 4 == 0) {
				float place = (float) Math.sqrt(this.fixed(i + 200));
				capSide = wide * place;
				capHigh = (1.05F - 0.6F * place * place) * s;
				big *= 1.25F;
			} else {
				float around = this.fixed(i + 240) * TURN - after * 0.17F;
				capSide = wide + (float) Math.cos(around) * roll;
				capHigh = (float) Math.sin(around) * roll * 0.85F;
				// Still hot below and inside.
				hot -= 0.16F * turn * (1 - (float) Math.sin(around + 0.6F));
			}
			side += (capSide - side) * turn + this.room;
			high += (capHigh - high) * turn;
			if (i % 6 == 1) {
				// Coals that keep glowing between the smoke, brighter and darker.
				hot = Math.min(hot, 0.5F + 0.09F * (float) Math.sin(after * 0.4F + i));
			}
			float puffed = big * back(phase(own, 0, 6)) * (1 - gone * gone) * (this.inside ? 0.45F : 1);
			if (this.inside) {
				// It burns above you, never in front of your eyes.
				puffed *= smooth(1.3F, 2.6F, cloud + high);
			}
			this.puff(mesh, x + (float) Math.cos(angle) * side, cloud + high + gone * 0.5F * s, z + (float) Math.sin(angle) * side, puffed, Math.max(hot, own * 0.006F), i, after);
		}
		// A bright skirt around the neck of the cloud.
		float ring = turn * (1 - phase(after, 34, 56));
		if (ring > 0) {
			mesh.ring(x, cloud - 0.75F * s, z, EAST, SOUTH, wide * 0.8F + this.room, 0.8F * s, 0.6F * s, 36, fade(FIRE, 0.6F * ring));
			mesh.ring(x, cloud - 1.5F * s, z, EAST, SOUTH, wide * (0.6F + 0.5F * phase(after, 14, 50)) + this.room, 0.2F * s, 0.3F * s, 36, fade(BRIGHT, 0.4F * ring));
		}
	}

	/** The cloud bursts one last time, into sparks that arc out and rain down. */
	private void sparks(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		if (time <= 0) {
			return;
		}
		float s = this.size;
		flash(this, mesh, x, y, z, 6.5F * s, time, 7, BRIGHT);
		wave(this, mesh, x, ground, z, 3.6F * s, time, 16, FIRE);
		float left = 1 - phase(time, 0, 12);
		if (left > 0) {
			mesh.ring(x, y, z, EAST, SOUTH, (1.4F + 2.6F * out(1 - left)) * s, 0.7F * s * left, 0.15F * s, 40, fade(BRIGHT, left));
		}
		int count = this.few ? 32 : 76;
		for (int i = 0; i < count; i++) {
			float own = phase(time, 0, 17 + 5.5F * this.fixed(i + 800));
			if (own >= 1) {
				continue;
			}
			float up = 1 - (i + 0.5F) * 2 / count;
			float flat = (float) Math.sqrt(1 - up * up);
			float angle = this.turned + i * GOLDEN;
			float cos = (float) Math.cos(angle) * flat;
			float sin = (float) Math.sin(angle) * flat;
			float most = (2 + 1.9F * this.fixed(i + 880)) * s;
			float before = Math.max(0, own - 0.1F);
			float far = 0.8F * s + most * out(own) + this.room * 0.4F;
			float farOld = 0.8F * s + most * out(before) + this.room * 0.4F;
			float high = Math.max(ground + 0.05F, y + up * far * 0.7F - 3.4F * s * own * own);
			float highOld = Math.max(ground + 0.05F, y + up * farOld * 0.7F - 3.4F * s * before * before);
			float bright = Math.min(1, 2.2F * (1 - own)) * (0.75F + 0.25F * (float) Math.sin(time * 1.2F + i * 1.9F));
			int color = heat(0.1F + 0.5F * own);
			mesh.line(x + cos * far, high, z + sin * far, x + cos * farOld, highOld, z + sin * farOld, 0.2F * s, 0.03F, fade(color, bright), FIRE & 0xFFFFFF);
			mesh.dot(EffectMesh.SPARKLE, x + cos * far, high, z + sin * far, (0.4F + 0.4F * this.fixed(i + 960)) * s * (1 - 0.5F * own), i, fade(color, bright));
		}
	}

	/** One rolling block of fire or smoke, with its light around it while it is hot. */
	private void puff(EffectMesh mesh, float x, float y, float z, float big, float hot, int number, float time) {
		if (big < 0.02F) {
			return;
		}
		this.rotation.rotationXYZ(number + time * 0.06F, number * 2 + time * 0.08F, number);
		mesh.shape(EffectShape.CUBE, x, y, z, this.rotation, big, heat(hot), hot < 0.8F ? EffectMesh.FULL_BRIGHT : this.light);
		if (hot < 0.75F) {
			mesh.dot(EffectMesh.DOT, x, y, z, big * 2.5F, 0, fade(heat(Math.min(0.6F, hot + 0.12F)), 0.34F * (1 - hot / 0.75F)));
		}
	}
}

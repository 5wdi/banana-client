package com.bananaos.client;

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

/** What each effect looks like. All of them start with a punch, have a middle and an ending, and last 1.5 to 3 seconds. */
final class EffectScenes {
	private static final int WHITE = 0xFFFFFFFF;

	private EffectScenes() {
	}

	/** The names are saved and sent to others, so they never change. */
	@Nullable
	static EffectShow of(String name) {
		return switch (name) {
			case "Leaves" -> new Leaves();
			case "Explosion" -> new Explosion();
			case "Bananas" -> new Bananas();
			case "Hearts" -> new Hearts();
			case "Fireworks" -> new Fireworks();
			case "Snow" -> new Snow();
			case "Lightning" -> new Lightning();
			case "Black Hole" -> new BlackHole();
			default -> null;
		};
	}

	/** A short flash. Smaller and softer for those who don't want any. */
	private static void flash(EffectShow show, EffectMesh mesh, float x, float y, float z, float size, float time, float length, int color) {
		if (time < 0 || time >= length) {
			return;
		}
		float left = 1 - time / length;
		float strong = show.calm ? 0.35F : 1;
		mesh.dot(EffectMesh.DOT, x, y, z, size * (0.7F + 0.5F * EffectShow.out(time / length)), 0, EffectShow.fade(color, left * strong));
		mesh.dot(EffectMesh.DOT, x, y, z, size * 0.5F, 0, EffectShow.fade(WHITE, left * strong));
		mesh.dot(EffectMesh.SPARKLE, x, y, z, size * 1.5F * (0.6F + 0.4F * left), show.turned + time * 0.05F, EffectShow.fade(color | 0x404040, left * strong));
	}

	/** A ring that runs outwards over the floor and gets thinner. */
	private static void wave(EffectShow show, EffectMesh mesh, float x, float ground, float z, float far, float time, float length, int color) {
		if (time < 0 || time >= length) {
			return;
		}
		float done = time / length;
		float radius = show.width * 0.6F + show.room + far * EffectShow.out(done);
		float left = 1 - done * done;
		mesh.ring(x, ground, z, EffectShow.EAST, EffectShow.SOUTH, radius, (0.75F - 0.5F * done) * show.size, 0.13F * show.size, 40, EffectShow.fade(color, left));
		mesh.ring(x, ground + 0.01F, z, EffectShow.EAST, EffectShow.SOUTH, radius, 0.07F * show.size, 0.05F * show.size, 40, EffectShow.fade(WHITE, left * 0.9F));
	}

	/** A whirlwind picks up big autumn leaves, bursts, and they sail back down. */
	private static final class Leaves extends EffectShow {
		private static final int BURST = 22;
		private static final int[] COLORS = {0xFFFFC02E, 0xFFF2762A, 0xFFD8432B, 0xFFFFDD55, 0xFFB5522A, 0xFF9DB63C};
		private static final ParticleOptions[] SMALL = {ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFF2C230), ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFE0762A), ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFC8452C)};
		private final float[] spot = new float[3];

		@Override
		int length() {
			return 60;
		}

		private int count() {
			return this.few ? 18 : 40;
		}

		/** Where a leaf is in the whirlwind. */
		private void whirl(int i, float time) {
			float share = (i + 0.5F) / this.count();
			float rise = share * 0.75F + 0.6F * smooth(2, BURST, time) * (0.6F + 0.4F * share);
			float y = 0.1F + rise * (this.height + 0.5F * this.size) * smooth(-1, 5, time);
			float wide = this.width + this.room + (0.32F + 0.75F * rise + 0.2F * this.fixed(i)) * this.size * (1 - 0.25F * smooth(BURST - 6, BURST, time));
			float angle = this.turned + i * GOLDEN + time * (0.3F + 0.012F * time) - rise * 1.2F;
			this.spot[0] = (float) Math.cos(angle) * wide;
			this.spot[1] = y;
			this.spot[2] = (float) Math.sin(angle) * wide;
		}

		private float big(int i) {
			return (0.34F + 0.2F * this.fixed(i + 100)) * this.size;
		}

		@Override
		void tick(int age) {
			if (age == 0) {
				this.sound(SoundEvents.AZALEA_LEAVES_BREAK, 0.6F, 0.8F);
				this.dust(ParticleTypes.POOF, 12, this.width + 0.3, 0.12, 0.02);
			}
			if (age == 4) {
				this.sound(SoundEvents.ENDER_DRAGON_FLAP, 0.18F, 1.5F);
			}
			if (age < BURST && age % 2 == 0) {
				double angle = this.turned + age * 0.6;
				double wide = this.width + this.room + 0.8 * this.size;
				this.add(SMALL[age / 2 % SMALL.length], Math.cos(angle) * wide, this.height * 0.4 + age * 0.05, Math.sin(angle) * wide, 0, 0, 0);
			}
			if (age == BURST) {
				this.sound(SoundEvents.AZALEA_LEAVES_BREAK, 0.7F, 1.2F);
				for (int i = 0; i < this.count(); i++) {
					this.whirl(i, BURST);
					float wide = (float) Math.sqrt(this.spot[0] * this.spot[0] + this.spot[2] * this.spot[2]);
					float outX = this.spot[0] / wide;
					float outZ = this.spot[2] / wide;
					float fast = this.range(0.16F, 0.34F) * this.size;
					Piece leaf = this.piece(EffectShape.LEAVES[i % 3], this.x + this.spot[0], this.y + this.spot[1], this.z + this.spot[2], outX * fast - outZ * 0.12, this.range(0.08F, 0.24F), outZ * fast + outX * 0.12, this.big(i), 38);
					if (leaf != null) {
						leaf.color = COLORS[i % COLORS.length];
						leaf.start.rotationYXZ(this.range(0, TURN), this.range(-0.12F, 0.12F), 0);
						leaf.rests = true;
						leaf.turn(this.range(0, TURN));
						leaf.gravity = 0.016F;
						leaf.drag = 0.9F;
						leaf.sway = 0.035F;
						leaf.spin = this.range(0.16F, 0.32F);
						leaf.bounce = 0;
					}
				}
				for (int i = 0; i < 18; i++) {
					double angle = i * GOLDEN;
					double wide = this.range(0.5F, 1.6F) * this.size + this.room;
					this.add(SMALL[i % SMALL.length], Math.cos(angle) * wide, this.height + this.range(0, 0.9F), Math.sin(angle) * wide, 0, 0, 0);
				}
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			wave(this, mesh, x, ground, z, 1.9F * this.size, time, 11, 0xE0FFB43C);
			wave(this, mesh, x, y + this.height * 0.75F, z, 2.6F * this.size, time - BURST, 10, 0xC0FFD98A);
			flash(this, mesh, x, y + this.height * 0.5F, z, 1.7F * this.size, time, 4, 0xC0FFD27A);
			// Three gusts of wind you can see.
			float windy = smooth(1, 6, time) * (1 - smooth(BURST - 1, BURST + 5, time));
			if (windy > 0) {
				for (int arm = 0; arm < 3; arm++) {
					float oldX = 0;
					float oldY = 0;
					float oldZ = 0;
					for (int i = 0; i <= 16; i++) {
						float along = i / 16F;
						float angle = this.turned + arm * TURN / 3 + time * 0.55F - along * 3.4F;
						float wide = this.width + this.room + (0.5F + 0.75F * along) * this.size + 0.9F * smooth(BURST - 1, BURST + 5, time);
						float nowX = x + (float) Math.cos(angle) * wide;
						float nowY = ground + 0.1F + along * (this.height + 0.7F * this.size);
						float nowZ = z + (float) Math.sin(angle) * wide;
						if (i > 0) {
							int color = fade(0xFFFFF2D0, 0.5F * windy * (float) Math.sin(along * Math.PI));
							mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.16F * this.size, 0.16F * this.size, color, color);
						}
						oldX = nowX;
						oldY = nowY;
						oldZ = nowZ;
					}
				}
			}
			// At the end of that tick they fly on by themselves.
			if (time < BURST + 1) {
				for (int i = 0; i < this.count(); i++) {
					this.whirl(i, Math.min(BURST, time));
					float size = this.big(i) * back(phase(time, this.fixed(i) * 3, 5 + this.fixed(i) * 3));
					this.rotation.rotationYXZ(time * 0.5F + i, 0.9F * (float) Math.sin(time * 0.35F + i), time * 0.3F + i * 2);
					mesh.shape(EffectShape.LEAVES[i % 3], x + this.spot[0], y + this.spot[1], z + this.spot[2], this.rotation, size, COLORS[i % COLORS.length], this.light);
				}
			}
		}
	}

	/** A white flash, a ball of fire that cools down to smoke, and glowing rubble with trails. */
	private static final class Explosion extends EffectShow {
		private static final int[] HEAT = {0xFFFFFFF0, 0xFFFFE45A, 0xFFFF9A1F, 0xFFE24A12, 0xFF6B2A1C, 0xFF3A3432};

		@Override
		int length() {
			return 44;
		}

		private static int heat(float part) {
			float at = Math.max(0, Math.min(HEAT.length - 1.001F, part * (HEAT.length - 1)));
			return mix(HEAT[(int) at], HEAT[(int) at + 1], at - (int) at);
		}

		@Override
		void tick(int age) {
			double middle = this.height / 2;
			if (age == 0) {
				this.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.45F, 0.6F);
				this.sound(SoundEvents.BLAZE_SHOOT, 0.12F, 0.7F);
				int count = this.few ? 9 : 20;
				for (int i = 0; i < count; i++) {
					double angle = this.turned + i * GOLDEN;
					double fast = this.range(0.16F, 0.38F) * Math.sqrt(this.size);
					double from = this.width + this.room * 0.8;
					Piece rubble = this.piece(EffectShape.CUBE, this.x + Math.cos(angle) * from, this.y + middle + this.range(-0.2F, 0.3F), this.z + Math.sin(angle) * from, Math.cos(angle) * fast, this.range(0.2F, 0.52F), Math.sin(angle) * fast, this.range(0.1F, 0.24F) * this.size, 32 + this.random.nextInt(12));
					if (rubble != null) {
						rubble.color = 0xFFFFE27A;
						rubble.cold = i % 3 == 0 ? 0xFF6E6660 : 0xFF3B3331;
						rubble.gravity = 0.05F;
						rubble.trail = 0xFFFF9226;
					}
				}
				this.ball(ParticleTypes.FLAME, 26, middle, 0.5 * this.size, 0.2);
				this.ball(ParticleTypes.FIREWORK, 22, middle, 0.4 * this.size, 0.34);
				this.dust(ParticleTypes.POOF, 26, this.width + 0.4, 0.24, 0.02);
			}
			if (age < 5) {
				this.add(ParticleTypes.LAVA, this.range(-0.5F, 0.5F), middle, this.range(-0.5F, 0.5F), 0, 0, 0);
			}
			if (age > 1 && age < 18) {
				for (int i = age % 3; i < this.pieces.size(); i += 3) {
					Piece rubble = this.pieces.get(i);
					this.add(ParticleTypes.SMOKE, rubble.x - this.x, rubble.y - this.y, rubble.z - this.z, 0, 0.015, 0);
				}
			}
			if (age > 7 && age < 20) {
				for (int i = 0; i < 2; i++) {
					double angle = this.range(0, TURN);
					double wide = (this.range(0.2F, 1.1F) + this.room) * this.size;
					this.add(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.ELECTRIC_SPARK, Math.cos(angle) * wide, middle + this.range(0, 1.2F) * this.size, Math.sin(angle) * wide, 0, 0.05, 0);
				}
			}
			if (age == 13) {
				this.sound(SoundEvents.FIRE_EXTINGUISH, 0.06F, 0.7F);
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			float middle = y + this.height / 2;
			wave(this, mesh, x, ground, z, 3.4F * this.size, time, 13, 0xFFFF8A2A);
			float up = 1 - phase(time, 0, 8);
			if (up > 0) {
				mesh.wall(x, ground, z, this.width + this.room + 2.4F * this.size * out(phase(time, 0, 13)), 0.8F * this.size * up, 32, fade(0xFFFFB45A, 0.7F * up));
			}
			flash(this, mesh, x, middle, z, 4.2F * this.size, time, 5, 0xFFFFE9A8);
			// Rays through the first moments.
			float rays = 1 - phase(time, 1, 9);
			if (rays > 0) {
				for (int i = 0; i < 10; i++) {
					double angle = this.turned + i * GOLDEN;
					float high = 0.9F - 1.5F * this.fixed(i);
					float far = (1.3F + this.fixed(i + 20)) * this.size * out(phase(time, 0, 6)) + this.room;
					float near = far * 0.35F;
					float outX = (float) Math.cos(angle);
					float outZ = (float) Math.sin(angle);
					mesh.line(x + outX * near, middle + high * near, z + outZ * near, x + outX * far * 1.4F, middle + high * far * 1.4F, z + outZ * far * 1.4F, 0.2F * this.size * rays, 0.02F, fade(0xFFFFF0B0, rays), 0x00FF9A30);
				}
			}
			// The fire: blocks that swell, cool down and shrink away as smoke.
			int count = this.few ? 12 : 24;
			for (int i = 0; i < count; i++) {
				float late = this.fixed(i) * 2.5F;
				float own = time - late;
				float gone = phase(own, 10 + 7 * this.fixed(i + 40), 18 + 8 * this.fixed(i + 40));
				if (own <= 0 || gone >= 1) {
					continue;
				}
				float high = 1 - (i + 0.5F) * 2 / count;
				float flat = (float) Math.sqrt(1 - high * high);
				float angle = this.turned + i * GOLDEN;
				float far = (0.35F + 0.75F * this.fixed(i + 80)) * this.size * out(phase(own, 0, 9)) * (1 + this.width) + this.room;
				float big = (0.42F + 0.4F * this.fixed(i + 60)) * this.size * back(phase(own, 0, 5)) * (1 - gone * gone) * (this.inside ? 0.35F : 1);
				float hot = phase(own, 0, 13 + 5 * this.fixed(i + 40));
				float atX = x + (float) Math.cos(angle) * flat * far;
				float atY = middle + high * far * 0.9F + 0.0016F * own * own * this.size;
				float atZ = z + (float) Math.sin(angle) * flat * far;
				this.rotation.rotationXYZ(i + own * 0.07F, i * 2 + own * 0.09F, i);
				mesh.shape(EffectShape.CUBE, atX, atY, atZ, this.rotation, big, heat(hot), hot < 0.75F ? EffectMesh.FULL_BRIGHT : this.light);
				if (hot < 0.7F) {
					mesh.dot(EffectMesh.DOT, atX, atY, atZ, big * 2.6F, 0, fade(heat(hot + 0.15F), 0.42F * (1 - hot / 0.7F)));
				}
			}
		}
	}

	/** A big banana spins up into the air and bursts into many small ones that bounce around. */
	private static final class Bananas extends EffectShow {
		private static final int BURST = 15;
		private static final ParticleOptions[] CRUMBS = {new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GOLD_NUGGET)), new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GLOWSTONE_DUST))};
		private static final ParticleOptions YELLOW = new DustParticleOptions(0xFFD92E, 1.1F);

		@Override
		int length() {
			return 58;
		}

		private float top() {
			return this.height + 1.05F * this.size;
		}

		@Override
		void tick(int age) {
			if (age == 0) {
				this.sound(SoundEvents.CHICKEN_EGG, 0.5F, 0.7F);
				this.ball(CRUMBS[0], 14, this.height / 2, 0.3, 0.16);
				this.dust(ParticleTypes.POOF, 10, this.width + 0.2, 0.12, 0.02);
			}
			if (age < BURST) {
				double angle = this.turned + age * 0.9;
				double high = this.height / 2 + (this.top() - this.height / 2) * out(phase(age, 0, 12));
				this.add(YELLOW, Math.cos(angle) * 0.5 * this.size, high, Math.sin(angle) * 0.5 * this.size, 0, 0, 0);
				this.add(YELLOW, -Math.cos(angle) * 0.5 * this.size, high, -Math.sin(angle) * 0.5 * this.size, 0, 0, 0);
			}
			if (age == BURST) {
				this.sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.35F, 0.9F);
				this.sound(SoundEvents.CHICKEN_EGG, 0.5F, 1.3F);
				int count = this.few ? 12 : 30;
				for (int i = 0; i < count; i++) {
					double angle = this.turned + i * GOLDEN;
					double fast = this.range(0.07F, 0.25F) * Math.sqrt(this.size);
					boolean peel = i % 7 == 6;
					Piece banana = this.piece(peel ? EffectShape.PEEL : EffectShape.SMALL_BANANA, this.x + Math.cos(angle) * 0.25, this.y + this.top() + this.range(-0.2F, 0.2F), this.z + Math.sin(angle) * 0.25, Math.cos(angle) * fast, this.range(0.12F, 0.42F), Math.sin(angle) * fast, (peel ? 0.5F : this.range(0.36F, 0.58F)) * this.size, 34 + this.random.nextInt(9));
					if (banana != null) {
						banana.rests = true;
						banana.turn(this.range(0, TURN));
						banana.bounce = peel ? 0 : 0.55F;
						// Peels land on their flaps, bananas on their side.
						banana.start.rotationY(this.range(0, TURN));
						if (!peel) {
							banana.start.rotateX(TURN / 4);
						}
					}
				}
				for (int i = 0; i < 34; i++) {
					double angle = i * GOLDEN;
					double fast = this.range(0.05F, 0.24F);
					this.add(CRUMBS[i % 2], Math.cos(angle) * 0.2, this.top(), Math.sin(angle) * 0.2, Math.cos(angle) * fast, this.range(0.02F, 0.3F), Math.sin(angle) * fast);
				}
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			wave(this, mesh, x, ground, z, 2.5F * this.size, time, 14, 0xFFFFD22E);
			flash(this, mesh, x, y + this.height / 2, z, 2.2F * this.size, time, 4, 0xFFFFE884);
			float top = y + this.top();
			if (time < BURST + 0.5F) {
				float high = y + this.height * 0.5F + (top - y - this.height * 0.5F) * out(phase(time, 0, 12));
				float swell = 1 + 0.35F * smooth(11, BURST, time) + 0.05F * (float) Math.sin(time * 2.6F) * smooth(10, 12, time);
				float big = 1.5F * this.size * back(phase(time, 0, 7)) * swell;
				float glow = 0.35F + 0.5F * smooth(9, BURST, time);
				mesh.dot(EffectMesh.DOT, x, high, z, big * 1.9F, 0, fade(0xFFFFE05A, glow));
				mesh.dot(EffectMesh.SPARKLE, x, high, z, big * 2.1F, time * 0.06F, fade(0xFFFFF3B8, glow * 0.8F));
				// Five turns that slow down.
				this.rotation.rotationY(this.turned + 11 * out(phase(time, 0, BURST))).rotateZ(0.5F * (float) Math.sin(time * 0.4F)).rotateX(-0.25F);
				mesh.shape(EffectShape.BANANA, x, high, z, this.rotation, big, WHITE, Math.max(this.light, 0xE0));
				// Light behind it on its way up.
				float left = 1 - phase(time, 6, 13);
				if (left > 0) {
					mesh.line(x, high, z, x, y + this.height * 0.3F, z, 0.7F * this.size, 0.1F, fade(0xFFFFE05A, 0.6F * left), 0x00FFE05A);
				}
			}
			float after = time - BURST;
			flash(this, mesh, x, top, z, 3.4F * this.size, after, 5, 0xFFFFE05A);
			if (after > 0 && after < 10) {
				float left = 1 - after / 10;
				float far = 1.9F * this.size * out(after / 10);
				mesh.ring(x, top, z, EAST, SOUTH, far, 0.4F * this.size * left, 0.1F, 36, fade(0xFFFFE05A, left));
				for (int i = 0; i < 12; i++) {
					double angle = this.turned + i * GOLDEN;
					float high = 1.1F - 1.8F * (i + 0.5F) / 12;
					float outX = (float) Math.cos(angle);
					float outZ = (float) Math.sin(angle);
					mesh.line(x + outX * far * 0.6F, top + high * far * 0.6F, z + outZ * far * 0.6F, x + outX * far * 1.1F, top + high * far * 1.1F, z + outZ * far * 1.1F, 0.03F, 0.13F * left, 0x00FFE05A, fade(0xFFFFF0A0, left));
				}
			}
		}
	}

	/** A big heart rises, beats twice and bursts into small ones that spiral outwards. */
	private static final class Hearts extends EffectShow {
		private static final int BURST = 27;
		private static final int[] COLORS = {0xFFFF4B7E, 0xFFFFFFFF, 0xFFFF9CC4, 0xFFFF2F55, 0xFFD98CFF};
		private static final ParticleOptions PINK = new DustParticleOptions(0xFF6FA5, 0.9F);

		@Override
		int length() {
			return 58;
		}

		private float top() {
			return this.height + 0.95F * this.size;
		}

		@Override
		void tick(int age) {
			if (age == 0) {
				this.ball(PINK, 26, this.height / 2, 0.6 * this.size, 0);
			}
			if (age == 11 || age == 19) {
				this.sound(SoundEvents.WARDEN_HEARTBEAT, 0.6F, 1.5F);
			}
			if (age == BURST) {
				this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.3F);
				this.ball(PINK, 34, this.top(), 0.7 * this.size, 0);
				for (int i = 0; i < 6; i++) {
					double angle = this.turned + i * TURN / 6;
					this.add(ParticleTypes.HEART, Math.cos(angle) * 0.9 * this.size, this.top() + this.range(-0.3F, 0.3F), Math.sin(angle) * 0.9 * this.size, 0, 0, 0);
				}
			}
			if (age < BURST && age % 2 == 0) {
				double angle = this.turned + age * 0.5;
				double wide = this.width + this.room + 0.45 * this.size;
				this.add(PINK, Math.cos(angle) * wide, this.height * age / BURST, Math.sin(angle) * wide, 0, 0, 0);
				this.add(PINK, -Math.cos(angle) * wide, this.height * age / BURST, -Math.sin(angle) * wide, 0, 0, 0);
			}
		}

		/** The bump of a heartbeat: a strong one and a weaker one right after. */
		private static float beat(float time) {
			return bump(time - 11) + 0.55F * bump(time - 14) + bump(time - 19) + 0.55F * bump(time - 22);
		}

		private static float bump(float time) {
			return time <= 0 || time > 6 ? 0 : (float) (Math.sin(Math.PI * Math.min(1, time / 3)) * Math.exp(-time * 0.25F));
		}

		/** The outline of a heart that gets bigger. */
		private void outline(EffectMesh mesh, float x, float y, float z, float heading, float size, int color) {
			float cos = (float) Math.cos(heading);
			float sin = (float) Math.sin(heading);
			float wide = 0.13F * this.size;
			int parts = 28;
			for (int i = 0; i < parts; i++) {
				float ax = (float) EffectShape.heartX(i / (double) parts) * size;
				float ay = (float) EffectShape.heartY(i / (double) parts) * size;
				float bx = (float) EffectShape.heartX((i + 1) / (double) parts) * size;
				float by = (float) EffectShape.heartY((i + 1) / (double) parts) * size;
				mesh.line(x + ax * cos, y + ay, z - ax * sin, x + bx * cos, y + by, z - bx * sin, wide, wide, color, color);
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			wave(this, mesh, x, ground, z, 2.2F * this.size, time, 14, 0xFFFF6FA5);
			flash(this, mesh, x, y + this.height / 2, z, 2 * this.size, time, 4, 0xFFFF9CC2);
			float top = y + this.top();
			float heading = this.turned + time * 0.09F;
			if (time < BURST + 0.5F) {
				float high = y + this.height * 0.45F + (top - y - this.height * 0.45F) * back(phase(time, 0, 10));
				float big = 1.25F * this.size * back(phase(time, 0, 8)) * (1 + 0.24F * beat(time)) * (1 + 0.3F * smooth(BURST - 3, BURST, time));
				mesh.dot(EffectMesh.DOT, x, high, z, big * 2.1F, 0, fade(0xFFFF6FA5, 0.45F + 0.3F * beat(time)));
				this.rotation.rotationY(heading);
				mesh.shape(EffectShape.HEART, x, high, z, this.rotation, big, WHITE, Math.max(this.light, 0xE0));
				for (int i = 0; i < 2; i++) {
					float own = time - 11 - i * 8;
					if (own > 0 && own < 8) {
						this.outline(mesh, x, high, z, heading, (1.3F + 1.9F * out(own / 8)) * this.size, fade(0xFFFF8FB8, 0.85F * (1 - own / 8)));
					}
				}
			}
			float after = time - BURST;
			flash(this, mesh, x, top, z, 3 * this.size, after, 5, 0xFFFF9CC2);
			if (after <= 0) {
				return;
			}
			if (after < 11) {
				this.outline(mesh, x, top, z, heading, (1.5F + 3 * out(after / 11)) * this.size, fade(0xFFFFB4D0, 1 - after / 11));
			}
			int count = this.few ? 12 : 28;
			for (int i = 0; i < count; i++) {
				float own = after - this.fixed(i) * 3;
				float gone = phase(own, 16 + 8 * this.fixed(i + 50), 24 + 5 * this.fixed(i + 50));
				if (own <= 0 || gone >= 1) {
					continue;
				}
				// Two arms that open up while they sink.
				float wide = (0.4F + 1.9F * out(phase(own, 0, 26)) * (0.55F + 0.45F * this.fixed(i + 70))) * this.size + this.room * phase(own, 0, 6);
				float angle = this.turned + (i % 2) * TURN / 2 + i * 0.36F + own * 0.13F;
				float atX = x + (float) Math.cos(angle) * wide;
				float atY = top + (0.5F * (float) Math.sin(own * 0.16F + i) * phase(own, 0, 8) + 0.6F * out(phase(own, 0, 9)) - 0.0028F * own * own) * this.size;
				float atZ = z + (float) Math.sin(angle) * wide;
				float big = (0.26F + 0.2F * this.fixed(i + 90)) * this.size * back(phase(own, 0, 5)) * (1 - gone);
				mesh.dot(EffectMesh.DOT, atX, atY, atZ, big * 2.2F, 0, fade(0xFFFF7FB0, 0.4F * (1 - gone)));
				this.rotation.rotationY(own * 0.2F + i).rotateZ(0.3F * (float) Math.sin(own * 0.3F + i));
				mesh.shape(EffectShape.SMALL_HEART, atX, atY, atZ, this.rotation, big, COLORS[i % COLORS.length], Math.max(this.light, 0xE0));
			}
		}
	}

	/** Two rockets fly up on both sides and burst into a ball and a star, then a bigger one into a banana. */
	private static final class Fireworks extends EffectShow {
		private static final int FLIGHT = 12;
		private static final int[] LAUNCH = {0, 1, 11};
		private static final int[] FIRST = {0xFFFFD92E, 0xFF5AD0FF, 0xFFFFE23A};
		private static final int[] SECOND = {0xFFFF5A3C, 0xFFFF6FD0, 0xFFFFA01F};
		private final float[] spot = new float[3];

		@Override
		int length() {
			return 58;
		}

		private float top(int rocket) {
			return this.height + (rocket == 2 ? 2.7F : 1.35F + 0.3F * rocket) * this.size;
		}

		/** Where a rocket is. They wind around whoever stands there. */
		private void rocket(int rocket, float flown) {
			float done = phase(flown, 0, FLIGHT);
			float angle = this.turned + rocket * TURN / 2 + done * (rocket == 2 ? 6 : 2.4F);
			float wide = rocket == 2 ? (this.width + 0.5F * this.size + this.room) * (1 - 0.9F * smooth(0.4F, 1, done)) : this.width + (0.5F + 0.65F * done) * this.size + this.room;
			this.spot[0] = (float) Math.cos(angle) * wide;
			this.spot[1] = 0.2F + (this.top(rocket) - 0.2F) * (float) Math.pow(done, 1.25);
			this.spot[2] = (float) Math.sin(angle) * wide;
		}

		@Override
		void tick(int age) {
			if (age == 0) {
				this.sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.3F, 1.2F);
				this.dust(ParticleTypes.POOF, 10, this.width + 0.4, 0.08, 0.02);
			}
			if (age == LAUNCH[1] + FLIGHT) {
				this.sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.35F, 1.1F);
			}
			if (age == LAUNCH[2] + FLIGHT) {
				this.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.4F, 1);
			}
			for (int i = 0; i < 3; i++) {
				int flown = age - LAUNCH[i];
				if (flown >= 0 && flown < FLIGHT) {
					this.rocket(i, flown);
					this.add(ParticleTypes.FIREWORK, this.spot[0], this.spot[1] - 0.4, this.spot[2], 0, -0.08, 0);
					this.add(ParticleTypes.SMOKE, this.spot[0], this.spot[1] - 0.5, this.spot[2], 0, 0, 0);
				} else if (flown == FLIGHT) {
					this.rocket(i, FLIGHT);
					int count = i == 2 ? 26 : 16;
					for (int j = 0; j < count; j++) {
						double up = 1 - (j + 0.5) * 2 / count;
						double flat = Math.sqrt(1 - up * up);
						this.add(ParticleTypes.FIREWORK, this.spot[0], this.spot[1], this.spot[2], Math.cos(j * GOLDEN) * flat * 0.13, up * 0.13, Math.sin(j * GOLDEN) * flat * 0.13);
					}
				}
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			wave(this, mesh, x, ground, z, 1.5F * this.size, time, 10, 0xE0FFB040);
			flash(this, mesh, x, ground + 0.2F, z, 1.6F * this.size, time, 4, 0xFFFFC860);
			for (int i = 0; i < 3; i++) {
				float flown = time - LAUNCH[i];
				if (flown < 0) {
					continue;
				}
				if (flown < FLIGHT) {
					this.climb(mesh, i, x, y, z, flown);
				} else {
					this.rocket(i, FLIGHT);
					this.burst(mesh, i, x + this.spot[0], y + this.spot[1], z + this.spot[2], flown - FLIGHT);
				}
			}
		}

		private void climb(EffectMesh mesh, int rocket, float x, float y, float z, float flown) {
			this.rocket(rocket, flown);
			float headX = this.spot[0];
			float headY = this.spot[1];
			float headZ = this.spot[2];
			float oldX = headX;
			float oldY = headY;
			float oldZ = headZ;
			for (int i = 1; i <= 9; i++) {
				this.rocket(rocket, Math.max(0, flown - i * 0.6F));
				int from = mix(0xFFFFF6C8, fade(SECOND[rocket], 0), (i - 1) / 9F);
				int to = mix(0xFFFFF6C8, fade(SECOND[rocket], 0), i / 9F);
				mesh.line(x + oldX, y + oldY, z + oldZ, x + this.spot[0], y + this.spot[1], z + this.spot[2], 0.2F * this.size * (1 - (i - 1) / 9F), 0.2F * this.size * (1 - i / 9F), from, to);
				if (i == 2) {
					// It points where it flies.
					Vector3f along = new Vector3f(headX - this.spot[0], headY - this.spot[1] + 0.01F, headZ - this.spot[2]).normalize();
					this.rotation.rotationTo(0, 1, 0, along.x, along.y, along.z);
				}
				oldX = this.spot[0];
				oldY = this.spot[1];
				oldZ = this.spot[2];
			}
			float big = (rocket == 2 ? 0.85F : 0.6F) * this.size * back(phase(flown, 0, 3));
			mesh.shape(EffectShape.ROCKET, x + headX, y + headY, z + headZ, this.rotation.rotateY(flown * 0.5F), big, mix(FIRST[rocket], WHITE, 0.25F), Math.max(this.light, 0xE0));
			mesh.dot(EffectMesh.SPARKLE, x + oldX * 0.2F + headX * 0.8F, y + oldY * 0.2F + headY * 0.8F, z + oldZ * 0.2F + headZ * 0.8F, 0.9F * big, flown, 0xFFFFE9A0);
		}

		private void burst(EffectMesh mesh, int rocket, float x, float y, float z, float time) {
			if (time > 31) {
				return;
			}
			float big = (rocket == 2 ? 2.1F : 1.35F) * this.size;
			flash(this, mesh, x, y, z, big * 1.9F, time, 4, FIRST[rocket]);
			float flat = (float) Math.sqrt(x * x + z * z);
			// Shapes always face the one who looks.
			float rightX = flat < 0.01F ? 1 : -z / flat;
			float rightZ = flat < 0.01F ? 0 : x / flat;
			int outer = this.few ? 26 : 46;
			for (int i = 0; i < outer; i++) {
				float outX;
				float outY;
				float outZ;
				if (rocket == 0) {
					outY = 1 - (i + 0.5F) * 2 / outer;
					float wide = (float) Math.sqrt(1 - outY * outY);
					outX = (float) Math.cos(i * GOLDEN) * wide;
					outZ = (float) Math.sin(i * GOLDEN) * wide;
				} else {
					float across;
					float turn = i / (float) outer;
					if (rocket == 1) {
						// Five points: along the edge from the tips to the corners between them.
						float at = turn * 10;
						int corner = (int) at;
						float part = at - corner;
						double from = corner * Math.PI / 5;
						double to = (corner + 1) * Math.PI / 5;
						float near = corner % 2 == 0 ? 1.1F : 0.46F;
						float next = corner % 2 == 0 ? 0.46F : 1.1F;
						across = (float) (Math.sin(from) * near * (1 - part) + Math.sin(to) * next * part);
						outY = (float) (Math.cos(from) * near * (1 - part) + Math.cos(to) * next * part);
					} else {
						// A banana: along the outside and back along the inside.
						boolean outside = turn < 0.55F;
						float along = outside ? turn / 0.55F : 1 - (turn - 0.55F) / 0.45F;
						double angle = (along - 0.5) * 2.5;
						double thick = 0.3 * Math.sin(Math.PI * along);
						double wide = 1 + (outside ? thick : -thick * 0.75);
						across = (float) (Math.sin(angle) * wide * 1.05);
						outY = (float) (0.75 - Math.cos(angle) * wide);
						float tilted = across * 0.94F - outY * 0.34F;
						outY = across * 0.34F + outY * 0.94F;
						across = tilted;
					}
					outX = rightX * across;
					outZ = rightZ * across;
				}
				int color = rocket == 2 && (i == 0 || Math.abs(i - outer * 0.55F) < 1.6F) ? 0xFFB07A30 : FIRST[rocket];
				this.spark(mesh, x, y, z, outX, outY, outZ, big, time, i, color, 1);
			}
			// A second layer in another color inside of it.
			int inner = this.few ? 8 : 20;
			for (int i = 0; i < inner && rocket != 2; i++) {
				float outY = 1 - (i + 0.5F) * 2 / inner;
				float wide = (float) Math.sqrt(1 - outY * outY);
				this.spark(mesh, x, y, z, (float) Math.cos(i * GOLDEN) * wide, outY, (float) Math.sin(i * GOLDEN) * wide, big * 0.5F, time, i + 60, SECOND[rocket], 0.8F);
			}
			// Glitter that hangs in the air and twinkles as it falls.
			for (int i = 0; i < 14; i++) {
				float own = time - 5 - this.fixed(i + 130) * 6;
				if (own <= 0 || own > 18) {
					continue;
				}
				float angle = i * GOLDEN + this.turned;
				float wide = big * (0.3F + 0.75F * this.fixed(i + 150));
				float blink = 0.5F + 0.5F * (float) Math.sin(own * 1.3F + i * 2);
				mesh.dot(EffectMesh.SPARKLE, x + (float) Math.cos(angle) * wide, y + big * (0.6F - 1.1F * this.fixed(i + 170)) - 0.035F * own * this.size, z + (float) Math.sin(angle) * wide, 0.34F * this.size * (0.4F + 0.6F * blink), i, fade(i % 2 == 0 ? 0xFFFFF3C0 : SECOND[rocket], (1 - own / 18) * (0.4F + 0.6F * blink)));
			}
		}

		/** One glowing dot with a tail: shoots out, slows down, then sinks and goes out. */
		private void spark(EffectMesh mesh, float x, float y, float z, float outX, float outY, float outZ, float big, float time, int number, int color, float thick) {
			float life = 20 + 9 * this.fixed(number + 200);
			if (time >= life) {
				return;
			}
			float far = big * (1 - (float) Math.exp(-0.26F * time));
			float before = Math.max(0, time - 2.2F - 1.5F * phase(time, 8, 16));
			float farBefore = big * (1 - (float) Math.exp(-0.26F * before));
			float down = 0.0022F * time * time * this.size;
			float downBefore = 0.0022F * before * before * this.size;
			float left = 1 - phase(time, life - 10, life);
			int now = mix(WHITE, color, phase(time, 1, 5));
			float headX = x + outX * far;
			float headY = y + outY * far - down;
			float headZ = z + outZ * far;
			mesh.line(headX, headY, headZ, x + outX * farBefore, y + outY * farBefore - downBefore, z + outZ * farBefore, 0.13F * thick * this.size, 0.02F, fade(now, left), color & 0xFFFFFF);
			mesh.dot(EffectMesh.DOT, headX, headY, headZ, 0.3F * thick * this.size, 0, fade(now, left));
		}
	}

	/** Frost runs over the floor, ice grows out of it and shatters while flakes swirl around. */
	private static final class Snow extends EffectShow {
		private static final int SHATTER = 28;
		private static final ParticleOptions CRUMBS = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.SNOWBALL));
		private final Vector3f lean = new Vector3f();

		@Override
		int length() {
			return 58;
		}

		private int count() {
			return this.few ? 8 : 16;
		}

		private float angle(int i) {
			return this.turned + (i + 0.5F * this.fixed(i)) * TURN / this.count();
		}

		private float wide(int i) {
			return this.width + this.room + (0.4F + 0.65F * this.fixed(i + 20) * (i % 2 + 0.3F)) * this.size;
		}

		private float tall(int i) {
			return (i % 2 == 0 ? 1 + 0.5F * this.fixed(i + 40) : 0.6F + 0.4F * this.fixed(i + 40)) * this.size * Math.min(1.25F, 0.55F + this.height * 0.28F);
		}

		/** They break one after the other, once round. */
		private int breaks(int i) {
			return SHATTER + i * 5 / this.count();
		}

		private Quaternionf leaning(int i) {
			float angle = this.angle(i);
			float tilt = 0.18F + 0.35F * this.fixed(i + 60);
			this.lean.set((float) Math.sin(angle), 0, -(float) Math.cos(angle));
			return this.rotation.rotationAxis(tilt, this.lean).rotateY(i * 2);
		}

		private double floor() {
			return this.ground() - this.y;
		}

		@Override
		void tick(int age) {
			if (age == 0) {
				this.sound(SoundEvents.POWDER_SNOW_BREAK, 0.8F, 0.8F);
				this.ball(ParticleTypes.SNOWFLAKE, 30, this.height / 2, 0.4 * this.size, 0.16);
				this.dust(ParticleTypes.SNOWFLAKE, 24, this.width + 0.3, 0.2, 0.03);
			}
			if (age == 3) {
				this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.8F);
			}
			if (age == SHATTER) {
				this.sound(SoundEvents.GLASS_BREAK, 0.28F, 1.5F);
				this.ball(ParticleTypes.SNOWFLAKE, 24, this.height * 0.6, 0.6 * this.size, 0.2);
			}
			if (age >= 2 && age < 40) {
				double angle = this.turned - age * 0.5;
				double wide = this.width + this.room + 0.9 * this.size;
				this.add(ParticleTypes.SNOWFLAKE, Math.cos(angle) * wide, this.height + 0.6 - age * 0.02, Math.sin(angle) * wide, Math.sin(angle) * 0.08, -0.02, -Math.cos(angle) * 0.08);
			}
			for (int i = 0; i < this.count(); i++) {
				if (this.breaks(i) != age) {
					continue;
				}
				float outX = (float) Math.cos(this.angle(i));
				float outZ = (float) Math.sin(this.angle(i));
				float tall = this.tall(i);
				for (int j = 0; j < 3; j++) {
					float up = 0.2F + 0.3F * j;
					double fast = this.range(0.04F, 0.2F);
					Piece shard = this.piece(EffectShape.CRYSTAL, this.x + outX * (this.wide(i) + up * tall * 0.3F), this.y + this.floor() + up * tall, this.z + outZ * (this.wide(i) + up * tall * 0.3F), outX * fast + this.range(-0.07F, 0.07F), this.range(0.1F, 0.32F), outZ * fast + this.range(-0.07F, 0.07F), tall * this.range(0.24F, 0.42F), 16 + this.random.nextInt(10));
					if (shard != null) {
						shard.gravity = 0.05F;
						shard.bounce = 0.35F;
						shard.rests = true;
						shard.turn(this.range(0, TURN));
						shard.start.rotationY(this.range(0, TURN)).rotateX(TURN / 4);
					}
				}
				for (int j = 0; j < 4; j++) {
					this.add(CRUMBS, outX * this.wide(i), this.floor() + tall * this.range(0.2F, 0.9F), outZ * this.wide(i), this.range(-0.1F, 0.1F), 0.12, this.range(-0.1F, 0.1F));
				}
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			wave(this, mesh, x, ground, z, 2.7F * this.size, time, 15, 0xFF9ADFFF);
			wave(this, mesh, x, ground + 0.01F, z, 2.9F * this.size, time - SHATTER, 12, 0xFFC4EEFF);
			flash(this, mesh, x, y + this.height / 2, z, 2.4F * this.size, time, 4, 0xFFC9F0FF);
			flash(this, mesh, x, y + this.height * 0.5F, z, 2.6F * this.size, time - SHATTER, 4, 0xB0DDF6FF);
			// The frost on the floor.
			float frost = 1 - smooth(40, 56, time);
			float spread = out(phase(time, 0, 13));
			float far = (this.width + this.room * 0.6F + 1.75F * this.size) * 2 * spread;
			mesh.floor(EffectMesh.DOT, x, ground + 0.005F, z, far * 1.15F, 0, fade(0xFFBFEAFF, 0.75F * frost));
			mesh.floor(EffectMesh.FLAKE, x, ground + 0.015F, z, far, this.turned + 0.15F * spread, fade(0xFFF4FCFF, 0.95F * frost));
			for (int i = 0; i < this.count(); i++) {
				float grown = back(phase(time, 1 + i * 0.25F, 6 + i * 0.25F));
				if (time < this.breaks(i) + 0.9F && grown > 0) {
					float atX = x + (float) Math.cos(this.angle(i)) * this.wide(i);
					float atZ = z + (float) Math.sin(this.angle(i)) * this.wide(i);
					float tall = this.tall(i) * grown;
					float thick = this.tall(i) * 1.05F * (0.5F + 0.5F * grown);
					// They shiver before they break.
					float shake = 0.03F * smooth(SHATTER - 5, SHATTER, time) * (float) Math.sin(time * 4 + i);
					mesh.shape(EffectShape.CRYSTAL, atX + shake, ground - 0.04F, atZ, this.leaning(i), thick, tall, thick, WHITE, Math.max(this.light, 0xE0));
					mesh.dot(EffectMesh.DOT, atX, ground + tall * 0.45F, atZ, tall * 1.1F, 0, 0x4886D8FF);
					float glint = 1 - Math.abs(time - 9 - i * 1.1F) / 3;
					if (glint > 0) {
						this.lean.set(0, 0.85F, 0).rotate(this.leaning(i)).mul(tall);
						mesh.dot(EffectMesh.SPARKLE, atX + this.lean.x, ground + this.lean.y, atZ + this.lean.z, 0.75F * this.size * glint, time * 0.1F, fade(WHITE, glint));
					}
				}
			}
			int flakes = this.few ? 9 : 22;
			float there = smooth(1, 7, time) * (1 - smooth(44, 57, time));
			for (int i = 0; i < flakes; i++) {
				float speed = 0.1F + 0.1F * this.fixed(i + 80);
				float angle = this.turned + i * GOLDEN - time * speed;
				float wide = this.width + this.room + (0.5F + 1.1F * this.fixed(i + 110)) * this.size + 0.5F * smooth(SHATTER, SHATTER + 12, time) * this.size;
				// Up with the swirl, down again after.
				float high = (0.1F + this.fixed(i + 140)) * (this.height + 0.8F * this.size) * smooth(0, 16, time) - 0.03F * Math.max(0, time - SHATTER) * this.size;
				if (high > 0) {
					mesh.dot(EffectMesh.FLAKE, x + (float) Math.cos(angle) * wide, y + high, z + (float) Math.sin(angle) * wide, (0.2F + 0.2F * this.fixed(i + 170)) * this.size, time * 0.08F + i, fade(0xFFF2FBFF, there));
				}
			}
		}
	}

	/** A bolt strikes down three times, and sparks crawl over the floor. Nothing is harmed. */
	private static final class Lightning extends EffectShow {
		private static final int[] STRIKES = {0, 5, 12};
		/** The bends of the last bolt, where side arms can start. */
		private final float[] bends = new float[14 * 3];

		@Override
		int length() {
			return 34;
		}

		@Override
		void tick(int age) {
			if (age == 0) {
				this.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.3F, 1.2F);
				this.sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.12F, 1.5F);
				this.ball(ParticleTypes.ELECTRIC_SPARK, 40, this.height / 2, 0.5 * this.size, 0.5);
				this.dust(ParticleTypes.POOF, 18, this.width + 0.3, 0.2, 0.02);
				int count = this.few ? 6 : 14;
				for (int i = 0; i < count; i++) {
					double angle = this.turned + i * GOLDEN;
					double fast = this.range(0.1F, 0.28F);
					double from = this.width + this.room;
					Piece rubble = this.piece(EffectShape.CUBE, this.x + Math.cos(angle) * from, this.ground() + 0.2, this.z + Math.sin(angle) * from, Math.cos(angle) * fast, this.range(0.2F, 0.45F), Math.sin(angle) * fast, this.range(0.08F, 0.17F) * this.size, 24 + this.random.nextInt(9));
					if (rubble != null) {
						rubble.color = 0xFFE4F6FF;
						rubble.cold = 0xFF4A5566;
						rubble.trail = 0xFF7CC4FF;
					}
				}
			}
			if (age > 1 && age < 26 && age % 2 == 0) {
				double angle = this.range(0, TURN);
				double wide = (this.range(0.3F, 1.7F) + this.room) * this.size;
				this.add(ParticleTypes.ELECTRIC_SPARK, Math.cos(angle) * wide, this.ground() - this.y + 0.15, Math.sin(angle) * wide, 0, 0.1, 0);
				this.add(ParticleTypes.SMOKE, Math.cos(angle) * wide * 0.5, this.ground() - this.y + 0.1, Math.sin(angle) * wide * 0.5, 0, 0.04, 0);
			}
		}

		/** A jagged line of light with a white middle. */
		private void bolt(EffectMesh mesh, float ax, float ay, float az, float bx, float by, float bz, int parts, float jag, float thick, float strong, int seed) {
			float oldX = ax;
			float oldY = ay;
			float oldZ = az;
			for (int i = 1; i <= parts; i++) {
				float part = i / (float) parts;
				float off = i == parts ? 0 : jag;
				float nowX = ax + (bx - ax) * part + (this.fixed(seed + i * 3) - 0.5F) * off;
				float nowY = ay + (by - ay) * part + (this.fixed(seed + i * 3 + 1) - 0.5F) * off * 0.6F;
				float nowZ = az + (bz - az) * part + (this.fixed(seed + i * 3 + 2) - 0.5F) * off;
				int glow = fade(0xFF5AA8FF, 0.6F * strong);
				int white = fade(0xFFF4FBFF, strong);
				mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, thick * 5, thick * 5, glow, glow);
				mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, thick * 1.7F, thick * 1.7F, white, white);
				if (i < parts) {
					// Closes the gap on the outside of the bend.
					mesh.dot(EffectMesh.DOT, nowX, nowY, nowZ, thick * 5.5F, 0, glow);
					mesh.dot(EffectMesh.DOT, nowX, nowY, nowZ, thick * 1.9F, 0, white);
				}
				this.bends[i * 3] = nowX;
				this.bends[i * 3 + 1] = nowY;
				this.bends[i * 3 + 2] = nowZ;
				oldX = nowX;
				oldY = nowY;
				oldZ = nowZ;
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			wave(this, mesh, x, ground, z, 3 * this.size, time, 13, 0xFF6AB4FF);
			flash(this, mesh, x, y + this.height * 0.5F, z, 3 * this.size, time, 5, 0xFFA8D8FF);
			float end = this.inside ? y + this.height + 0.9F : y + this.height * 0.4F;
			for (int i = 0; i < (this.calm ? 1 : STRIKES.length); i++) {
				float own = time - STRIKES[i];
				if (own < 0 || own > 5) {
					continue;
				}
				float strong = 1 - own / 5;
				int seed = i * 1000;
				float topX = x + (this.fixed(seed + 500) - 0.5F) * 5;
				float topZ = z + (this.fixed(seed + 501) - 0.5F) * 5;
				float thick = (i == 0 ? 0.13F : 0.08F) * this.size;
				this.bolt(mesh, topX, y + 15, topZ, x, end, z, 13, 1.3F, thick, strong, seed);
				for (int j = 0; j < 3; j++) {
					// Thin side arms. They bend less often, so they leave the later bends of the main one alone.
					int bend = (10 - j * 2) * 3;
					float fromX = this.bends[bend];
					float fromY = this.bends[bend + 1];
					float fromZ = this.bends[bend + 2];
					this.bolt(mesh, fromX, fromY, fromZ, fromX + (this.fixed(seed + 510 + j) - 0.5F) * 5, fromY - 2 - this.fixed(seed + 520 + j) * 1.5F, fromZ + (this.fixed(seed + 530 + j) - 0.5F) * 5, 5, 0.7F, thick * 0.45F, strong * 0.8F, seed + 600 + j * 40);
				}
			}
			// What is left of it crawls outwards over the floor and jumps every other tick.
			float left = 1 - smooth(18, 32, time);
			int jump = (int) (time / 2);
			for (int i = 0; i < 7; i++) {
				if (this.fixed(jump * 31 + i) > 0.35F + 0.65F * left) {
					continue;
				}
				float angle = this.turned + i * TURN / 7 + (this.fixed(jump * 17 + i) - 0.5F) * 0.7F;
				float from = this.width + this.room + 0.2F * this.size + 0.9F * this.size * phase(time, 4, 28);
				float to = from + (0.6F + 0.8F * this.fixed(jump * 13 + i)) * this.size;
				this.bolt(mesh, x + (float) Math.cos(angle) * from, ground + 0.06F, z + (float) Math.sin(angle) * from, x + (float) Math.cos(angle + 0.25F) * to, ground + 0.08F, z + (float) Math.sin(angle + 0.25F) * to, 5, 0.35F * this.size, 0.035F * this.size, 0.4F + 0.6F * left, jump * 97 + i * 50);
			}
			// And some of it around the body.
			for (int i = 0; i < 3; i++) {
				float wide = this.width + this.room + 0.25F * this.size;
				float angle = this.turned + i * TURN / 3 + jump * 1.9F;
				float high = this.height * (0.15F + 0.7F * this.fixed(jump * 7 + i));
				this.bolt(mesh, x + (float) Math.cos(angle) * wide, y + high, z + (float) Math.sin(angle) * wide, x + (float) Math.cos(angle + 1.1F) * wide, y + high + 0.3F * this.size, z + (float) Math.sin(angle + 1.1F) * wide, 5, 0.3F * this.size, 0.03F * this.size, 0.9F * left, jump * 71 + i * 50 + 9000);
			}
		}
	}

	/** Pulls light in from all around, folds together and lets go of it in one burst. */
	private static final class BlackHole extends EffectShow {
		private static final int COLLAPSE = 36;
		private static final int[] COLORS = {0xFFFFC46A, 0xFFFF7AC8, 0xFFA66BFF, 0xFF6FC8FF};
		private final Vector3f one = new Vector3f();
		private final Vector3f other = new Vector3f();

		@Override
		int length() {
			return 56;
		}

		/** Above the head of a player who goes on fighting, or where the victim was. */
		private float middle() {
			return this.follow ? this.height + (this.inside ? 1.4F : 0.85F) * this.size : this.height * 0.5F + 0.3F * this.size;
		}

		@Override
		void tick(int age) {
			if (age == 0) {
				this.sound(SoundEvents.BEACON_DEACTIVATE, 0.4F, 0.7F);
			}
			if (age < COLLAPSE - 4) {
				for (int i = 0; i < 2; i++) {
					double angle = this.range(0, TURN);
					double wide = this.range(1.2F, 2.2F) * this.size;
					double high = this.range(-0.8F, 0.8F) * this.size;
					this.add(ParticleTypes.SMOKE, Math.cos(angle) * wide, this.middle() + high, Math.sin(angle) * wide, -Math.cos(angle) * 0.08, -high * 0.05, -Math.sin(angle) * 0.08);
				}
			}
			if (age == COLLAPSE) {
				this.sound(SoundEvents.ENDERMAN_TELEPORT, 0.2F, 0.6F);
				this.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.35F, 0.7F);
				this.ball(ParticleTypes.END_ROD, 34, this.middle(), 0.2, 0.22);
				this.ball(ParticleTypes.REVERSE_PORTAL, 40, this.middle(), 0.3, 0.3);
				int count = this.few ? 8 : 22;
				for (int i = 0; i < count; i++) {
					double up = 1 - (i + 0.5) * 2 / count;
					double flat = Math.sqrt(1 - up * up);
					double fast = this.range(0.2F, 0.4F) * Math.sqrt(this.size);
					Piece shard = this.piece(EffectShape.CUBE, this.x, this.y + this.middle(), this.z, Math.cos(i * GOLDEN) * flat * fast, up * fast + 0.08, Math.sin(i * GOLDEN) * flat * fast, this.range(0.08F, 0.18F) * this.size, 18 + this.random.nextInt(3));
					if (shard != null) {
						shard.color = mix(COLORS[i % COLORS.length], WHITE, 0.5F);
						shard.cold = 0xFF2A1740;
						shard.trail = COLORS[i % COLORS.length];
						shard.gravity = 0.03F;
						shard.drag = 0.94F;
					}
				}
			}
		}

		@Override
		void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
			y += this.middle();
			float grown = back(phase(time, 0, 8)) * (1 + 0.04F * (float) Math.sin(time * 0.9F)) * (1 - smooth(COLLAPSE - 4, COLLAPSE, time));
			float hole = 0.95F * this.size * grown;
			if (time < COLLAPSE) {
				flash(this, mesh, x, y, z, 2.2F * this.size, time, 4, 0xFFB98AFF);
				mesh.dot(EffectMesh.DOT, x, y, z, hole * 3.4F, 0, 0x9A5A22C8);
				mesh.dot(EffectMesh.DOT, x, y, z, hole * 2.1F, 0, 0xFFFFB25A);
				this.rotation.identity();
				mesh.shape(EffectShape.BALL, x, y, z, this.rotation, hole, 0xFF08040E, 0);
				// The disc of light around it, tilted, with streaks that fall in.
				this.rotation.rotationXYZ(0.42F, 0, 0.2F).rotateY(time * 0.02F);
				this.rotation.transform(this.one.set(1, 0, 0));
				this.rotation.transform(this.other.set(0, 0, 1));
				for (int i = 0; i < 4; i++) {
					float radius = hole * (0.72F + 0.24F * i);
					mesh.ring(x, y, z, this.one, this.other, radius, hole * 0.14F, hole * 0.17F, 40, fade(COLORS[i], (0.95F - 0.17F * i) * phase(time, 1, 7)));
				}
				int streaks = this.few ? 16 : 40;
				for (int i = 0; i < streaks; i++) {
					float cycle = (time * 0.045F + this.fixed(i)) % 1;
					float wide = hole * 0.6F + (1 - cycle) * (1 - cycle) * 2.3F * this.size * Math.min(1, grown);
					float angle = this.turned + i * GOLDEN + 5.5F * cycle * cycle + time * 0.05F;
					float length = 0.22F + 0.5F * cycle;
					float strong = smooth(0, 0.25F, cycle) * grown;
					float high = (this.fixed(i + 60) - 0.5F) * 1.5F * this.size * (1 - cycle);
					float oldX = 0;
					float oldY = 0;
					float oldZ = 0;
					for (int j = 0; j <= 3; j++) {
						float back = angle - length * j / 3;
						float cos = (float) Math.cos(back) * (wide + 0.05F * j);
						float sin = (float) Math.sin(back) * (wide + 0.05F * j);
						float nowX = x + this.one.x * cos + this.other.x * sin;
						float nowY = y + this.one.y * cos + this.other.y * sin + high;
						float nowZ = z + this.one.z * cos + this.other.z * sin;
						if (j > 0) {
							int color = COLORS[i % COLORS.length];
							mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.08F * this.size * (4 - j) / 3, 0.08F * this.size * (3 - j) / 3, fade(color, strong * (4 - j) / 3), fade(color, strong * (3 - j) / 3));
						}
						oldX = nowX;
						oldY = nowY;
						oldZ = nowZ;
					}
				}
			}
			float after = time - COLLAPSE;
			flash(this, mesh, x, y, z, 4 * this.size, after, 6, 0xFFD9B8FF);
			wave(this, mesh, x, ground, z, 3.2F * this.size, after, 14, 0xFFA66BFF);
			if (after > 0 && after < 13) {
				float left = 1 - after / 13;
				float far = 2.9F * this.size * out(after / 13);
				mesh.ring(x, y, z, this.one, this.other, far, 0.8F * this.size * left, 0.12F * this.size, 48, fade(0xFFC79BFF, left));
				mesh.ring(x, y, z, this.one, this.other, far * 0.72F, 0.3F * this.size * left, 0.1F * this.size, 48, fade(0xFFFFC46A, left));
				mesh.line(x, y - 2.6F * this.size * left, z, x, y, z, 0, 0.3F * this.size * left, 0x00D9B8FF, fade(0xFFF2E6FF, left));
				mesh.line(x, y, z, x, y + 2.6F * this.size * left, z, 0.3F * this.size * left, 0, fade(0xFFF2E6FF, left), 0x00D9B8FF);
			}
		}
	}
}

package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector3f;

/** A blizzard pulls in, ice shoots up around frost cracks, a giant snowflake turns above, and all of it shatters under an aurora. */
final class EffectSnow extends EffectShow {
	private static final int HIT = 5;
	private static final int SECOND = 13;
	private static final int SHATTER = 39;
	private static final int BURST = 48;
	private static final int ICE = 0xFF8FDCFF;
	private static final int DEEP = 0xFF4A9BFF;
	private static final int VIOLET = 0xFFB59CFF;
	private static final int[] AURORA = {0xFF4DFFB0, 0xFF45E0FF, 0xFFA97BFF};
	private static final ParticleOptions CRUMBS = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.SNOWBALL));
	private final Vector3f lean = new Vector3f();
	private final Vector3f one = new Vector3f();
	private final Vector3f other = new Vector3f();
	/** To the right and up on the giant snowflake. */
	private final Vector3f right = new Vector3f();
	private final Vector3f up = new Vector3f();

	@Override
	int length() {
		return 78;
	}

	private int count() {
		return this.few ? 13 : 26;
	}

	/** The first ones stand close by, the rest further out. */
	private int near() {
		return this.count() * 2 / 5;
	}

	private float angle(int i) {
		int near = this.near();
		return i < near ? this.turned + (i + 0.4F * this.fixed(i)) * TURN / near : this.turned + (i + 0.6F * this.fixed(i)) * TURN / (this.count() - near);
	}

	private float wide(int i) {
		return this.width + this.room + (i < this.near() ? 0.85F + 0.25F * this.fixed(i + 20) : 1.75F + 0.75F * this.fixed(i + 20)) * this.size;
	}

	private float tall(int i) {
		return (i < this.near() ? 0.7F + 0.45F * this.fixed(i + 40) : 1.25F + 1.05F * this.fixed(i + 40) * (0.5F + i % 2 * 0.5F)) * this.size;
	}

	private float rises(int i) {
		return i < this.near() ? HIT + 2 * this.fixed(i + 50) : SECOND + 4 * this.fixed(i + 50);
	}

	/** They break one after the other, once round. */
	private int breaks(int i) {
		return SHATTER + i * 8 / this.count();
	}

	private double floor() {
		return this.ground() - this.y;
	}

	/** How high the middle of the giant snowflake is above the feet. */
	private float above(float time) {
		return this.height + (1.95F + 0.12F * (float) Math.sin(time * 0.16F)) * this.size;
	}

	/** A flat splinter of light, long and pointed at both ends. The direction is half of it. */
	static void blade(EffectMesh mesh, float x, float y, float z, Vector3f along, Vector3f across, int color) {
		mesh.ring(x, y, z, along, across, 0, 0, 1, 4, color);
	}

	@Override
	void tick(int age) {
		if (age == 0) {
			this.sound(SoundEvents.POWDER_SNOW_BREAK, 0.8F, 0.7F);
		}
		if (age == HIT) {
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 0.7F);
			this.ball(ParticleTypes.SNOWFLAKE, 36, this.height / 2, 0.5 * this.size, 0.24);
			this.dust(ParticleTypes.SNOWFLAKE, 30, this.width + 0.4, 0.3, 0.04);
			this.dust(ParticleTypes.POOF, 10, this.width + 0.6, 0.16, 0.02);
		}
		if (age == SECOND) {
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.2F);
			this.dust(ParticleTypes.SNOWFLAKE, 30, this.width + 1.6 * this.size, 0.16, 0.12);
		}
		if (age == SHATTER) {
			this.sound(SoundEvents.GLASS_BREAK, 0.25F, 1.5F);
		}
		if (age > 2 && age < 60) {
			double angle = this.turned - age * 0.5;
			double wide = this.width + this.room + 1.9 * this.size;
			this.add(ParticleTypes.SNOWFLAKE, Math.cos(angle) * wide, this.height + 1.4 * this.size, Math.sin(angle) * wide, Math.sin(angle) * 0.1, -0.03, -Math.cos(angle) * 0.1);
		}
		if (age == BURST) {
			this.sound(SoundEvents.GLASS_BREAK, 0.3F, 0.9F);
			this.ball(ParticleTypes.SNOWFLAKE, 40, this.above(age), 0.6 * this.size, 0.24);
			int count = this.few ? 22 : 46;
			for (int i = 0; i < count; i++) {
				double angle = i * GOLDEN;
				double far = Math.sqrt((i + 0.5) / count);
				double fast = (0.1 + 0.2 * far) * this.size;
				Piece gem = this.piece(i % 3 == 0 ? EffectShape.CUBE : EffectShape.CRYSTAL, this.x + Math.cos(angle) * far * this.size, this.y + this.above(age) + this.range(-0.8F, 0.8F) * this.size, this.z + Math.sin(angle) * far * this.size, Math.cos(angle) * fast, this.range(0.02F, 0.26F), Math.sin(angle) * fast, (i % 3 == 0 ? this.range(0.07F, 0.14F) : this.range(0.3F, 0.55F)) * this.size, 20 + this.random.nextInt(10));
				if (gem != null) {
					gem.color = i % 4 == 0 ? 0xFFD9CCFF : i % 4 == 1 ? 0xFFB5EEFF : WHITE;
					gem.cold = 0xFFA8D8FF;
					gem.trail = i % 2 == 0 ? ICE : AURORA[i % 3];
					gem.gravity = 0.022F;
					gem.drag = 0.95F;
				}
			}
		}
		for (int i = 0; i < this.count(); i++) {
			if (this.breaks(i) != age) {
				continue;
			}
			float outX = (float) Math.cos(this.angle(i));
			float outZ = (float) Math.sin(this.angle(i));
			float tall = this.tall(i);
			for (int j = 0; j < 3; j++) {
				float high = 0.2F + 0.3F * j;
				double fast = this.range(0.03F, 0.17F);
				Piece shard = this.piece(EffectShape.CRYSTAL, this.x + outX * (this.wide(i) + high * tall * 0.3F), this.y + this.floor() + high * tall, this.z + outZ * (this.wide(i) + high * tall * 0.3F), outX * fast + this.range(-0.08F, 0.08F), this.range(0.12F, 0.36F), outZ * fast + this.range(-0.08F, 0.08F), tall * this.range(0.2F, 0.4F), 18 + this.random.nextInt(12));
				if (shard != null) {
					shard.gravity = 0.045F;
					shard.bounce = 0.35F;
					shard.rests = true;
					shard.color = 0xFFE8F8FF;
					shard.cold = WHITE;
					shard.trail = j == 0 ? 0 : j == 1 ? ICE : VIOLET;
					shard.turn(this.range(0, TURN));
					shard.start.rotationY(this.range(0, TURN)).rotateX(TURN / 4);
				}
			}
			for (int j = 0; j < 3; j++) {
				this.add(CRUMBS, outX * this.wide(i), this.floor() + tall * this.range(0.2F, 0.9F), outZ * this.wide(i), this.range(-0.1F, 0.1F), 0.12, this.range(-0.1F, 0.1F));
			}
		}
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		breakUp(this, mesh, x, ground, z, time, 2, 24, WHITE, ICE, DEEP, VIOLET);
		// Drawn in to one bright point, then everything at once.
		float charge = smooth(0, HIT, time) * (1 - smooth(HIT, HIT + 5, time));
		bloom(this, mesh, x, y + this.height * 0.5F, z, 1.5F * s, charge, ICE);
		flash(this, mesh, x, y + this.height * 0.5F, z, 3.4F * s, time - HIT, 6, 0xFFB9ECFF);
		wave(this, mesh, x, ground, z, 3.4F * s, time - HIT, 13, ICE);
		wave(this, mesh, x, ground + 0.02F, z, 2.5F * s, time - HIT - 3, 16, VIOLET);
		wave(this, mesh, x, ground + 0.01F, z, 3.6F * s, time - SECOND, 15, 0xFFC4EEFF);
		wave(this, mesh, x, y + this.height * 0.6F, z, 2.6F * s, time - SECOND, 10, DEEP);
		wave(this, mesh, x, ground + 0.01F, z, 3.7F * s, time - BURST, 18, 0xFF9DF5E6);
		this.frost(mesh, x, ground, z, time);
		this.spikes(mesh, x, ground, z, time);
		this.blizzard(mesh, x, y, z, ground, time);
		this.giant(mesh, x, y + this.above(time), z, time);
		this.aurora(mesh, x, y, z, time);
	}

	/** Cracks that branch like a snowflake and light up as they run. */
	private void frost(EffectMesh mesh, float x, float ground, float z, float time) {
		float s = this.size;
		float left = 1 - smooth(68, 78, time);
		float spread = out(phase(time, HIT - 1, HIT + 11));
		if (spread <= 0) {
			return;
		}
		float reach = this.width + this.room * 0.6F + 3 * s;
		floorLight(mesh, x, ground, z, reach * 2.3F * spread, 0.55F * left, mix(DEEP, VIOLET, 0.5F + 0.5F * (float) Math.sin(time * 0.12F)));
		mesh.floor(EffectMesh.FLAKE, x, ground + 0.03F, z, reach * 1.5F * spread, this.turned, fade(0xFFE6F8FF, 0.7F * left));
		for (int arm = 0; arm < 6; arm++) {
			float angle = this.turned + arm * TURN / 6;
			for (int part = 0; part < 9; part++) {
				// The arm itself, then pairs of branches further and further out.
				int pair = (part + 1) / 2;
				float from = part == 0 ? 0 : 0.18F + 0.16F * pair;
				float grown = part == 0 ? spread : smooth(from, from + 0.3F, spread);
				if (grown <= 0) {
					continue;
				}
				float turn = part == 0 ? angle : angle + (part % 2 == 0 ? 1 : -1) * (0.85F + 0.25F * this.fixed(arm * 9 + part));
				float half = (part == 0 ? 0.5F : 0.2F - 0.028F * pair) * reach * grown;
				float cos = (float) Math.cos(turn);
				float sin = (float) Math.sin(turn);
				float atX = x + (float) Math.cos(angle) * from * reach + cos * half;
				float atZ = z + (float) Math.sin(angle) * from * reach + sin * half;
				float wide = (part == 0 ? 0.13F : 0.09F) * s;
				float pulse = 0.65F + 0.35F * (float) Math.sin(time * 0.5F - from * 9);
				this.one.set(cos * half, 0, sin * half);
				this.other.set(-sin * wide * 2.6F, 0, cos * wide * 2.6F);
				blade(mesh, atX, ground + 0.04F, atZ, this.one, this.other, fade(DEEP, 0.7F * left));
				this.other.set(-sin * wide, 0, cos * wide);
				blade(mesh, atX, ground + 0.05F, atZ, this.one, this.other, fade(WHITE, left * pulse));
			}
		}
	}

	private void spikes(EffectMesh mesh, float x, float ground, float z, float time) {
		float s = this.size;
		float flat = Math.max(0.1F, (float) Math.sqrt(x * x + z * z));
		for (int i = 0; i < this.count(); i++) {
			float born = this.rises(i);
			float grown = back(phase(time, born, born + 6));
			if (time >= this.breaks(i) + 0.9F || time <= born || grown <= 0) {
				continue;
			}
			float angle = this.angle(i);
			float cos = (float) Math.cos(angle);
			float sin = (float) Math.sin(angle);
			// Lower on your side, so they don't hide who stands in the middle.
			float front = this.inside ? 0.5F : Math.max(0, -(cos * x + sin * z) / flat);
			float full = this.tall(i) * (1 - 0.55F * front);
			float tall = full * grown;
			float thick = (0.55F + 0.55F * full) * (0.4F + 0.6F * grown);
			float shake = 0.04F * smooth(SHATTER - 7, SHATTER, time) * (float) Math.sin(time * 4 + i);
			float atX = x + cos * this.wide(i) + shake;
			float atZ = z + sin * this.wide(i);
			float tilt = 0.16F + 0.3F * this.fixed(i + 60);
			this.lean.set(sin, 0, -cos);
			this.rotation.rotationAxis(tilt, this.lean).rotateY(i * 2);
			int tint = mix(WHITE, i % 3 == 0 ? 0xFFCFC2FF : 0xFFBDEBFF, this.fixed(i + 70));
			mesh.shape(EffectShape.CRYSTAL, atX, ground - 0.05F, atZ, this.rotation, thick, tall, thick, tint, EffectMesh.FULL_BRIGHT);
			// A small one leans against it.
			this.rotation.rotationAxis(tilt + 0.35F, this.lean).rotateY(i);
			mesh.shape(EffectShape.CRYSTAL, atX + cos * 0.1F * s - sin * 0.14F * s, ground - 0.05F, atZ + sin * 0.1F * s + cos * 0.14F * s, this.rotation, thick * 0.6F, tall * 0.45F, thick * 0.6F, WHITE, EffectMesh.FULL_BRIGHT);
			float topX = atX + cos * (float) Math.sin(tilt) * tall;
			float topY = ground + (float) Math.cos(tilt) * tall;
			float topZ = atZ + sin * (float) Math.sin(tilt) * tall;
			float alight = 0.55F + 0.45F * (1 - phase(time, born, born + 9)) + 0.4F * smooth(SHATTER - 8, SHATTER, time);
			mesh.line(atX, ground, atZ, topX, topY, topZ, thick * 0.75F, 0.05F, fade(i % 3 == 0 ? VIOLET : DEEP, 0.6F * alight), fade(ICE, 0.3F * alight));
			mesh.dot(EffectMesh.DOT, atX, ground + 0.1F, atZ, thick * 1.5F, 0, fade(ICE, 0.4F * alight));
			float glint = 1 - Math.abs((time * 1.1F + this.fixed(i + 75) * 16) % 16 - 4) / 3;
			if (glint > 0) {
				mesh.dot(EffectMesh.SPARKLE, topX, topY, topZ, 0.8F * s * glint, time * 0.08F, fade(WHITE, glint));
			}
		}
	}

	/** Flakes and ribbons of icy wind: first inwards, then round and round, and down at the end. */
	private void blizzard(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float s = this.size;
		float pulled = smooth(0, HIT, time);
		float freed = out(phase(time, HIT, HIT + 9));
		float top = this.height + 2.3F * s;
		float windy = smooth(0, 3, time) * (1 - smooth(BURST - 6, BURST + 8, time));
		int parts = this.few ? 12 : 20;
		for (int arm = 0; arm < 5 && windy > 0; arm++) {
			float oldX = 0;
			float oldY = 0;
			float oldZ = 0;
			int color = arm % 3 == 0 ? VIOLET : arm % 3 == 1 ? ICE : DEEP;
			for (int i = 0; i <= parts; i++) {
				float along = i / (float) parts;
				float angle = this.turned + arm * TURN / 5 - time * (0.32F + 0.03F * arm) + along * 2.7F;
				float wide = this.width + this.room + (2.9F * (1 - pulled) * (0.4F + along) + freed * (0.75F + 1.35F * along + 0.2F * (float) Math.sin(time * 0.2F + arm))) * s;
				float nowX = x + (float) Math.cos(angle) * wide;
				float nowY = ground + 0.15F + along * top * (0.45F + 0.4F * freed + 0.03F * arm);
				float nowZ = z + (float) Math.sin(angle) * wide;
				if (i > 0) {
					float strong = windy * (float) Math.sin(along * Math.PI);
					int now = fade(color, 0.42F * strong);
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.42F * s, 0.42F * s, now, now);
					now = fade(WHITE, 0.6F * strong);
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.07F * s, 0.07F * s, now, now);
				}
				oldX = nowX;
				oldY = nowY;
				oldZ = nowZ;
			}
		}
		int flakes = this.few ? 28 : 64;
		float there = smooth(0, 3, time) * (1 - smooth(70, 78, time));
		float falling = Math.max(0, time - BURST);
		for (int i = 0; i < flakes; i++) {
			float speed = (0.1F + 0.13F * this.fixed(i + 80)) * (1 - 0.6F * smooth(BURST, BURST + 14, time));
			float angle = this.turned + i * GOLDEN - Math.min(time, BURST) * (0.1F + 0.13F * this.fixed(i + 80)) - falling * speed * 0.7F;
			float own = 0.55F + 2.3F * this.fixed(i + 150);
			float wide = this.width + this.room + (own * (0.3F + 0.7F * freed) + 2.4F * (1 - pulled)) * s;
			float high = (0.05F + 0.95F * this.fixed(i + 220)) * top * (0.6F + 0.4F * freed) + 0.15F * (float) Math.sin(time * 0.2F + i) - falling * (0.035F + 0.03F * this.fixed(i + 290)) * s;
			if (high <= 0.05F) {
				continue;
			}
			float atX = x + (float) Math.cos(angle) * wide;
			float atZ = z + (float) Math.sin(angle) * wide;
			float big = (i % 7 == 0 ? 0.62F : i % 3 == 0 ? 0.36F : 0.2F) * s;
			float shine = 0.7F + 0.3F * (float) Math.sin(time * 0.6F + i * 2);
			mesh.dot(EffectMesh.FLAKE, atX, y + high, atZ, big, time * 0.07F + i, fade(i % 4 == 0 ? 0xFFD8CCFF : WHITE, there * shine));
			if (i % 3 == 0 && windy > 0) {
				float back = angle + 0.32F;
				mesh.line(atX, y + high, atZ, x + (float) Math.cos(back) * wide, y + high - 0.08F, z + (float) Math.sin(back) * wide, big * 0.35F, 0, fade(ICE, 0.5F * there * windy), ICE & 0xFFFFFF);
			}
		}
	}

	/** The giant snowflake: six arms of light with ice on them, turned towards you. */
	private void giant(EffectMesh mesh, float x, float y, float z, float time) {
		float s = this.size;
		float flat = (float) Math.sqrt(x * x + z * z);
		if (this.inside || flat < 1.2F) {
			// Straight above you it lies flat.
			this.right.set(1, 0, 0);
			this.up.set(0, 0, 1);
		} else {
			float yaw = (float) Math.atan2(x, -z) + 0.35F * (float) Math.sin(time * 0.11F);
			this.right.set((float) Math.cos(yaw), 0, (float) Math.sin(yaw));
			this.up.set(0, 1, 0);
		}
		flash(this, mesh, x, y, z, 4.2F * s, time - BURST, 7, 0xFFA9E6FF);
		float blown = phase(time, BURST, BURST + 11);
		if (blown > 0 && blown < 1) {
			int color = mix(WHITE, VIOLET, blown);
			mesh.ring(x, y, z, this.right, this.up, (0.6F + 2.7F * out(blown)) * s, 0.6F * s * (1 - blown), 0.1F * s, 36, fade(color, 1 - blown));
			mesh.ring(x, y, z, this.right, this.up, (0.3F + 1.7F * out(blown)) * s, 0.4F * s * (1 - blown), 0.08F * s, 30, fade(ICE, 1 - blown));
		}
		float grown = back(phase(time, SECOND - 1, SECOND + 9));
		float left = 1 - smooth(BURST - 0.5F, BURST + 4, time);
		if (time < SECOND - 1 || grown <= 0 || left <= 0) {
			return;
		}
		float swell = 1 + 0.16F * smooth(BURST - 7, BURST, time) + 0.9F * phase(time, BURST, BURST + 4);
		float reach = 1.95F * s * grown * swell;
		float spin = 2.4F * (1 - out(phase(time, SECOND - 1, SECOND + 14))) + time * 0.035F;
		int color = mix(ICE, VIOLET, 0.5F + 0.5F * (float) Math.sin(time * 0.17F));
		bloom(this, mesh, x, y, z, 1.7F * s * grown, 0.75F * left, color);
		mesh.ring(x, y, z, this.right, this.up, reach * 0.36F, 0.12F * s, 0.06F * s, 6, fade(WHITE, 0.8F * left));
		mesh.ring(x, y, z, this.right, this.up, reach * 0.95F, 0.3F * s, 0.05F * s, 36, fade(color, 0.35F * left));
		for (int arm = 0; arm < 6; arm++) {
			float angle = spin + arm * TURN / 6;
			this.splinter(mesh, x, y, z, angle, 0, 0, reach, 0.16F * s, color, left);
			for (int pair = 0; pair < 3; pair++) {
				float from = (0.34F + 0.21F * pair) * reach;
				float length = (0.46F - 0.1F * pair) * reach * smooth(SECOND + 3 + pair * 2, SECOND + 9 + pair * 2, time);
				this.splinter(mesh, x, y, z, angle, from, 0.95F, length, 0.1F * s, color, left);
				this.splinter(mesh, x, y, z, angle, from, -0.95F, length, 0.1F * s, color, left);
			}
			float cos = (float) Math.cos(angle);
			float sin = (float) Math.sin(angle);
			float outX = this.right.x * cos + this.up.x * sin;
			float outY = this.right.y * cos + this.up.y * sin;
			float outZ = this.right.z * cos + this.up.z * sin;
			if (time < BURST + 0.9F) {
				this.rotation.rotationTo(0, 1, 0, outX, outY, outZ);
				mesh.shape(EffectShape.CRYSTAL, x + outX * reach * 0.1F, y + outY * reach * 0.1F, z + outZ * reach * 0.1F, this.rotation, 0.62F * s * grown, reach * 0.62F, 0.62F * s * grown, 0xFFE4F6FF, EffectMesh.FULL_BRIGHT);
				mesh.shape(EffectShape.CRYSTAL, x + outX * reach * 0.68F, y + outY * reach * 0.68F, z + outZ * reach * 0.68F, this.rotation, 0.5F * s * grown, reach * 0.36F, 0.5F * s * grown, 0xFFD6CCFF, EffectMesh.FULL_BRIGHT);
			}
			float twinkle = 0.6F + 0.4F * (float) Math.sin(time * 0.7F + arm * 2);
			mesh.dot(EffectMesh.SPARKLE, x + outX * reach, y + outY * reach, z + outZ * reach, 0.8F * s * twinkle, time * 0.06F, fade(WHITE, left * twinkle));
		}
	}

	/** One line of light on the giant snowflake, from a place on its arm and away from it at an angle. */
	private void splinter(EffectMesh mesh, float x, float y, float z, float arm, float from, float bend, float length, float wide, int color, float strong) {
		if (length < 0.02F) {
			return;
		}
		float half = length / 2;
		float cos = (float) Math.cos(arm + bend);
		float sin = (float) Math.sin(arm + bend);
		float one = (float) Math.cos(arm) * from + cos * half;
		float two = (float) Math.sin(arm) * from + sin * half;
		float atX = x + this.right.x * one + this.up.x * two;
		float atY = y + this.right.y * one + this.up.y * two;
		float atZ = z + this.right.z * one + this.up.z * two;
		this.one.set(this.right).mul(cos * half).add(this.up.x * sin * half, this.up.y * sin * half, this.up.z * sin * half);
		this.other.set(this.right).mul(-sin * wide * 2).add(this.up.x * cos * wide * 2, this.up.y * cos * wide * 2, this.up.z * cos * wide * 2);
		blade(mesh, atX, atY, atZ, this.one, this.other, fade(color, 0.8F * strong));
		this.other.mul(0.4F);
		blade(mesh, atX, atY, atZ, this.one, this.other, fade(WHITE, strong));
	}

	/** Curtains of light that wave behind it. */
	private void aurora(EffectMesh mesh, float x, float y, float z, float time) {
		float s = this.size;
		float strong = smooth(SECOND + 4, SECOND + 18, time) * (0.5F + 0.5F * smooth(BURST, BURST + 6, time)) * (1 - smooth(71, 78, time)) * (this.calm ? 0.6F : 1);
		if (strong <= 0) {
			return;
		}
		float away = this.inside ? this.turned : (float) Math.atan2(z, x);
		int parts = this.few ? 11 : 20;
		for (int band = 0; band < 3; band++) {
			float oldX = 0;
			float oldY = 0;
			float oldZ = 0;
			int color = AURORA[band];
			int next = AURORA[(band + 1) % 3];
			for (int i = 0; i <= parts; i++) {
				float along = i / (float) parts;
				float angle = away + (along - 0.5F) * 2.9F + 0.25F * (float) Math.sin(time * 0.05F + band * 2);
				float wide = this.width + this.room + (2.3F + 0.35F * band + 0.28F * (float) Math.sin(along * 9 + time * 0.16F + band)) * s;
				float nowX = x + (float) Math.cos(angle) * wide;
				float nowY = y + this.height + (0.1F + 0.85F * band + 0.28F * (float) Math.sin(along * 7 - time * 0.13F + band * 2)) * s;
				float nowZ = z + (float) Math.sin(angle) * wide;
				float here = strong * (float) Math.sin(along * Math.PI);
				float tall = (1.7F + 0.45F * (float) Math.sin(along * 23 + time * 0.3F + band)) * s;
				mesh.line(nowX, nowY, nowZ, nowX, nowY + tall, nowZ, 1.15F * s, 1.3F * s, fade(mix(color, next, along * 0.5F), 0.85F * here), next & 0xFFFFFF);
				if (i > 0) {
					int edge = fade(mix(color, WHITE, 0.35F), 0.75F * here);
					mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.14F * s, 0.14F * s, edge, edge);
				}
				oldX = nowX;
				oldY = nowY;
				oldZ = nowZ;
			}
		}
	}
}

package com.bananaos.client;

import static com.bananaos.client.EffectScenes.*;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import org.joml.Vector3f;

/** A storm cloud strikes all around, winds up a crackling ball and sends one huge bolt through it. Nothing is harmed. */
final class EffectLightning extends EffectShow {
	private static final int HIT = 5;
	private static final int[] STRIKES = {HIT, 10, 14, 18, 22};
	private static final int BALL = 21;
	private static final int FINALE = 44;
	private static final int BLUE = 0xFF5AA8FF;
	private static final int VIOLET = 0xFF8A4DFF;
	private static final int CORE = 0xFFF4FBFF;
	/** The bends of the last bolt, where side arms can start. */
	private final float[] bends = new float[16 * 3];
	private final Vector3f one = new Vector3f();
	private final Vector3f other = new Vector3f();

	@Override
	int length() {
		return 74;
	}

	/** Where the ball floats: above the head of a player who goes on fighting, or where the victim was. */
	private float middle() {
		return this.follow ? this.height + (this.inside ? 1.7F : 1.15F) * this.size : 1.75F * this.size;
	}

	private float strikeX(int i) {
		return i == 0 ? 0 : (float) Math.cos(this.turned + i * TURN * 0.4F) * (2.1F * this.size + this.room);
	}

	private float strikeZ(int i) {
		return i == 0 ? 0 : (float) Math.sin(this.turned + i * TURN * 0.4F) * (2.1F * this.size + this.room);
	}

	@Override
	void tick(int age) {
		if (age == 0) {
			this.sound(SoundEvents.BEACON_DEACTIVATE, 0.3F, 1.7F);
		}
		if (age == HIT) {
			this.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.3F, 1.2F);
			this.ball(ParticleTypes.ELECTRIC_SPARK, this.few ? 16 : 36, this.height / 2, 0.5 * this.size, 0.5);
			this.dust(ParticleTypes.POOF, this.few ? 8 : 18, this.width + 0.3, 0.2, 0.02);
			this.rubble(0, 0, this.few ? 7 : 16, 0.24F, 0.4F);
		}
		for (int i = 1; i < STRIKES.length && !this.calm; i++) {
			if (age == STRIKES[i]) {
				this.rubble(this.strikeX(i), this.strikeZ(i), this.few ? 3 : 7, 0.13F, 0.3F);
				for (int j = 0; j < 7; j++) {
					this.add(ParticleTypes.ELECTRIC_SPARK, this.strikeX(i), this.ground() - this.y + 0.2, this.strikeZ(i), this.range(-0.3F, 0.3F), this.range(0.1F, 0.5F), this.range(-0.3F, 0.3F));
				}
			}
		}
		if (age == BALL) {
			this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F, 0.6F);
		}
		if (age == FINALE) {
			this.sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.25F, 1.3F);
			this.ball(ParticleTypes.ELECTRIC_SPARK, this.few ? 24 : 60, this.middle(), 0.6 * this.size, 0.75);
			this.dust(ParticleTypes.POOF, this.few ? 12 : 28, this.width + 0.5, 0.35, 0.03);
			this.rubble(0, 0, this.few ? 18 : 46, 0.36F, 0.62F);
		}
		if (age > FINALE + 4 && age < 66) {
			double angle = this.range(0, TURN);
			double wide = this.range(0.4F, 2.8F) * this.size + this.room;
			this.add(ParticleTypes.SMOKE, Math.cos(angle) * wide, this.ground() - this.y + 0.1, Math.sin(angle) * wide, 0, 0.05, 0);
			this.add(ParticleTypes.ELECTRIC_SPARK, Math.sin(angle) * wide, this.ground() - this.y + 0.15, Math.cos(angle) * wide, 0, 0.12, 0);
		}
	}

	/** Hot stones that fly out of the floor and cool down. */
	private void rubble(float x, float z, int count, float wide, float up) {
		float strong = (float) Math.sqrt(this.size);
		for (int i = 0; i < count; i++) {
			double angle = this.turned + i * GOLDEN;
			double fast = wide * this.range(0.35F, 1) * strong;
			double from = this.width + this.room * 0.6;
			Piece stone = this.piece(EffectShape.CUBE, this.x + x + Math.cos(angle) * from, this.ground() + 0.2, this.z + z + Math.sin(angle) * from, Math.cos(angle) * fast, up * this.range(0.45F, 1) * strong, Math.sin(angle) * fast, this.range(0.06F, i % 5 == 0 ? 0.3F : 0.16F) * this.size, 22 + this.random.nextInt(9));
			if (stone != null) {
				stone.color = i % 3 == 0 ? 0xFFE6D8FF : 0xFFE4F6FF;
				stone.cold = 0xFF3D4058;
				stone.trail = i % 3 == 0 ? 0xFFA578FF : 0xFF6FBCFF;
			}
		}
	}

	/** A jagged line of light: a white middle, blue around it and violet outside. */
	private void bolt(EffectMesh mesh, float ax, float ay, float az, float bx, float by, float bz, int parts, float jag, float thickA, float thickB, float strong, int seed) {
		if (strong <= 0.01F) {
			return;
		}
		float oldX = ax;
		float oldY = ay;
		float oldZ = az;
		float oldThick = thickA;
		int violet = fade(VIOLET, 0.32F * strong);
		int blue = fade(BLUE, 0.6F * strong);
		int white = fade(CORE, strong);
		this.bends[0] = ax;
		this.bends[1] = ay;
		this.bends[2] = az;
		for (int i = 1; i <= parts; i++) {
			float part = i / (float) parts;
			float off = i == parts ? 0 : jag;
			float nowX = ax + (bx - ax) * part + (this.fixed(seed + i * 3) - 0.5F) * off;
			float nowY = ay + (by - ay) * part + (this.fixed(seed + i * 3 + 1) - 0.5F) * off * 0.6F;
			float nowZ = az + (bz - az) * part + (this.fixed(seed + i * 3 + 2) - 0.5F) * off;
			float thick = thickA + (thickB - thickA) * part;
			if (thick > 0.045F) {
				mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, oldThick * 11, thick * 11, violet, violet);
			}
			mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, oldThick * 4.6F, thick * 4.6F, blue, blue);
			mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, oldThick * 1.8F, thick * 1.8F, white, white);
			if (i < parts) {
				// Closes the gap on the outside of the bend.
				mesh.dot(EffectMesh.DOT, nowX, nowY, nowZ, thick * 5.2F, 0, blue);
				mesh.dot(EffectMesh.DOT, nowX, nowY, nowZ, thick * 2, 0, white);
			}
			this.bends[i * 3] = nowX;
			this.bends[i * 3 + 1] = nowY;
			this.bends[i * 3 + 2] = nowZ;
			oldX = nowX;
			oldY = nowY;
			oldZ = nowZ;
			oldThick = thick;
		}
	}

	/** A bolt out of the cloud with side arms that look for another way after a moment. */
	private void strike(EffectMesh mesh, float topX, float topY, float topZ, float x, float end, float z, float own, float length, float thick, int arms, int seed) {
		if (own < 0 || own >= length) {
			return;
		}
		int way = this.calm ? 0 : (int) (own / 2.5F);
		float strong = (1 - own / length) * (1 - 0.35F * (own / 2.5F % 1)) * (this.calm ? 0.7F : 1);
		int parts = 11;
		// It runs down first, within a tick.
		this.bolt(mesh, topX, topY, topZ, x, end, z, parts, 1.15F * this.size, thick * 0.8F, thick * 1.1F, strong, seed + way * 100);
		for (int j = 0; j < arms; j++) {
			// They bend less often, so they leave the later bends of the main one alone.
			int bend = (parts - 1 - j) * 3;
			float fromX = this.bends[bend];
			float fromY = this.bends[bend + 1];
			float fromZ = this.bends[bend + 2];
			int own2 = seed + way * 40 + j * 5 + 5000;
			float angle = this.fixed(own2) * TURN;
			float far = (0.9F + 1.5F * this.fixed(own2 + 1)) * this.size;
			this.bolt(mesh, fromX, fromY, fromZ, fromX + (float) Math.cos(angle) * far, fromY - (0.2F + 1.1F * this.fixed(own2 + 2)) * this.size, fromZ + (float) Math.sin(angle) * far, 4 - j / 2, 0.55F * this.size, thick * 0.5F, 0.01F, strong * 0.85F, own2 + 300);
		}
	}

	/** How bright the storm is lit up from inside just now. */
	private float lit(float time) {
		float most = 0;
		for (int i = 0; i < STRIKES.length; i++) {
			if (time >= STRIKES[i] && (!this.calm || i == 0)) {
				most = Math.max(most, (1 - phase(time, STRIKES[i], STRIKES[i] + 6)) * (i % 2 == 0 ? 1 : 0.5F));
			}
		}
		if (time >= FINALE) {
			most = Math.max(most, 1 - phase(time, FINALE, FINALE + 12));
		}
		return this.calm ? most * 0.4F : most;
	}

	private void cloud(EffectMesh mesh, float x, float y, float z, float time) {
		float grown = back(phase(time, 0, 7));
		float gone = smooth(FINALE + 3, FINALE + 20, time);
		if (gone >= 1) {
			return;
		}
		float lit = this.lit(time);
		float swell = 0.25F + 0.5F * phase(time, FINALE - 12, FINALE);
		int count = this.few ? 28 : 62;
		for (int i = 0; i < count; i++) {
			float part = (i + 0.5F) / count;
			float out = (float) Math.sqrt(part) * 3.1F * this.size * grown + gone * 1.8F * this.size;
			// The middle turns faster, like a whirl.
			float angle = this.turned + i * GOLDEN + time * (0.13F - 0.085F * part);
			float high = ((this.fixed(i + 40) - 0.5F) * 0.7F + 0.45F * (1 - part) + 0.06F * (float) Math.sin(time * 0.2F + i)) * this.size + gone * 0.5F;
			float big = (1.05F - 0.5F * part) * (0.7F + 0.6F * this.fixed(i + 140)) * this.size * grown * (1 - gone);
			float cloudX = x + (float) Math.cos(angle) * out;
			float cloudZ = z + (float) Math.sin(angle) * out;
			int color = mix(this.fixed(i + 240) < 0.5F ? 0xFF2A1F4A : 0xFF1F2A52, 0xFF46407A, this.fixed(i + 340));
			color = mix(color, i % 2 == 0 ? 0xFFC9B6FF : 0xFFA9CCFF, lit * (0.85F - 0.55F * part));
			this.rotation.rotationYXZ(-angle, this.fixed(i + 440) * 0.5F, this.fixed(i + 540) * 0.5F);
			mesh.shape(EffectShape.CUBE, cloudX, y + high, cloudZ, this.rotation, big * 1.2F, big * 0.62F, big, color, EffectMesh.FULL_BRIGHT);
			if (i % 3 == 0) {
				mesh.dot(EffectMesh.DOT, cloudX, y + high - 0.2F * this.size, cloudZ, big * 3, 0, fade(i % 2 == 0 ? VIOLET : 0xFF3D6BFF, (swell * 0.6F + lit * 0.5F) * (1 - gone)));
			}
		}
		bloom(this, mesh, x, y - 0.25F * this.size, z, 2.2F * this.size * grown, (swell + lit) * (1 - gone), 0xFF7F7BFF);
		// Sheet lightning runs along the bottom of it.
		int jump = (int) (time / (this.calm ? 6 : 3));
		for (int i = 0; i < 3 && time < FINALE + 6; i++) {
			float angle = this.fixed(jump * 23 + i + 700) * TURN;
			float out = (0.7F + 1.7F * this.fixed(jump * 29 + i + 700)) * this.size * grown;
			this.bolt(mesh, x + (float) Math.cos(angle) * out, y - 0.35F * this.size, z + (float) Math.sin(angle) * out, x + (float) Math.cos(angle + 1) * out, y - 0.3F * this.size, z + (float) Math.sin(angle + 1) * out, 5, 0.5F * this.size, 0.02F * this.size, 0.03F * this.size, 0.75F * grown, jump * 53 + i * 40 + 7000);
		}
	}

	private void plasma(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		if (time < BALL || time >= FINALE + 1) {
			return;
		}
		float grown = back(phase(time, BALL, BALL + 7)) * (1 + 0.45F * smooth(FINALE - 9, FINALE, time));
		float beat = 1 + 0.07F * (float) Math.sin(time * 1.7F);
		float ball = 0.62F * this.size * grown * beat;
		int color = mix(BLUE, VIOLET, 0.5F + 0.5F * (float) Math.sin(time * 0.35F));
		bloom(this, mesh, x, y, z, ball * 3.4F, 0.95F, color);
		this.rotation.rotationYXZ(time * 0.3F, time * 0.2F, 0);
		mesh.shape(EffectShape.BALL, x, y, z, this.rotation, ball, 0xFFD6ECFF, EffectMesh.FULL_BRIGHT);
		mesh.dot(EffectMesh.SPARKLE, x, y, z, ball * 5, time * 0.12F, fade(0xFFBFD9FF, 0.7F));
		floorLight(mesh, x, ground, z, 5.5F * this.size * grown, 0.5F, color);
		int jump = (int) (time / (this.calm ? 5 : 2));
		for (int i = 0; i < 7; i++) {
			// Short ones that jump over its skin.
			float angle = this.fixed(jump * 7 + i + 800) * TURN;
			float up = (this.fixed(jump * 11 + i + 800) - 0.5F) * 1.6F;
			float flat = (float) Math.sqrt(1 - up * up * 0.9F);
			float skin = ball * 0.62F;
			float far = ball * (1.1F + 0.9F * this.fixed(jump * 13 + i + 800));
			this.bolt(mesh, x + (float) Math.cos(angle) * flat * skin, y + up * skin, z + (float) Math.sin(angle) * flat * skin, x + (float) Math.cos(angle + 0.7F) * flat * far, y + up * far, z + (float) Math.sin(angle + 0.7F) * flat * far, 4, 0.3F * this.size, 0.032F * this.size, 0.008F, 0.95F, jump * 61 + i * 30 + 8000);
		}
		int hold = (int) (time / (this.calm ? 8 : 4));
		int arcs = this.few ? 3 : 5;
		for (int i = 0; i < arcs; i++) {
			// Long ones to the floor. Each stays a moment and shivers.
			float angle = this.turned + (i + this.fixed(hold * 5 + i + 850) * 0.8F) * TURN / arcs + time * 0.04F;
			float far = (1.5F + 1.4F * this.fixed(hold * 3 + i + 870)) * this.size + this.room;
			float footX = x + (float) Math.cos(angle) * far;
			float footZ = z + (float) Math.sin(angle) * far;
			this.bolt(mesh, x + (float) Math.cos(angle) * ball * 0.5F, y, z + (float) Math.sin(angle) * ball * 0.5F, footX, ground + 0.05F, footZ, 8, 0.6F * this.size, 0.05F * this.size, 0.03F * this.size, Math.min(1, grown) * (1 - 0.4F * (time / 4 % 1)), jump * 71 + i * 40 + 9000);
			floorLight(mesh, footX, ground, footZ, 1.3F * this.size, 0.8F, 0xFF7FB6FF);
		}
		for (int i = 0; i < 2; i++) {
			// Two rings that turn against each other, with bright beads that pull a tail along.
			float way = i == 0 ? 1 : -1;
			this.rotation.rotationYXZ(time * 0.11F * way + i * 1.6F, 0.5F * way, 0.3F);
			this.rotation.transform(this.one.set(1, 0, 0));
			this.rotation.transform(this.other.set(0, 0, 1));
			float radius = (1.35F + 0.5F * i) * this.size * grown;
			int tint = i == 0 ? 0xFF8CC8FF : 0xFFA878FF;
			mesh.ring(x, y, z, this.one, this.other, radius, 0.22F * this.size, 0.12F * this.size, 40, fade(tint, 0.7F));
			mesh.ring(x, y, z, this.one, this.other, radius, 0.05F * this.size, 0.04F * this.size, 40, fade(WHITE, 0.85F));
			for (int j = 0; j < 3; j++) {
				float angle = time * 0.42F * way + j * TURN / 3;
				float oldX = 0;
				float oldY = 0;
				float oldZ = 0;
				for (int k = 0; k <= 5; k++) {
					float cos = (float) Math.cos(angle - k * 0.16F * way) * radius;
					float sin = (float) Math.sin(angle - k * 0.16F * way) * radius;
					float nowX = x + this.one.x * cos + this.other.x * sin;
					float nowY = y + this.one.y * cos + this.other.y * sin;
					float nowZ = z + this.one.z * cos + this.other.z * sin;
					if (k == 0) {
						bloom(this, mesh, nowX, nowY, nowZ, 0.4F * this.size, 1, tint);
					} else {
						mesh.line(oldX, oldY, oldZ, nowX, nowY, nowZ, 0.2F * this.size * (6 - k) / 5, 0.2F * this.size * (5 - k) / 5, fade(tint, (6 - k) / 5F), fade(tint, (5 - k) / 5F));
					}
					oldX = nowX;
					oldY = nowY;
					oldZ = nowZ;
				}
			}
		}
	}

	/** Cracks that run through the floor, white hot at first and then colder and colder. */
	private void cracks(EffectMesh mesh, float x, float ground, float z, float after) {
		if (after < 0) {
			return;
		}
		float cooled = phase(after, 3, 26);
		int color = cooled < 0.5F ? mix(0xFFE6F4FF, BLUE, cooled * 2) : mix(BLUE, 0xFF5A1FC0, cooled * 2 - 1);
		float strong = 1 - smooth(18, 30, after);
		int count = this.few ? 6 : 10;
		for (int i = 0; i < count; i++) {
			float angle = this.turned + (i + 0.5F * this.fixed(i + 60)) * TURN / count;
			float far = (2.1F + 1.5F * this.fixed(i + 70)) * this.size * out(phase(after, 0, 5));
			float oldX = x + (float) Math.cos(angle) * (this.room * 0.5F);
			float oldZ = z + (float) Math.sin(angle) * (this.room * 0.5F);
			for (int j = 1; j <= 6; j++) {
				angle += (this.fixed(i * 10 + j + 80) - 0.5F) * 0.55F;
				float nowX = oldX + (float) Math.cos(angle) * far / 6;
				float nowZ = oldZ + (float) Math.sin(angle) * far / 6;
				float wide = 0.15F * this.size * (7 - j) / 6;
				float next = 0.15F * this.size * (6 - j) / 6;
				mesh.line(oldX, ground + 0.03F, oldZ, nowX, ground + 0.03F, nowZ, wide * 4, next * 4, fade(color, 0.45F * strong), fade(color, 0.35F * strong));
				mesh.line(oldX, ground + 0.04F, oldZ, nowX, ground + 0.04F, nowZ, wide, next, fade(mix(color, WHITE, 0.6F * (1 - cooled)), strong), fade(mix(color, WHITE, 0.6F * (1 - cooled)), strong));
				oldX = nowX;
				oldZ = nowZ;
			}
		}
		floorLight(mesh, x, ground, z, 6.5F * this.size, 0.75F * strong * (1 - 0.6F * cooled), color);
	}

	@Override
	void draw(EffectMesh mesh, float x, float y, float z, float ground, float time) {
		float top = y + Math.max(4.6F * this.size, this.middle() + 1.9F * this.size);
		float middle = y + this.middle();
		breakUp(this, mesh, x, ground, z, time, HIT, 28, 0xFFBFE2FF, 0xFF6FB4FF, 0xFF9A6BFF, 0xFFF4FBFF);
		this.cloud(mesh, x, top, z, time);
		// Sparks are pulled up into the cloud, and later into the ball.
		int motes = this.few ? 16 : 38;
		for (int i = 0; i < motes && time < FINALE; i++) {
			float cycle = (time * 0.05F + this.fixed(i + 20)) % 1;
			float angle = this.turned + i * GOLDEN + cycle * 3.5F + time * 0.05F;
			float wide = (0.6F + 2.4F * this.fixed(i + 25)) * this.size * (1 - 0.65F * cycle) + this.room * (1 - cycle);
			float high = ground + (top - ground) * cycle * cycle;
			float moteX = x + (float) Math.cos(angle) * wide;
			float moteZ = z + (float) Math.sin(angle) * wide;
			float strong = smooth(0, 0.2F, cycle) * (1 - smooth(0.8F, 1, cycle)) * phase(time, 0, 3);
			int color = i % 2 == 0 ? 0xFF8CC8FF : 0xFFA878FF;
			mesh.line(moteX, high, moteZ, x + (float) Math.cos(angle - 0.2F) * wide * 1.03F, high - (0.12F + 0.5F * cycle) * this.size, z + (float) Math.sin(angle - 0.2F) * wide * 1.03F, 0.08F * this.size, 0, fade(color, strong), color & 0xFFFFFF);
			mesh.dot(EffectMesh.SPARKLE, moteX, high, moteZ, 0.3F * this.size, angle, fade(color | 0x404040, strong));
		}
		int jump = (int) (time / 2);
		float body = time < HIT ? phase(time, 0, 3) : 0.9F * (1 - smooth(HIT + 6, HIT + 16, time));
		for (int i = 0; i < 5 && body > 0; i++) {
			// Static crawls up the one in the middle.
			float wide = this.width + this.room + 0.25F * this.size;
			float angle = this.turned + i * TURN / 5 + jump * 1.9F;
			float high = this.height * ((this.fixed(i + 30) + time * 0.09F) % 1);
			this.bolt(mesh, x + (float) Math.cos(angle) * wide, y + high, z + (float) Math.sin(angle) * wide, x + (float) Math.cos(angle + 1.2F) * wide, y + high + 0.5F * this.size, z + (float) Math.sin(angle + 1.2F) * wide, 5, 0.3F * this.size, 0.035F * this.size, 0.01F, body, jump * 71 + i * 50 + 10000);
		}
		float head = this.inside ? y + this.height + 0.9F : this.follow ? y + this.height * 0.6F : ground;
		for (int i = 0; i < (this.calm ? 1 : STRIKES.length); i++) {
			float own = time - STRIKES[i];
			if (own < 0 || own > 16) {
				continue;
			}
			float atX = x + this.strikeX(i);
			float atZ = z + this.strikeZ(i);
			this.strike(mesh, x + this.strikeX(i) * 0.55F + (this.fixed(i + 500) - 0.5F), top, z + this.strikeZ(i) * 0.55F + (this.fixed(i + 510) - 0.5F), atX, i == 0 ? head : ground, atZ, own, 7.5F, (i == 0 ? 0.17F : 0.11F) * this.size, i == 0 ? 5 : 3, i * 1000);
			float cold = 1 - own / 16;
			floorLight(mesh, atX, ground, atZ, (i == 0 ? 5 : 2.8F) * this.size, cold, mix(VIOLET, 0xFF9CD0FF, cold));
			bloom(this, mesh, atX, i == 0 ? head : ground + 0.15F, atZ, (i == 0 ? 2 : 1.1F) * this.size, 1 - own / 6, BLUE);
			if (i > 0) {
				float ring = 1 - phase(own, 0, 9);
				mesh.ring(atX, ground + 0.02F, atZ, EAST, SOUTH, 1.3F * this.size * out(1 - ring), 0.3F * this.size, 0.1F * this.size, 24, fade(0xFF86BEFF, ring));
			}
		}
		flash(this, mesh, x, y + this.height * 0.5F, z, 3.6F * this.size, time - HIT, 6, 0xFFA8D8FF);
		wave(this, mesh, x, ground, z, 3.2F * this.size, time - HIT, 13, 0xFF6AB4FF);
		wave(this, mesh, x, ground + 0.02F, z, 2.2F * this.size, time - HIT - 3, 15, VIOLET);
		this.plasma(mesh, x, middle, z, ground, time);

		float after = time - FINALE;
		this.cracks(mesh, x, ground, z, after);
		if (after < 0) {
			return;
		}
		this.strike(mesh, x + 0.3F, top + 1.2F * this.size, z, x, this.inside ? head : ground, z, after, 13, 0.36F * this.size, 7, 20000);
		flash(this, mesh, x, middle, z, 6.5F * this.size, after, 8, 0xFFB4CCFF);
		wave(this, mesh, x, ground, z, 4 * this.size, after, 14, 0xFF8CC8FF);
		wave(this, mesh, x, ground + 0.02F, z, 3.1F * this.size, after - 3, 18, VIOLET);
		float ring = phase(after, 0, 13);
		if (ring < 1) {
			float left = 1 - ring;
			mesh.ring(x, middle, z, this.one, this.other, 3.6F * this.size * out(ring), 0.9F * this.size * left, 0.12F * this.size, 44, fade(0xFF9A8CFF, left));
			mesh.ring(x, middle, z, EAST, SOUTH, 2.7F * this.size * out(ring), 0.4F * this.size * left, 0.1F * this.size, 44, fade(0xFFD6ECFF, left));
			mesh.wall(x, ground, z, this.width + this.room + (0.6F + 1.6F * out(ring)) * this.size, 2.6F * this.size * left, 36, fade(0xFF6A8CFF, 0.6F * left));
			for (int i = 0; i < 14; i++) {
				// Rays of light out of the middle.
				float angle = this.turned + i * GOLDEN;
				float up = 1 - (i + 0.5F) / 7;
				float flat = (float) Math.sqrt(1 - up * up);
				float near = (0.4F + 1.9F * out(ring)) * this.size;
				float far = near + (1.6F * left + 0.2F) * this.size;
				mesh.line(x + (float) Math.cos(angle) * flat * near, middle + up * near, z + (float) Math.sin(angle) * flat * near, x + (float) Math.cos(angle) * flat * far, middle + up * far, z + (float) Math.sin(angle) * flat * far, 0.05F, 0.26F * this.size * left, fade(VIOLET, 0.2F * left), fade(0xFFD6ECFF, left));
			}
		}
		// What is left of it crawls outwards over the floor, and light dust hangs in the air.
		float left = 1 - smooth(12, 29, after);
		for (int i = 0; i < 9; i++) {
			if (this.fixed(jump * 31 + i) > 0.25F + 0.75F * left) {
				continue;
			}
			float angle = this.turned + i * TURN / 9 + (this.fixed(jump * 17 + i) - 0.5F) * 0.7F;
			float from = this.width + this.room + (0.3F + 1.6F * phase(after, 0, 24)) * this.size;
			float to = from + (0.7F + 0.8F * this.fixed(jump * 13 + i)) * this.size;
			this.bolt(mesh, x + (float) Math.cos(angle) * from, ground + 0.06F, z + (float) Math.sin(angle) * from, x + (float) Math.cos(angle + 0.25F) * to, ground + 0.1F + 0.4F * this.fixed(i + jump) * this.size, z + (float) Math.sin(angle + 0.25F) * to, 5, 0.4F * this.size, 0.045F * this.size, 0.01F, 0.3F + 0.7F * left, jump * 97 + i * 50 + 12000);
		}
		int dust = this.few ? 20 : 46;
		for (int i = 0; i < dust; i++) {
			float angle = this.turned + i * GOLDEN + after * 0.02F;
			float far = (0.5F + 2.9F * this.fixed(i + 620)) * this.size * out(phase(after, 0, 11)) + this.room;
			float high = ground + (0.3F + 4 * this.fixed(i + 670)) * this.size * out(phase(after, 0, 11)) - after * after * 0.0016F;
			float twinkle = 0.55F + 0.45F * (float) Math.sin(after * 0.7F + i * 2.1F);
			mesh.dot(EffectMesh.SPARKLE, x + (float) Math.cos(angle) * far, high, z + (float) Math.sin(angle) * far, (0.2F + 0.3F * this.fixed(i + 720)) * this.size, i, fade(i % 3 == 0 ? 0xFFC6A8FF : 0xFFA6D8FF, twinkle * (1 - smooth(16, 30, after))));
		}
	}
}

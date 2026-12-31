package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Take the L: a hand on the forehead, a fist at the belt, and a kick to the side on every beat, first one leg and then the
 * other. In the pixels of a skin like Minecraft's own model: y points down, the feet are at 24, it looks along negative z,
 * and its right side is where x is negative. Arms and legs have elbows and knees, which the game's own model doesn't.
 */
final class Emote {
	static final String TAKE_THE_L = "take_the_l";
	/** Seconds from one kick to the next. */
	private static final float KICK = 0.4F;
	/** When the first one is all the way up; it is the left leg. */
	private static final float FIRST = 0.25F;
	private static final float PI = (float) Math.PI;

	static final int RIGHT_ARM = 0, LEFT_ARM = 1, RIGHT_LEG = 2, LEFT_LEG = 3;

	/** An arm or a leg in two parts. */
	static final class Limb {
		/** Where the shoulder or the hip is, and how the upper part is turned; it hangs down along y. */
		final Vector3f at = new Vector3f();
		final Quaternionf turned = new Quaternionf();
		/** How far the lower part is turned to the back around the knee. */
		float bend;
		/** From the shoulder or hip to the elbow or knee. */
		final float upper;
		final float lower;

		Limb(float upper, float lower) {
			this.upper = upper;
			this.lower = lower;
		}
	}

	final Limb[] limbs = {new Limb(4F, 6F), new Limb(4F, 6F), new Limb(6F, 6F), new Limb(6F, 6F)};
	final Vector3f bodyAt = new Vector3f();
	final Quaternionf body = new Quaternionf();
	final Vector3f headAt = new Vector3f();
	final Quaternionf head = new Quaternionf();

	private final Vector3f hips = new Vector3f();
	private final Vector3f target = new Vector3f();
	private final Vector3f pole = new Vector3f();
	private final Vector3f along = new Vector3f();
	private final Vector3f side = new Vector3f();
	private final Vector3f back = new Vector3f();
	private final Matrix3f axes = new Matrix3f();
	private final Quaternionf rest = new Quaternionf();
	private final float[] foot = new float[3];

	/**
	 * The way of a foot, seen from its hip: when, how far out, down and to the front. It is all the way up at 0 and 1, and
	 * the foot stands on the ground around 0.5. Both are off the ground at 0.2 and 0.76.
	 */
	private static final float[][] STEPS = {
		{0F, 11.2F, 2.2F, 2.6F},
		{0.0625F, 11.0F, 2.9F, 2.8F},
		{0.125F, 8.2F, 6.9F, 2.6F},
		{0.1875F, 4.4F, 9.4F, 2.4F},
		{0.25F, 1.8F, 11.3F, 1.2F},
		{0.3125F, 0F, 11.9F, 0.2F},
		{0.5F, -1.7F, 11.9F, 0F},
		{0.6875F, -0.1F, 11.9F, 0F},
		{0.75F, 2.8F, 9.0F, 2.2F},
		{0.8125F, 4.6F, 7.6F, 3.6F},
		{0.875F, 8.2F, 6.2F, 3.8F},
		{0.9375F, 10.7F, 3.6F, 3.2F},
		{1F, 11.2F, 2.2F, 2.6F}};

	/** From 0 to 1 between two values, starting and ending gently. */
	static float ease(float t, float from, float to) {
		float x = Math.max(0F, Math.min(1F, (t - from) / (to - from)));
		return x * x * (3F - 2F * x);
	}

	/** Goes through all the steps in one smooth line. */
	private void step(float phase) {
		phase -= (float) Math.floor(phase);
		int at = 0;
		while (at < STEPS.length - 2 && phase >= STEPS[at + 1][0]) {
			at++;
		}
		int last = STEPS.length - 1;
		float[] a = STEPS[at];
		float[] b = STEPS[at + 1];
		float[] before = at == 0 ? STEPS[last - 1] : STEPS[at - 1];
		float[] after = at + 1 == last ? STEPS[1] : STEPS[at + 2];
		float fromBefore = at == 0 ? 1F - before[0] : a[0] - before[0];
		float toAfter = at + 1 == last ? after[0] : after[0] - b[0];
		float length = b[0] - a[0];
		float t = (phase - a[0]) / length;
		for (int i = 0; i < 3; i++) {
			float slopeA = (b[i + 1] - before[i + 1]) / (length + fromBefore) * length;
			float slopeB = (after[i + 1] - a[i + 1]) / (length + toAfter) * length;
			float t2 = t * t;
			float t3 = t2 * t;
			this.foot[i] = (2 * t3 - 3 * t2 + 1) * a[i + 1] + (t3 - 2 * t2 + t) * slopeA + (-2 * t3 + 3 * t2) * b[i + 1] + (t3 - t2) * slopeB;
		}
	}

	/**
	 * Poses all of it.
	 *
	 * @param t seconds since it started
	 * @param amount how much of it is there, from 0 for just standing to 1
	 */
	void pose(float t, float amount, float lookX, float lookY) {
		// 1 while the right leg is up and -1 while the left one is.
		float kick = (float) Math.cos((t - FIRST - KICK) / KICK * PI);
		// The rest of the body is a little later than the legs.
		float late = (float) Math.cos((t - 0.045F - FIRST - KICK) / KICK * PI);
		// 0 while a leg is all the way up and 1 in the air between two kicks.
		float air = 0.5F - 0.5F * (float) Math.cos((t - FIRST) / KICK * 2F * PI);
		float high = 11.55F + 1.15F * air * (float) Math.sqrt(air);

		this.hips.set(1.5F * kick * amount, 24F - (12F + (high - 12F) * amount), 0F);
		this.body.rotationZYX((0.05F * late) * amount, 0.13F * late * amount, (0.07F * air - 0.03F) * amount);
		this.bodyAt.set(0F, -12F, 0F).rotate(this.body).add(this.hips);
		this.headAt.set(this.bodyAt);
		float nod = 0.07F + 0.1F * (0.5F - 0.5F * (float) Math.cos((t - FIRST - 0.07F) / KICK * 2F * PI));
		this.head.rotationZYX(-0.07F * late * amount, lookY * (1F - 0.8F * amount) - 0.1F * late * amount, lookX * (1F - 0.8F * amount) + nod * amount);

		// The right hand lies flat on the forehead and stays there, however the head moves. The elbow is up and out.
		float up = ease(t, 0.02F, 0.2F);
		Limb arm = this.limbs[RIGHT_ARM];
		arm.at.set(-6F - 0.7F * up * amount, 2F - 3F * up * amount, -0.8F * up * amount).rotate(this.body).add(this.bodyAt);
		this.target.set(-2.6F, -7F, -6F).rotate(this.head).add(this.headAt);
		this.pole.set(-1F, -0.35F, 0.1F).rotate(this.body);
		this.bend(arm, -1F);
		this.settle(arm, amount * ease(t, 0F, 0.16F));

		// The left fist is at the belt, with the elbow out. It bounces a little with every kick.
		arm = this.limbs[LEFT_ARM];
		arm.at.set(6F, 2F - 0.3F * air * amount, 0F).rotate(this.body).add(this.bodyAt);
		this.target.set(1.4F, 8.9F - 0.7F * air, -4.9F).rotate(this.body).add(this.bodyAt);
		this.pole.set(1F, 0.1F, 0.55F).rotate(this.body);
		this.bend(arm, -1F);
		this.settle(arm, amount * ease(t, 0F, 0.16F));

		for (int leg = RIGHT_LEG; leg <= LEFT_LEG; leg++) {
			float way = leg == RIGHT_LEG ? -1F : 1F;
			Limb limb = this.limbs[leg];
			limb.at.set(1.9F * way, -0.9F * amount, 0F).add(this.hips);
			this.step((t - FIRST - (leg == RIGHT_LEG ? KICK : 0F)) / (2F * KICK));
			// Never into the ground.
			float down = Math.min(this.foot[1] + (this.foot[1] > 11.8F ? 1F : 0F), high) + 0.9F * amount;
			this.target.set(this.foot[0] * way, down, -this.foot[2]).add(limb.at);
			// The knee looks to the front while it stands, and out and up while it kicks.
			float out = ease(this.foot[0], 0F, 6F);
			float kicks = ease(this.foot[0], 6F, 11F);
			this.pole.set((0.25F + 0.65F * out - 0.4F * kicks) * way, -0.75F * kicks, -1F + 0.35F * out);
			this.bend(limb, 1F);
			this.settle(limb, amount);
		}
	}

	/** Bends an arm or a leg so its end is at the target, with the elbow or the knee towards the pole. */
	private void bend(Limb limb, float way) {
		this.along.set(this.target).sub(limb.at);
		float far = this.along.length();
		float a = limb.upper;
		float b = limb.lower;
		float most = (a + b) * 0.999F;
		if (far > most) {
			// The shoulder gives a little when the arm is too short.
			limb.at.fma(Math.min(far - most, 2.5F) / far, this.along);
			far = most;
		}
		this.along.normalize();
		far = Math.max(far, Math.abs(a - b) + 0.5F);
		float cos = Math.max(-1F, Math.min(1F, (a * a + far * far - b * b) / (2F * a * far)));
		float sin = (float) Math.sqrt(1F - cos * cos);
		this.pole.fma(-this.pole.dot(this.along), this.along).normalize();
		// Down the upper part.
		this.back.set(this.pole);
		this.side.set(this.along);
		this.along.mul(cos).fma(sin, this.pole);
		// The front of a leg is where the knee points, and the front of an arm where the hand goes.
		this.back.fma(-this.back.dot(this.along), this.along).normalize().mul(-way);
		this.along.cross(this.back, this.side);
		this.axes.set(this.side.x, this.side.y, this.side.z, this.along.x, this.along.y, this.along.z, this.back.x, this.back.y, this.back.z);
		limb.turned.setFromNormalized(this.axes);
		limb.bend = way * (PI - (float) Math.acos(Math.max(-1F, Math.min(1F, (a * a + b * b - far * far) / (2F * a * b)))));
	}

	/** Goes back to just hanging down, the less of the emote there is. */
	private void settle(Limb limb, float amount) {
		if (amount < 1F) {
			limb.turned.set(this.rest.identity().slerp(limb.turned, amount));
			limb.bend *= amount;
		}
	}

	// --- drawing ---

	/** Draws an arm or a leg from a skin, with a smooth joint: both parts end on the same slanted line, so there is no gap. */
	static final class Box {
		private static final Vector3f CORNER = new Vector3f();
		private static final Vector3f NORMAL = new Vector3f();
		private static final Quaternionf LOWER = new Quaternionf();

		private Box() {
		}

		/**
		 * @param u where its picture starts in the skin
		 * @param wide 4, or 3 for a slim arm
		 * @param top where it starts above the shoulder or hip
		 * @param grow how much bigger it is, for the second layer of the skin
		 */
		static void draw(PoseStack.Pose pose, VertexConsumer buffer, Limb limb, float u, float v, float wide, float top, float grow, int light, int overlay) {
			LOWER.set(limb.turned).rotateX(limb.bend);
			float slant = Math.max(-1.7F, Math.min(1.7F, (float) Math.tan(limb.bend / 2F)));
			float w = wide / 2F + grow;
			float d = 2F + grow;
			float from = -top - grow;
			float to = 12F - top + grow;
			float cut = limb.upper;
			float vTop = v + 4F;
			float vCut = vTop + top + cut;
			float vEnd = v + 16F;
			// Around it: left out of the picture, front, right and back. x, z, x, z, u, u, and where it faces.
			float[][] sides = {{-w, d, -w, -d, u, u + 4F, -1F, 0F}, {-w, -d, w, -d, u + 4F, u + 4F + wide, 0F, -1F}, {w, -d, w, d, u + 4F + wide, u + 8F + wide, 1F, 0F}, {w, d, -w, d, u + 8F + wide, u + 8F + wide * 2F, 0F, 1F}};
			for (float[] s : sides) {
				normal(limb.turned, s[6], 0F, s[7]);
				corner(pose, buffer, limb, limb.turned, s[0], from, s[1], s[4], vTop, light, overlay);
				corner(pose, buffer, limb, limb.turned, s[0], cut - s[1] * slant, s[1], s[4], vCut, light, overlay);
				corner(pose, buffer, limb, limb.turned, s[2], cut - s[3] * slant, s[3], s[5], vCut, light, overlay);
				corner(pose, buffer, limb, limb.turned, s[2], from, s[3], s[5], vTop, light, overlay);
				normal(LOWER, s[6], 0F, s[7]);
				lower(pose, buffer, limb, s[0], s[1] * slant, s[1], s[4], vCut, light, overlay);
				lower(pose, buffer, limb, s[0], to - cut, s[1], s[4], vEnd, light, overlay);
				lower(pose, buffer, limb, s[2], to - cut, s[3], s[5], vEnd, light, overlay);
				lower(pose, buffer, limb, s[2], s[3] * slant, s[3], s[5], vCut, light, overlay);
			}
			normal(limb.turned, 0F, -1F, 0F);
			corner(pose, buffer, limb, limb.turned, -w, from, d, u + 4F, v, light, overlay);
			corner(pose, buffer, limb, limb.turned, -w, from, -d, u + 4F, vTop, light, overlay);
			corner(pose, buffer, limb, limb.turned, w, from, -d, u + 4F + wide, vTop, light, overlay);
			corner(pose, buffer, limb, limb.turned, w, from, d, u + 4F + wide, v, light, overlay);
			normal(LOWER, 0F, 1F, 0F);
			lower(pose, buffer, limb, -w, to - cut, -d, u + 4F + wide, vTop, light, overlay);
			lower(pose, buffer, limb, -w, to - cut, d, u + 4F + wide, v, light, overlay);
			lower(pose, buffer, limb, w, to - cut, d, u + 4F + wide * 2F, v, light, overlay);
			lower(pose, buffer, limb, w, to - cut, -d, u + 4F + wide * 2F, vTop, light, overlay);
		}

		private static void normal(Quaternionf turned, float x, float y, float z) {
			turned.transform(NORMAL.set(x, y, z));
		}

		private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Limb limb, Quaternionf turned, float x, float y, float z, float u, float v, int light, int overlay) {
			turned.transform(CORNER.set(x, y, z)).add(limb.at);
			add(pose, buffer, u, v, light, overlay);
		}

		private static void lower(PoseStack.Pose pose, VertexConsumer buffer, Limb limb, float x, float y, float z, float u, float v, int light, int overlay) {
			// Around the knee, which is at the end of the upper part.
			LOWER.transform(CORNER.set(x, y, z));
			float downX = CORNER.x;
			float downY = CORNER.y;
			float downZ = CORNER.z;
			limb.turned.transform(CORNER.set(0F, limb.upper, 0F)).add(downX, downY, downZ).add(limb.at);
			add(pose, buffer, u, v, light, overlay);
		}

		private static void add(PoseStack.Pose pose, VertexConsumer buffer, float u, float v, int light, int overlay) {
			buffer.addVertex(pose, CORNER.x / 16F, CORNER.y / 16F, CORNER.z / 16F).setColor(0xFFFFFFFF).setUv(u / 64F, v / 64F).setOverlay(overlay).setLight(light).setNormal(pose, NORMAL.x, NORMAL.y, NORMAL.z);
		}
	}
}

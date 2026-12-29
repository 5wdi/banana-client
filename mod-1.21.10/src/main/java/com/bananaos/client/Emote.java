package com.bananaos.client;

import java.util.List;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/**
 * One of our own moves for the player.
 *
 * @param length in seconds, or 0 when it goes on until it is stopped
 */
public record Emote(String id, String name, String symbol, float length, Move move) {
	/** Sets up the body for a moment, in seconds since the start. */
	public interface Move {
		void at(float t, Body body);
	}

	private static final float PI = (float) Math.PI;

	public static final List<Emote> ALL = List.of(new Emote("take_the_l", "Take the L", "music", 0F, Emote::takeTheL));

	/** Pointing finger and thumb, each as x, y, z and the size, seen from the middle of the fist. Together they are an L for whoever looks at the player. */
	public static final float[][] FINGERS = {{-1.3F, -6.3F, -3F, 1.5F, 6.9F, 1.4F}, {-1.3F, -0.9F, -3.05F, 5.9F, 1.5F, 1.4F}};
	/** From the shoulder to the middle of the fist. */
	private static final float FIST = 8F;

	public boolean loops() {
		return this.length <= 0F;
	}

	@Nullable
	public static Emote byId(String id) {
		for (Emote emote : ALL) {
			if (emote.id.equals(id)) {
				return emote;
			}
		}
		return null;
	}

	/** An arm or a leg. The angles mean the same on both sides. */
	public static final class Limb {
		/** Swings it to the front and up; PI is straight up. */
		public float forward;
		/** Turns what points to the front towards the other side. */
		public float in;
		/** Swings it away from the body; the other way around while it points up. */
		public float out;
		/** Moves where it is attached, down. */
		public float y;

		void clear() {
			this.forward = 0F;
			this.in = 0F;
			this.out = 0F;
			this.y = 0F;
		}

		void set(float forward, float in, float out) {
			this.forward = forward;
			this.in = in;
			this.out = out;
		}

		void turn(Quaternionf turn, float side) {
			turn.rotationZYX(-side * this.out, side * this.in, -this.forward);
		}
	}

	/**
	 * A body to pose, in the pixels of a skin like Minecraft's own model: y points down, the feet are at 24 and it looks along
	 * negative z. The upper body bends at the waist and takes the head and the arms along. It always stands on the ground
	 * with whatever is lowest, unless it is lifted.
	 */
	public static final class Body {
		public static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5, PARTS = 6;
		private static final float WAIST = 12F;
		private static final float GROUND = 24F;

		public final Limb rightArm = new Limb();
		public final Limb leftArm = new Limb();
		public final Limb rightLeg = new Limb();
		public final Limb leftLeg = new Limb();
		/** Moves all of it: to its left, off the ground, and backwards. */
		float x;
		float lift;
		float z;
		/** Turns all of it around the waist: to the front, around, and to its left. */
		float fall;
		float spin;
		float tip;
		/** The same for only the upper body. */
		float bend;
		float twist;
		float side;
		float nod;
		float headTurn;
		float headTip;
		float headZ;
		/** Lets the upper body down over the legs, as bending the knees would. */
		float sink;
		/** Takes the right hand from where the arm is to a spot in front of the head, from 0 to 1. */
		float reach;
		final Vector3f spot = new Vector3f();
		/** How much of the pointing finger and the thumb is out, from 0 to 1. */
		public float fingers;
		/** How much the head still looks where the player looks. */
		float follow;

		/** Where the parts are and how they are turned, after {@link #solve}. */
		public final Vector3f[] at = new Vector3f[PARTS];
		public final Quaternionf[] turned = new Quaternionf[PARTS];
		private final Quaternionf whole = new Quaternionf();
		private final Quaternionf upper = new Quaternionf();
		private final Quaternionf bent = new Quaternionf();
		private final Vector3f corner = new Vector3f();
		private final Vector3f way = new Vector3f();

		public Body() {
			for (int i = 0; i < PARTS; i++) {
				this.at[i] = new Vector3f();
				this.turned[i] = new Quaternionf();
			}
		}

		private void clear() {
			this.rightArm.clear();
			this.leftArm.clear();
			this.rightLeg.clear();
			this.leftLeg.clear();
			this.x = this.lift = this.z = 0F;
			this.fall = this.spin = this.tip = 0F;
			this.bend = this.twist = this.side = 0F;
			this.nod = this.headTurn = this.headTip = this.headZ = 0F;
			this.sink = this.reach = this.fingers = 0F;
			this.follow = 0.4F;
		}

		/** Poses it for an emote. {@code lookX} and {@code lookY} say where the player looks. */
		public void pose(Emote emote, float seconds, float lookX, float lookY) {
			this.clear();
			emote.move.at(seconds, this);
			this.nod += lookX * this.follow;
			this.headTurn += lookY * this.follow;
			this.solve();
		}

		private void solve() {
			this.whole.rotationYXZ(this.spin, this.fall, this.tip);
			this.upper.set(this.whole).mul(this.bent.rotationYXZ(this.twist, this.bend, this.side));
			this.place(BODY, 0F, this.sink, 0F, this.upper);
			this.turned[BODY].set(this.upper);
			this.place(HEAD, 0F, this.sink, this.headZ, this.upper);
			this.turned[HEAD].rotationZYX(this.headTip, this.headTurn, this.nod).premul(this.upper);
			this.limb(RIGHT_ARM, this.rightArm, -1F, 5F, 2F + this.sink, this.upper);
			this.limb(LEFT_ARM, this.leftArm, 1F, 5F, 2F + this.sink, this.upper);
			this.limb(RIGHT_LEG, this.rightLeg, -1F, 1.9F, WAIST, this.whole);
			this.limb(LEFT_LEG, this.leftLeg, 1F, 1.9F, WAIST, this.whole);

			if (this.reach > 0F) {
				this.reachOut();
			}

			float lowest = Math.max(this.lowest(BODY, 4F, 0F, 12F, 2F), this.lowest(HEAD, 4F, -8F, 0F, 4F));
			lowest = Math.max(lowest, Math.max(this.lowest(RIGHT_LEG, 2F, 0F, 12F, 2F), this.lowest(LEFT_LEG, 2F, 0F, 12F, 2F)));
			for (Vector3f each : this.at) {
				each.add(this.x, GROUND - lowest - this.lift, this.z);
			}
		}

		/** Turns the right arm so its fist is at the spot, however the head moves. The shoulder gives a little when the arm is too long or too short. */
		private void reachOut() {
			Vector3f shoulder = this.at[RIGHT_ARM];
			Quaternionf turn = this.turned[RIGHT_ARM];
			Quaternionf rest = new Quaternionf(turn);
			// Comes to the front with the arm, so the arm passes the cheek.
			shoulder.add(this.corner.set(-1.1F, -0.6F, -2F).mul(this.reach).rotate(this.upper));
			Vector3f target = new Vector3f(this.spot).rotate(this.turned[HEAD]).add(this.at[HEAD]).sub(shoulder);
			// The arm hangs beside the shoulder's middle, so that is taken off, better each time.
			for (int i = 0; i < 4; i++) {
				this.corner.set(-1F, 0F, 0F).rotate(i == 0 ? this.upper : turn);
				this.way.set(target).sub(this.corner).rotate(this.bent.set(this.upper).conjugate());
				float far = Math.max(0.01F, this.way.length());
				turn.rotationZYX(0F, -(float) Math.atan2(this.way.x, -this.way.z), -(float) Math.acos(Math.max(-1F, Math.min(1F, this.way.y / far)))).premul(this.upper);
			}
			this.corner.set(-1F, FIST, 0F).rotate(turn);
			this.way.set(target).sub(this.corner);
			if (this.way.length() > 3F) {
				this.way.normalize(3F);
			}
			shoulder.fma(this.reach, this.way);
			turn.set(rest.slerp(turn, this.reach));
		}

		private void place(int part, float x, float y, float z, Quaternionf by) {
			this.at[part].set(x, y - WAIST, z).rotate(by).add(0F, WAIST, 0F);
		}

		private void limb(int part, Limb limb, float side, float x, float y, Quaternionf by) {
			this.place(part, side * x, y + limb.y, 0F, by);
			limb.turn(this.turned[part], side);
			this.turned[part].premul(by);
		}

		/** The lowest corner of a part. */
		private float lowest(int part, float wide, float top, float bottom, float deep) {
			float lowest = -100F;
			for (int i = 0; i < 8; i++) {
				this.corner.set((i & 1) == 0 ? -wide : wide, (i & 2) == 0 ? top : bottom, (i & 4) == 0 ? -deep : deep).rotate(this.turned[part]);
				lowest = Math.max(lowest, this.corner.y + this.at[part].y);
			}
			return lowest;
		}
	}

	/** Where the fingers are, in pixels: at the fist, but turned like the head, so they always read the same. */
	public static Matrix4f hand(Vector3f arm, Quaternionf armTurn, Quaternionf headTurn, boolean slim, float size) {
		return new Matrix4f().translation(new Vector3f(slim ? -0.5F : -1F, FIST, 0F).rotate(armTurn).add(arm)).rotate(headTurn).scale(size);
	}

	// --- timing ---

	private static float sin(float x) {
		return (float) Math.sin(x);
	}

	/** From 0 to 1 between two moments, starting and ending gently. */
	private static float ease(float t, float from, float to) {
		float x = Math.max(0F, Math.min(1F, (t - from) / (to - from)));
		return x * x * (3F - 2F * x);
	}

	/** Comes until {@code there}, stays, and goes from {@code leave} on. */
	private static float during(float t, float from, float there, float leave, float gone) {
		return ease(t, from, there) - ease(t, leave, gone);
	}

	/** The height of a jump, from 0 over 1 to 0. */
	private static float hop(float t, float from, float to) {
		float x = Math.max(0F, Math.min(1F, (t - from) / (to - from)));
		return 4F * x * (1F - x);
	}

	// --- the emotes ---

	/** Seconds for one hop, at 135 beats a minute. */
	private static final float BEAT = 60F / 135F;
	/** When the hopping starts, after the hand went up. */
	private static final float READY = 0.62F;

	/** An L at the forehead while hopping from leg to leg. After six kicks it leans in and wiggles for two beats, and starts over. */
	private static void takeTheL(float t, Body b) {
		b.follow = 0.25F;
		// Winds up: ducks, swings the arm back, and slaps the L to the forehead.
		float duck = during(t, 0F, 0.17F, 0.2F, 0.42F);
		float raise = ease(t, 0.18F, 0.46F);
		float slap = hop(t, 0.42F, 0.62F);
		b.spot.set(-3.2F, -7.1F, -5.9F);
		b.reach = raise;
		b.fingers = ease(t, 0.3F, 0.48F);

		float beats = Math.max(0F, (t - READY) / BEAT);
		float bar = beats % 8F;
		float in = beats % 1F;
		float go = ease(t, READY - 0.12F, READY + 0.2F);
		float wiggle = during(bar, 5.9F, 6.3F, 7.6F, 8F) * go;
		// Kicks quickly, holds it a moment and pulls back. Above 0 it is the right leg.
		float kick = during(in, 0F, 0.34F, 0.5F, 0.97F) * go * (1F - wiggle);
		float side = (int) beats % 2 == 0 ? kick : -kick;
		float right = Math.max(0F, side);
		float left = Math.max(0F, -side);
		float air = hop(in, 0F, 0.52F) * go;
		float land = hop(in, 0.48F, 1F) * go;
		float shake = sin(beats * PI * 2F) * wiggle;

		b.lift = 2.3F * air * (1F - 0.6F * wiggle);
		b.sink = 1.5F * duck + 1.15F * land + 0.8F * wiggle;
		b.x = 1.7F * side + 1.2F * shake;
		b.z = -1.2F * wiggle;
		b.tip = 0.08F * side;
		b.spin = 0.16F * sin(bar * PI / 4F) * go * (1F - wiggle);
		b.rightLeg.set(0.34F * right - 0.16F * left + 0.12F * duck, 0F, 0.05F + 0.86F * right - 0.03F * left + 0.12F * wiggle);
		b.leftLeg.set(0.34F * left - 0.16F * right + 0.12F * duck, 0F, 0.05F + 0.86F * left - 0.03F * right + 0.12F * wiggle);

		b.side = 0.21F * side + 0.17F * shake;
		b.twist = -0.16F * side + 0.12F * shake - 0.12F * duck;
		b.bend = 0.3F * duck - 0.07F * slap + 0.07F * land + 0.24F * wiggle - 0.05F * air;
		b.headTip = -0.48F * side - 0.34F * shake;
		b.headTurn = 0.14F * side - 0.1F * shake;
		b.nod = 0.22F * duck - 0.2F * slap + 0.1F * land - 0.1F * air - 0.14F * wiggle;

		b.rightArm.set(-0.75F * duck, 0F, 0.1F);
		// The other arm swings along, and goes back to the hip for the wiggle.
		float pump = side * (1F - wiggle);
		b.leftArm.set(0.4F * duck + 0.85F * pump - 0.42F * wiggle, 0.25F * Math.max(0F, pump), 0.1F + go * (0.3F + 0.35F * left) + 0.22F * wiggle);
		b.leftArm.y = -0.5F * land * go;
	}
}

package com.bananaos.client;

import java.util.List;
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

	public static final List<Emote> ALL = List.of(new Emote("take_the_l", "Hold This L", "person", 0F, Emote::takeTheL), new Emote("banana_split", "Banana Split", "music", 0F, Emote::bananaSplit));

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
		/** Moves where it is attached: away from the body, and down. */
		public float x;
		public float y;

		void clear() {
			this.forward = 0F;
			this.in = 0F;
			this.out = 0F;
			this.x = 0F;
			this.y = 0F;
		}

		void set(float forward, float in, float out) {
			this.forward = forward;
			this.in = in;
			this.out = out;
		}

		/** Holds an arm out to the side, from 0 for hanging down to PI for straight up, without cutting into the head. */
		void raise(float out, float forward) {
			this.set(forward, 0F, out);
			this.x = 1.15F * (1F - (float) Math.cos(out));
			this.y = -0.6F * (1F - (float) Math.cos(out));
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
			this.sink = this.reach = 0F;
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

		/** Moves the hips to its left while both feet stay where they are. */
		private void hips(float left) {
			this.x += left;
			this.rightLeg.out += left / 12F;
			this.leftLeg.out -= left / 12F;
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
			shoulder.add(this.corner.set(-1.4F, -1.2F, -3.1F).mul(this.reach).rotate(this.upper));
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
			this.place(part, side * (x + limb.x), y + limb.y, 0F, by);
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

	/** Follows moments and values, one after the other, and stands still for an instant at each. The last value has to be the first one again. */
	private static float keys(float at, float[] track) {
		for (int i = 2; i < track.length; i += 2) {
			if (at < track[i]) {
				return track[i - 1] + (track[i + 1] - track[i - 1]) * ease(at, track[i - 2], track[i]);
			}
		}
		return track[track.length - 1];
	}

	// --- the emotes ---

	/** Both emotes repeat after this many beats. */
	private static final float PHRASE = 8F;

	/** Seconds for a beat of the taunt, at 116 beats a minute. */
	private static final float TAUNT_BEAT = 60F / 116F;
	/** When the taunt begins, after the hand went up. */
	private static final float READY = 0.6F;
	/** Which leg it stands on: 1 is the left one. */
	private static final float[] WEIGHT = {0F, 0F, 0.4F, 1F, 0.95F, 1F, 1.4F, -1F, 1.95F, -1F, 2.4F, 1F, 2.9F, 1F, 3.35F, 0F, 8F, 0F};
	/** The heel that is free taps twice. */
	private static final float[] RIGHT_HEEL = {0F, 0F, 0.12F, 0F, 0.42F, 1F, 0.6F, 0.45F, 0.8F, 1F, 1.15F, 0F, 2.12F, 0F, 2.42F, 1F, 2.6F, 0.45F, 2.8F, 1F, 3.2F, 0F, 8F, 0F};
	private static final float[] LEFT_HEEL = {0F, 0F, 1.12F, 0F, 1.42F, 1F, 1.6F, 0.45F, 1.8F, 1F, 2.15F, 0F, 8F, 0F};
	private static final float[] NO_NO = {0F, 0F, 3.6F, 0F, 3.9F, 1F, 4.25F, -1F, 4.6F, 1F, 4.95F, -0.8F, 5.25F, 0F, 8F, 0F};

	/** A flat hand on the forehead, as if it can't believe how bad you are: sways and taps, leans back, says no, shimmies and bows. */
	private static void takeTheL(float t, Body b) {
		b.follow = 0.2F;
		// Winds up: ducks, swings the arm back, and slaps the hand to the forehead.
		float duck = during(t, 0F, 0.17F, 0.2F, 0.42F);
		float slap = hop(t, 0.4F, 0.62F);
		b.reach = ease(t, 0.18F, 0.44F);

		float beats = Math.max(0F, (t - READY) / TAUNT_BEAT);
		float at = beats % PHRASE;
		// The head and the free arm come a bit later than the hips.
		float late = Math.max(0F, beats - 0.14F) % PHRASE;
		float go = ease(t, READY - 0.05F, READY + 0.3F);
		float weight = keys(at, WEIGHT);
		float lateWeight = keys(late, WEIGHT);
		float right = keys(at, RIGHT_HEEL);
		float left = keys(at, LEFT_HEEL);
		float lean = during(at, 3.05F, 3.55F, 4.95F, 5.35F);
		float no = keys(at, NO_NO);
		// A bit further out while the head turns under it.
		b.spot.set(-1.2F, -6.8F, -5.9F - 0.8F * Math.abs(no));
		float shimmy = during(at, 5.1F, 5.4F, 6.25F, 6.55F);
		float shake = sin(at * PI * 4F) * shimmy;
		float bow = during(at, 6.45F, 6.95F, 7.3F, 7.85F);
		float lateBow = during(late, 6.45F, 6.95F, 7.3F, 7.85F);
		float dip = 0.5F - 0.5F * (float) Math.cos(at * PI * 2F);

		b.sink = 1.6F * duck + go * (0.75F * dip * (1F - bow) + 0.7F * shimmy + 0.5F * bow);
		b.rightLeg.set(0.62F * right - 0.34F * bow + 0.1F * lean, 0F, 0.1F + 0.1F * right + 0.05F * shimmy);
		b.leftLeg.set(0.62F * left + 0.1F * bow + 0.1F * lean, 0F, 0.1F + 0.1F * left + 0.05F * shimmy);
		b.hips(2.1F * weight - 1.1F * shake);
		b.rightLeg.y = -0.3F * right;
		b.leftLeg.y = -0.3F * left;
		b.fall = -0.1F * lean;
		b.spin = -0.12F * lateWeight + 0.18F * bow;

		b.side = -0.2F * weight + 0.12F * shake;
		b.twist = -0.2F * duck + 0.1F * weight + 0.34F * shake;
		b.bend = 0.32F * duck - 0.12F * slap - 0.4F * lean + 0.12F * shimmy + 0.62F * bow;
		b.headTip = 0.3F * lateWeight - 0.12F * shake + 0.12F * lean;
		b.headTurn = 0.42F * no - 0.1F * lateWeight - 0.2F * shake;
		b.nod = 0.2F * duck - 0.24F * slap + go * 0.12F * (0.5F - 0.5F * (float) Math.cos((at - 0.14F) * PI * 2F)) + 0.12F * lean + 0.2F * lateBow;

		b.rightArm.set(-0.75F * duck, 0F, 0.1F);
		// The other hand is on the hip, and swings open wide for the bow.
		float open = during(late, 6.35F, 6.8F, 7.35F, 7.9F);
		float hip = go * (1F - open);
		b.leftArm.set(-0.5F * duck + 0.42F * hip + 0.25F * open, 0.95F * hip, 0.1F + 0.22F * hip + 1.25F * open - 0.05F * lateWeight);
		b.leftArm.y = -0.7F * shake - 0.4F * dip * go;
	}

	/** Seconds for a beat of the banana, at 128 beats a minute. */
	private static final float BANANA_BEAT = 60F / 128F;
	/** Bends to its left and right like a banana, and springs over the middle. */
	private static final float[] CURVE = {0F, 0F, 0.45F, 1F, 0.75F, 0.85F, 1.35F, -1F, 1.7F, -0.85F, 2.3F, 1F, 2.65F, 0.85F, 3.05F, 0F, 8F, 0F};
	/** The arms over the head come off like a peel, one after the other, and bounce at the end. */
	private static final float[] RIGHT_PEEL = {0F, 0F, 2.9F, 0F, 3.1F, -0.05F, 3.55F, 1F, 3.8F, 0.82F, 4.05F, 0.93F, 6.7F, 0.93F, 7.35F, 0F, 8F, 0F};
	private static final float[] LEFT_PEEL = {0F, 0F, 3.8F, 0F, 4F, -0.05F, 4.45F, 1F, 4.7F, 0.82F, 4.95F, 0.93F, 6.7F, 0.93F, 7.35F, 0F, 8F, 0F};
	/** Slips on the peel, nearly falls over twice, and gets up again. */
	private static final float[] SLIP = {0F, 0F, 4.95F, 0F, 5.35F, 1F, 5.7F, 0.72F, 6.05F, 0.95F, 6.6F, 0F, 8F, 0F};
	private static final float[] ROCK = {0F, 0F, 5F, 0F, 5.35F, 0.7F, 5.75F, -1F, 6.15F, 0.8F, 6.6F, 0F, 8F, 0F};

	/** Bends like a banana, peels itself, slips on the peel, and spins back into shape. */
	private static void bananaSplit(float t, Body b) {
		b.follow = 0.2F;
		float beats = t / BANANA_BEAT;
		float at = beats % PHRASE;
		float late = Math.max(0F, beats - 0.16F) % PHRASE;
		float curve = keys(at, CURVE);
		float lateCurve = keys(late, CURVE);
		float rightPeel = keys(at, RIGHT_PEEL);
		float leftPeel = keys(at, LEFT_PEEL);
		float slip = keys(at, SLIP);
		float lateSlip = keys(late, SLIP);
		float rock = keys(at, ROCK);
		float peeling = during(at, 3F, 3.3F, 4.6F, 5F);
		float duck = during(at, 6.55F, 6.85F, 6.9F, 7.1F);
		float air = hop(at, 6.98F, 7.72F);
		float land = hop(at, 7.68F, 8F);
		float dip = 0.5F - 0.5F * (float) Math.cos(at * PI * 2F);
		float wave = sin(at * PI * 2F) * peeling;

		b.lift = 4.5F * air;
		b.spin = PI * 2F * ease(at, 6.85F, 7.85F) + 0.25F * wave;
		b.sink = 0.9F * dip * (1F - slip) * (1F - air) + 1.6F * duck + 1.3F * land;
		b.tip = 0.1F * curve + 0.1F * rock;
		b.side = -0.58F * curve - 0.22F * rock + 0.1F * wave;
		b.fall = -0.55F * slip;
		b.z = -3.5F * slip;
		b.bend = 0.2F * slip + 0.3F * duck - 0.1F * air;
		b.twist = 0.3F * rock;

		float wide = 0.17F + 0.8F * air;
		// The legs do a split in the air. One leg shoots out to the front, the other one stays below.
		b.rightLeg.set(1.15F * slip, 0F, wide + 0.12F * slip);
		b.leftLeg.set(-0.62F * slip + 0.3F * duck, 0F, wide);
		b.hips(2.4F * curve + 1.2F * wave);

		b.headTip = -0.2F * lateCurve - 0.25F * rock;
		b.headTurn = 0.55F * (during(at, 2.95F, 3.3F, 3.7F, 4F) - during(at, 3.9F, 4.25F, 4.6F, 4.9F)) - 0.25F * rock;
		b.nod = 0.35F * lateSlip + 0.1F * dip - 0.15F * air;

		// Both arms flail in circles while it slips.
		float flail = during(at, 5F, 5.3F, 6.2F, 6.65F);
		float circle = (at - 5F) * PI * 2F;
		b.rightArm.raise(PI - 0.08F - 0.4F * Math.max(0F, lateCurve) - 2.2F * rightPeel + flail * (0.4F + 0.8F * sin(circle)), flail * 1.1F * (float) Math.cos(circle));
		b.leftArm.raise(PI - 0.08F - 0.4F * Math.max(0F, -lateCurve) - 2.2F * leftPeel + flail * (0.4F - 0.8F * sin(circle)), -flail * 1.1F * (float) Math.cos(circle));
	}
}

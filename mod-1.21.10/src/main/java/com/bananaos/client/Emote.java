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

	public static final List<Emote> ALL = List.of(new Emote("take_the_l", "Hold This L", "person", 0F, Emote::takeTheL), new Emote("banana_split", "Banana Split", "music", 0F, Emote::bananaSplit),
		new Emote("worm", "The Worm", "sparkle", 0F, Emote::worm), new Emote("fresh_squeezed", "Fresh Squeezed", "sun", 0F, Emote::freshSqueezed), new Emote("smooth_step", "Smooth Step", "walk", 0F, Emote::smoothStep));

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

	/** The dances repeat after this many beats. */
	private static final float PHRASE = 8F;

	/** Seconds for a beat of the taunt, at 150 beats a minute. */
	private static final float TAUNT_BEAT = 60F / 150F;
	/** When the taunt begins, after the hand went up. */
	private static final float READY = 0.5F;

	/** Pulls the ends of a swing out, so a kick snaps and then hangs in the air for a moment. */
	private static float snap(float x) {
		return Math.signum(x) * (float) Math.pow(Math.abs(x), 0.8);
	}

	/** Goes from one leg to the other, a kick on every beat: 1 is the right leg out. The last two beats are twice as fast. */
	private static float kick(float at) {
		return snap(sin(at * PI * (at < 6F ? 1F : 2F)));
	}

	/** A hand on the forehead, and hops from leg to leg that kick out to the sides. Then quick little kicks, right in your face. */
	private static void takeTheL(float t, Body b) {
		b.follow = 0.2F;
		// Winds up: ducks, swings the arm back, and slaps the hand to the forehead.
		float duck = during(t, 0F, 0.15F, 0.18F, 0.4F);
		float slap = hop(t, 0.34F, 0.54F);
		b.reach = ease(t, 0.14F, 0.38F);

		float beats = Math.max(0F, (t - READY) / TAUNT_BEAT);
		float at = beats % PHRASE;
		float go = ease(t, READY, READY + 0.15F);
		// What hangs on the body comes a bit later than the legs.
		float late = beats < 0.12F ? 0F : (beats - 0.12F) % PHRASE;
		float kick = go * kick(at);
		float lateKick = go * kick(late);
		float out = Math.abs(kick);
		float quick = during(at, 5.7F, 6.2F, 7.5F, 8F);
		float big = 1F - 0.4F * quick;
		float right = Math.max(0F, kick) * big;
		float left = Math.max(0F, -kick) * big;

		b.spot.set(-1.2F, -6.8F, -5.9F);
		// Up in the air with the kick, down on both feet between two of them.
		b.lift = go * 1.9F * out * out * (1F - 0.6F * quick);
		b.sink = 1.5F * duck + go * (1.3F * (1F - out) + 0.8F * quick);
		b.x = 1.5F * kick * big;
		b.tip = 0.17F * kick * big;
		b.spin = -0.2F * kick * big;

		b.rightLeg.set(0.62F * right - 0.16F * left, 0F, 0.07F + 0.82F * right);
		b.leftLeg.set(0.62F * left - 0.16F * right, 0F, 0.07F + 0.82F * left);
		b.rightLeg.y = -0.4F * right;
		b.leftLeg.y = -0.4F * left;

		// The upper body stays on top of the leg it stands on.
		b.side = -0.07F * kick;
		b.twist = -0.2F * duck + 0.24F * lateKick * big;
		b.bend = 0.3F * duck - 0.1F * slap - 0.07F * out * (1F - quick) + 0.2F * quick;
		b.headTip = 0.2F * lateKick;
		b.headTurn = 0.1F * lateKick;
		b.nod = 0.2F * duck - 0.22F * slap - 0.1F * go * Math.abs(lateKick) - 0.16F * quick;

		b.rightArm.set(-0.75F * duck, 0F, 0.1F);
		// The free arm swings against the legs like when running, and goes wide for the quick kicks.
		b.leftArm.set(-0.5F * duck + go * (0.3F + 0.75F * lateKick * big), 0.35F * go * (1F - quick), 0.1F + go * (0.3F + 0.2F * Math.abs(lateKick) + 0.75F * quick));
		b.leftArm.y = -0.5F * go * Math.abs(lateKick);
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

	/** Seconds for one wave through the whole body. */
	private static final float WAVE = 0.85F;

	/** Dives to the floor and goes on as a worm: a wave that runs from the head down to the feet. */
	private static void worm(float t, Body b) {
		b.follow = 0.1F;
		float duck = during(t, 0F, 0.14F, 0.16F, 0.4F);
		float down = ease(t, 0.16F, 0.55F);
		float go = ease(t, 0.5F, 0.85F);
		float wave = t / WAVE * PI * 2F;
		// How steep each part is, with the head end up. The legs follow later, as the wave has to get there first.
		float chest = down * 0.1F + go * 0.42F * sin(wave);
		float legs = go * 0.5F * sin(wave - 1.9F);
		float head = go * 0.3F * sin(wave + 0.7F);

		b.sink = 1.5F * duck;
		b.lift = 3F * hop(t, 0.16F, 0.5F);
		b.fall = down * PI / 2F;
		// From the side, so everybody sees the wave, and turning a little all the time.
		b.spin = down * (1.15F + 0.35F * sin(t * 0.7F));
		b.x = go * 1.5F * sin(wave + 0.6F);
		b.bend = 0.3F * duck - chest;
		b.nod = -0.55F * down - head;
		b.rightLeg.set(legs, 0F, 0.05F);
		b.leftLeg.set(legs, 0F, 0.05F);

		// The hands stay on the floor in front of the shoulders, however high the chest is.
		float high = Math.max(-3F, Math.min(9F, -1.5F + 12F * sin(chest) + 8F * Math.max(0F, sin(legs))));
		float reach = PI - (float) Math.asin(high / 10F) - chest;
		b.rightArm.set(-0.5F * duck + down * reach, 0F, 0.1F - 0.4F * down);
		b.leftArm.set(-0.5F * duck + down * reach, 0F, 0.1F - 0.4F * down);
		b.rightArm.x = b.leftArm.x = 0.6F * down;
	}

	/** Seconds for a beat of the juice, at 132 beats a minute. */
	private static final float JUICE_BEAT = 60F / 132F;

	/** Swings the arms and knees from side to side as loose as it gets, picks oranges, squeezes them, and bursts. */
	private static void freshSqueezed(float t, Body b) {
		b.follow = 0.2F;
		float beats = t / JUICE_BEAT;
		float at = beats % PHRASE;
		float late = Math.max(0F, beats - 0.13F) % PHRASE;
		float pick = during(at, 3.8F, 4.15F, 5.8F, 6.1F);
		float squeeze = during(at, 5.8F, 6.2F, 7F, 7.4F);
		float burst = during(at, 7.05F, 7.4F, 7.55F, 8F);
		float swing = 1F - pick - during(at, 5.8F, 6.1F, 7.6F, 8F);
		// One swing to a side takes a beat.
		float side = sin(at * PI);
		float lateSide = sin(late * PI);
		float dip = 0.5F + 0.5F * (float) Math.cos(at * PI * 2F);
		float shake = sin(at * PI * 4F) * squeeze;

		b.lift = 1.5F * swing * (1F - dip) + 3.6F * hop(at, 7.15F, 7.75F);
		b.sink = 1.4F * dip * (swing + 0.7F * pick) + 1.9F * squeeze;
		b.hips(2.6F * side * swing - 1.8F * side * pick + 1.2F * shake);
		b.tip = -0.1F * side * swing;
		b.spin = 0.3F * side * swing + 0.25F * shake;

		// The knee on the free side comes up with every swing.
		float right = Math.max(0F, side) * swing;
		float left = Math.max(0F, -side) * swing;
		float wide = 0.16F + 0.12F * squeeze + 0.55F * burst;
		b.rightLeg.forward = 0.75F * right + 0.1F * squeeze;
		b.leftLeg.forward = 0.75F * left + 0.1F * squeeze;
		b.rightLeg.out += wide + 0.2F * right;
		b.leftLeg.out += wide + 0.2F * left;
		b.rightLeg.y = -0.9F * right;
		b.leftLeg.y = -0.9F * left;

		b.side = 0.16F * side * swing + 0.2F * side * pick;
		b.twist = 0.5F * lateSide * swing + 0.4F * shake;
		b.bend = 0.12F * swing + 0.3F * squeeze - 0.18F * burst;
		b.headTip = -0.22F * lateSide * swing + 0.12F * lateSide * pick - 0.15F * shake;
		b.headTurn = -0.3F * lateSide * swing + 0.3F * lateSide * pick;
		b.nod = 0.12F * dip - 0.28F * pick + 0.22F * squeeze - 0.3F * burst;

		// Both arms fly to the same side and up; then one after the other reaches for an orange.
		float up = Math.abs(lateSide);
		float rightUp = pick * (0.5F + 0.5F * lateSide);
		float leftUp = pick * (0.5F - 0.5F * lateSide);
		b.rightArm.set(swing * (0.55F + 0.75F * up) + 1.35F * squeeze + 0.5F * pick, 0.55F * squeeze, 0.12F + 0.85F * lateSide * swing + 2.4F * rightUp + 2.1F * burst);
		b.leftArm.set(swing * (0.55F + 0.75F * up) + 1.35F * squeeze + 0.5F * pick, 0.55F * squeeze, 0.12F - 0.85F * lateSide * swing + 2.4F * leftUp + 2.1F * burst);
		b.rightArm.x = 1.2F * rightUp + 0.9F * burst;
		b.leftArm.x = 1.2F * leftUp + 0.9F * burst;
		b.rightArm.y = b.leftArm.y = -0.7F * pick - 0.5F * burst + 0.5F * shake;
	}

	/** Seconds for a beat of the smooth one, at 100 beats a minute. */
	private static final float SMOOTH_BEAT = 60F / 100F;
	/** Which way the arms sweep: out to its left, over to its right, and back down. */
	private static final float[] SWEEP = {0F, 0F, 1.6F, 0F, 1.75F, -0.15F, 2.2F, 1F, 2.5F, 0.92F, 3.05F, -0.8F, 3.35F, -0.7F, 3.9F, 0F, 8F, 0F};
	/** One foot crosses in front of the other, taps twice, and goes back. */
	private static final float[] CROSS = {0F, 0F, 3.5F, 0F, 3.9F, 1F, 4.15F, 0.8F, 4.4F, 1F, 4.65F, 0.8F, 4.95F, 0F, 8F, 0F};

	/** Easy steps from side to side, a wide sweep with the arm, a crossed foot, two kicks and a clap. Looks best with a friend. */
	private static void smoothStep(float t, Body b) {
		b.follow = 0.3F;
		float beats = t / SMOOTH_BEAT;
		float at = beats % PHRASE;
		float late = Math.max(0F, beats - 0.15F) % PHRASE;
		float step = 1F - during(at, 1.5F, 1.9F, 7.7F, 8F);
		float sweep = keys(at, SWEEP);
		float lateSweep = keys(late, SWEEP);
		float cross = keys(at, CROSS);
		float right = hop(at, 5F, 5.6F);
		float left = hop(at, 5.55F, 6.15F);
		float sway = during(at, 6F, 6.35F, 6.95F, 7.2F);
		float clap = during(at, 6.95F, 7.25F, 7.65F, 8F);
		float side = sin(at * PI);
		float lateSide = sin(late * PI);
		float dip = 0.5F - 0.5F * (float) Math.cos(at * PI * 2F);
		float kick = right + left;

		b.sink = 1.35F * dip * (1F - 0.5F * kick) + 0.5F * cross;
		b.lift = 0.9F * kick;
		b.hips(2.4F * side * (step + sway) + 1.6F * sweep + 0.7F * right - 0.7F * left);
		b.tip = 0.06F * (right - left);
		b.spin = 0.14F * lateSide * step - 0.3F * sweep + 0.35F * cross - 0.3F * clap;

		b.rightLeg.forward += 0.4F * cross + 1.05F * right - 0.15F * left + 0.12F * Math.max(0F, side) * step;
		b.leftLeg.forward += 1.05F * left - 0.15F * right + 0.12F * Math.max(0F, -side) * step;
		b.rightLeg.out += 0.08F - 0.68F * cross + 0.12F * right;
		b.leftLeg.out += 0.08F + 0.06F * cross + 0.12F * left;
		// In front of the other leg instead of through it.
		b.rightLeg.y = -0.8F * cross - 0.3F * right;
		b.leftLeg.y = -0.3F * left;

		b.side = -0.08F * side * (step + sway) + 0.2F * sweep + 0.07F * cross;
		b.twist = -0.2F * lateSide * step - 0.35F * sweep + 0.3F * lateSide * sway;
		b.bend = 0.05F + 0.1F * cross - 0.1F * kick + 0.08F * clap;
		b.headTip = 0.1F * lateSide * (step + sway) + 0.16F * lateSweep;
		b.headTurn = -0.35F * lateSweep + 0.12F * lateSide * step;
		b.nod = 0.1F * dip + 0.22F * cross - 0.08F * clap;

		float swing = 0.55F * lateSide * step;
		float claps = 0.5F + 0.5F * (float) Math.cos((at - 7.3F) * PI * 4F);
		float open = Math.abs(lateSweep);
		b.rightArm.set(swing + 0.35F * open - 0.35F * right + 0.45F * left + 1.75F * clap, 0.28F * clap * claps, 0.14F + 0.35F * dip * step + 1.35F * Math.max(0F, -lateSweep) - 0.3F * Math.max(0F, lateSweep) + 0.75F * sway * Math.max(0F, lateSide) + 0.12F * clap * (1F - claps));
		b.leftArm.set(-swing + 0.35F * open - 0.35F * left + 0.45F * right + 1.75F * clap, 0.28F * clap * claps, 0.14F + 0.35F * dip * step + 1.45F * Math.max(0F, lateSweep) - 0.3F * Math.max(0F, -lateSweep) + 0.75F * sway * Math.max(0F, -lateSide) + 0.12F * clap * (1F - claps));
		b.rightArm.y = b.leftArm.y = -0.4F * dip - 0.4F * open;
	}
}

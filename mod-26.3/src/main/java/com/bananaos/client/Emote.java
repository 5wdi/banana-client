package com.bananaos.client;

import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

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

	public static final List<Emote> ALL = List.of(
		new Emote("wave", "Wave", "person", 2.6F, Emote::wave),
		new Emote("clap", "Clap", "sparkle", 3.2F, Emote::clap),
		new Emote("dance", "Dance", "music", 0F, Emote::dance),
		new Emote("disco", "Disco", "star", 0F, Emote::disco),
		new Emote("split", "Banana Split", "down", 4.2F, Emote::split),
		new Emote("peel", "Peel", "gift", 5.2F, Emote::peel),
		new Emote("facepalm", "Facepalm", "mute", 3.2F, Emote::facepalm),
		new Emote("cheer", "Cheer", "flag", 0F, Emote::cheer),
		new Emote("bow", "Bow", "people", 2.8F, Emote::bow),
		new Emote("point", "Point", "right", 2.4F, Emote::point),
		new Emote("jacks", "Jumping Jacks", "up", 0F, Emote::jacks),
		new Emote("robot", "Robot", "chip", 0F, Emote::robot),
		new Emote("sleepy", "Sleepy", "clock", 0F, Emote::sleepy),
		new Emote("flex", "Flex", "shield", 0F, Emote::flex),
		new Emote("noodle", "Noodle Arms", "refresh", 0F, Emote::noodle));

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
		/** Moves where it is attached. */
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
		/** How much the head still looks where the player looks. */
		float follow;

		/** Where the parts are and how they are turned, after {@link #solve}. */
		public final Vector3f[] at = new Vector3f[PARTS];
		public final Quaternionf[] turned = new Quaternionf[PARTS];
		private final Quaternionf whole = new Quaternionf();
		private final Quaternionf upper = new Quaternionf();
		private final Vector3f corner = new Vector3f();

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
			this.upper.set(this.whole).mul(new Quaternionf().rotationYXZ(this.twist, this.bend, this.side));
			this.place(BODY, 0F, 0F, 0F, this.upper);
			this.turned[BODY].set(this.upper);
			this.place(HEAD, 0F, 0F, this.headZ, this.upper);
			this.turned[HEAD].rotationZYX(this.headTip, this.headTurn, this.nod).premul(this.upper);
			this.limb(RIGHT_ARM, this.rightArm, -1F, 5F, 2F, this.upper);
			this.limb(LEFT_ARM, this.leftArm, 1F, 5F, 2F, this.upper);
			this.limb(RIGHT_LEG, this.rightLeg, -1F, 1.9F, WAIST, this.whole);
			this.limb(LEFT_LEG, this.leftLeg, 1F, 1.9F, WAIST, this.whole);

			float lowest = Math.max(this.lowest(BODY, 4F, 0F, 12F, 2F), this.lowest(HEAD, 4F, -8F, 0F, 4F));
			lowest = Math.max(lowest, Math.max(this.lowest(RIGHT_LEG, 2F, 0F, 12F, 2F), this.lowest(LEFT_LEG, 2F, 0F, 12F, 2F)));
			for (Vector3f each : this.at) {
				each.add(this.x, GROUND - lowest - this.lift, this.z);
			}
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

	// --- timing ---

	private static float sin(float x) {
		return (float) Math.sin(x);
	}

	private static float mix(float a, float b, float amount) {
		return a + (b - a) * amount;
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

	private static void wave(float t, Body b) {
		float up = during(t, 0F, 0.4F, 2.1F, 2.55F);
		float swing = sin((t - 0.4F) * 2F * PI * 1.9F) * during(t, 0.3F, 0.55F, 1.95F, 2.2F);
		b.rightArm.set(2.85F * up, 0F, -up * (0.42F + 0.34F * swing));
		b.leftArm.out = 0.12F * up;
		b.side = up * (0.07F + 0.025F * swing);
		b.headTip = -0.13F * up + 0.04F * swing;
		b.leftLeg.out = 0.08F * up;
		b.rightLeg.out = 0.08F * up;
	}

	private static void clap(float t, Body b) {
		float up = during(t, 0F, 0.3F, 2.85F, 3.2F);
		// Falls shut and springs open again.
		float open = Math.abs(sin((t - 0.3F) * PI * 2.75F));
		b.rightArm.set(1.32F * up, up * (0.52F - 0.42F * open), 0F);
		b.leftArm.set(1.32F * up, up * (0.52F - 0.42F * open), 0F);
		b.bend = up * (0.05F - 0.05F * open);
		b.nod = up * (0.12F - 0.16F * open);
		b.headTip = up * 0.09F * sin(t * PI * 1.375F);
		b.rightLeg.out = 0.07F * up;
		b.leftLeg.out = 0.07F * up;
	}

	private static void dance(float t, Body b) {
		float s = sin(t * PI * 2F);
		float beat = Math.abs(sin(t * PI * 2F + PI / 2));
		b.x = 1.5F * s;
		b.lift = 0.9F * beat;
		b.rightLeg.out = 0.08F + 0.26F * Math.max(0F, s);
		b.leftLeg.out = 0.08F + 0.26F * Math.max(0F, -s);
		b.twist = 0.28F * s;
		b.side = 0.09F * s;
		b.rightArm.set(1.55F - 1.05F * s, 0.1F, -0.18F);
		b.leftArm.set(1.55F + 1.05F * s, 0.1F, -0.18F);
		b.headTurn = -0.22F * s;
		b.headTip = 0.12F * s;
		b.nod = 0.12F - 0.2F * beat;
	}

	private static void disco(float t, Body b) {
		// Points up, waits a moment, and points down across.
		float round = t % 1.9F;
		float down = during(round, 0.45F, 0.8F, 1.4F, 1.75F);
		float side = mix(1F, -1F, down);
		b.rightArm.set(mix(2.55F, 0.85F, down), mix(0F, 0.75F, down), mix(-0.72F, 0F, down));
		b.leftArm.set(-0.25F, 0F, mix(0.62F, 0.4F, down));
		b.x = -1.1F * side;
		b.twist = mix(0.22F, -0.35F, down);
		b.side = -0.09F * side;
		b.bend = 0.12F * down;
		b.headTurn = mix(0.4F, -0.15F, down);
		b.nod = mix(-0.3F, 0.3F, down);
		b.rightLeg.set(0.1F * down, 0F, mix(0.1F, 0.3F, down));
		b.leftLeg.set(0F, 0F, mix(0.34F, 0.12F, down));
		b.lift = 0.9F * (hop(round, 0.45F, 0.8F) + hop(round, 1.4F, 1.75F));
	}

	private static void split(float t, Body b) {
		float ready = during(t, 0F, 0.22F, 0.25F, 0.45F) + during(t, 3.2F, 3.35F, 3.4F, 3.6F) * 0.6F;
		float open = during(t, 0.36F, 0.74F, 3.42F, 3.8F);
		b.lift = 7.5F * hop(t, 0.24F, 0.76F) + 4.5F * hop(t, 3.4F, 3.95F);
		b.rightLeg.out = 1.44F * open;
		b.leftLeg.out = 1.44F * open;
		// Shakes a little after landing.
		float after = Math.max(0F, t - 0.76F);
		float shake = t > 0.76F ? sin(after * 21F) * (float) Math.exp(-after * 5F) : 0F;
		b.bend = 0.3F * ready + 0.1F * shake;
		b.nod = -0.12F * open + 0.2F * ready + 0.12F * shake;
		float up = during(t, 0.55F, 1F, 3F, 3.45F);
		float wiggle = sin(t * 9F) * during(t, 1F, 1.3F, 2.7F, 3F);
		b.rightArm.set(2.6F * up - 0.5F * ready, 0F, 0.35F * open * (1F - up) - up * (0.6F + 0.12F * wiggle));
		b.leftArm.set(2.6F * up - 0.5F * ready, 0F, 0.35F * open * (1F - up) - up * (0.6F - 0.12F * wiggle));
		b.side = 0.05F * wiggle;
		b.headTip = 0.08F * wiggle;
	}

	private static void peel(float t, Body b) {
		b.follow = 0.1F;
		float hold = during(t, 0F, 0.4F, 4.75F, 5.2F);
		float peeling = during(t, 0.15F, 0.5F, 2.3F, 2.6F);
		// Three strips, each one pulled down slowly and let go quickly.
		float strip = Math.max(0F, Math.min(2.999F, (t - 0.5F) / 0.6F)) % 1F;
		float pull = during(strip, 0F, 0.68F, 0.72F, 1F);
		int which = (int) Math.max(0F, Math.min(2F, (t - 0.5F) / 0.6F));
		float bite = during(t, 2.55F, 2.85F, 3F, 3.25F) + during(t, 3.55F, 3.85F, 4F, 4.25F);
		b.leftArm.set(hold * (1.12F + 0.98F * bite), hold * (0.46F + 0.27F * bite), 0F);
		float rub = during(t, 3.2F, 3.5F, 4.6F, 5F);
		float circle = t * 9F;
		b.rightArm.set(peeling * (1.62F - 0.78F * pull) + rub * (0.98F + 0.1F * sin(circle)), peeling * (0.62F - (0.25F + 0.14F * which) * pull) + rub * (0.72F + 0.12F * sin(circle + PI / 2)), 0.06F);
		b.nod = 0.42F * peeling + 0.1F * pull * peeling + 0.16F * bite;
		b.headTurn = -0.12F * hold * (1F - bite);
		float chew = during(t, 3.05F, 3.15F, 3.45F, 3.6F) + during(t, 4.05F, 4.15F, 4.7F, 4.95F);
		b.nod += chew * 0.07F * sin(t * 26F);
		b.headTip = chew * 0.08F * sin(t * 6F);
		b.bend = 0.05F * peeling + 0.06F * bite;
		b.rightLeg.out = 0.06F * hold;
		b.leftLeg.out = 0.06F * hold;
	}

	private static void facepalm(float t, Body b) {
		b.follow = 0F;
		float up = during(t, 0.1F, 0.45F, 2.65F, 3.1F);
		float hit = during(t, 0.34F, 0.5F, 2.6F, 3F);
		float shake = sin((t - 0.8F) * 6.2F) * during(t, 0.8F, 1.1F, 2.1F, 2.5F);
		b.rightArm.set(2.06F * up, 0.78F * up + 0.06F * shake, 0F);
		b.leftArm.set(0.06F * up, 0F, 0.05F * up);
		b.bend = 0.13F * hit;
		b.nod = -0.12F * during(t, 0F, 0.25F, 0.3F, 0.5F) + 0.3F * hit;
		b.headTurn = 0.12F * shake;
		b.twist = 0.04F * shake;
	}

	private static void cheer(float t, Body b) {
		float air = Math.abs(sin(t * PI * 1.45F));
		float s = sin(t * PI * 1.45F);
		b.lift = 4.2F * air;
		b.rightArm.set(2.62F + 0.26F * air, 0F, -0.42F + 0.2F * s);
		b.leftArm.set(2.62F + 0.26F * air, 0F, -0.42F - 0.2F * s);
		b.rightLeg.set(-0.16F * air, 0F, 0.05F + 0.15F * air);
		b.leftLeg.set(0.12F * air, 0F, 0.05F + 0.15F * air);
		b.bend = 0.07F * (1F - air) - 0.05F * air;
		b.nod = -0.22F * air;
		b.headTip = 0.09F * s;
		b.twist = 0.12F * s;
	}

	private static void bow(float t, Body b) {
		b.follow = 0.2F;
		float arms = during(t, 0F, 0.5F, 2F, 2.6F);
		float down = during(t, 0.2F, 0.95F, 1.65F, 2.4F);
		b.bend = 0.88F * down;
		b.nod = 0.3F * down;
		b.z = 2F * down;
		b.rightArm.set(1F * arms, 0.95F * arms, 0F);
		b.leftArm.set(-0.3F * arms, 0F, 0.42F * arms);
		b.rightLeg.forward = 0.14F * down;
		b.leftLeg.forward = -0.2F * down;
	}

	private static void point(float t, Body b) {
		float out = during(t, 0.12F, 0.36F, 1.9F, 2.35F);
		float back = during(t, 0F, 0.12F, 0.14F, 0.3F);
		// Pokes at it twice more.
		float poke = hop(t, 0.8F, 1.1F) + hop(t, 1.15F, 1.45F);
		b.twist = -0.42F * out + 0.25F * back + 0.12F * poke;
		b.rightArm.set(1.55F * out + 0.5F * back - 0.22F * poke, -0.38F * out, 0F);
		b.leftArm.set(-0.4F * out, 0F, 0.3F * out);
		b.bend = 0.1F * out - 0.05F * poke;
		b.rightLeg.forward = 0.34F * out;
		b.leftLeg.forward = -0.32F * out;
		b.headTurn = 0.4F * out;
		b.nod = 0.06F * out + 0.08F * poke;
	}

	private static void jacks(float t, Body b) {
		float open = 0.5F - 0.5F * (float) Math.cos(t * PI * 2F * 0.95F);
		b.lift = 2.8F * Math.abs(sin(t * PI * 2F * 0.95F));
		b.rightLeg.out = 0.02F + 0.46F * open;
		b.leftLeg.out = 0.02F + 0.46F * open;
		b.rightArm.out = 0.1F + 2.3F * open;
		b.leftArm.out = 0.1F + 2.3F * open;
		b.nod = -0.08F * open;
	}

	/** Right arm forward and out, left arm forward and out, turn, bend, head turn, side. */
	private static final float[][] ROBOT = {
		{1.57F, 0F, 0F, 0.08F, 0.3F, 0F, -0.45F, 0F},
		{1.57F, 0F, 1.57F, 0F, 0F, 0F, 0F, 0F},
		{0F, 0.08F, 1.57F, 0F, -0.3F, 0F, 0.45F, 0F},
		{0F, 1.45F, 0F, 1.45F, 0F, 0F, 0F, 0F},
		{2.6F, 0F, 0.5F, 0.1F, 0F, 0F, 0.4F, 0.14F},
		{0.5F, 0.1F, 2.6F, 0F, 0F, 0F, -0.4F, -0.14F},
		{0.7F, 0.1F, 0.7F, 0.1F, 0F, 0.5F, 0F, 0F},
		{0F, 0.08F, 0F, 0.08F, 0F, 0F, 0F, 0F}};

	private static void robot(float t, Body b) {
		b.follow = 0F;
		float step = 0.52F;
		int now = (int) (t / step);
		float in = t % step;
		// Jerks to the next pose and trembles as it stops.
		float moved = ease(in, 0F, 0.17F);
		float tremble = in > 0.15F ? 0.05F * sin((in - 0.15F) * 62F) * (float) Math.exp(-(in - 0.15F) * 16F) : 0F;
		float[] from = ROBOT[(now + ROBOT.length - 1) % ROBOT.length];
		float[] to = ROBOT[now % ROBOT.length];
		if (now == 0) {
			from = ROBOT[ROBOT.length - 1];
		}
		b.rightArm.set(mix(from[0], to[0], moved) + tremble, 0F, mix(from[1], to[1], moved));
		b.leftArm.set(mix(from[2], to[2], moved) + tremble, 0F, mix(from[3], to[3], moved));
		b.twist = mix(from[4], to[4], moved) + tremble * 0.5F;
		b.bend = mix(from[5], to[5], moved);
		b.headTurn = mix(from[6], to[6], moved) - tremble;
		b.side = mix(from[7], to[7], moved);
		// Shifts from one foot to the other.
		float foot = mix(now % 2 == 0 ? 1F : -1F, now % 2 == 0 ? -1F : 1F, moved);
		b.x = 0.6F * foot;
		b.rightLeg.out = 0.05F + 0.07F * Math.max(0F, foot);
		b.leftLeg.out = 0.05F + 0.07F * Math.max(0F, -foot);
	}

	private static void sleepy(float t, Body b) {
		b.follow = 0.3F * (1F - ease(t, 0F, 0.6F));
		// Nods off, wakes up with a start, nods off again and falls over.
		float first = ease(t, 0.3F, 1.5F) - ease(t, 1.6F, 1.75F);
		float second = ease(t, 2.1F, 3.1F);
		float x = Math.max(0F, Math.min(1F, (t - 3.1F) / 0.85F));
		float fallen = x * x * (0.4F + 0.6F * x);
		float after = Math.max(0F, t - 3.95F);
		float bounce = after > 0F ? Math.abs(sin(after * 9F)) * (float) Math.exp(-after * 6F) : 0F;
		float lying = ease(t, 3.3F, 3.95F);
		float breathe = sin(t * 1.7F);
		float awake = 1F - lying;
		float start = during(t, 1.6F, 1.72F, 1.85F, 2.1F);

		b.nod = awake * (0.6F * first + 0.65F * second - 0.15F * start) - 0.05F * lying;
		b.headTip = awake * 0.12F * (second - first) + 0.22F * ease(t, 4.8F, 5.8F) * lying;
		b.bend = awake * (0.13F * first + 0.16F * second + 0.015F * breathe) - 0.09F * bounce;
		b.side = awake * 0.05F * sin(t * 1.5F);
		b.fall = -PI / 2 * fallen + 0.1F * bounce;
		// The heels stay where they are, and the head rests on the ground with the back.
		b.z = 12F * sin(Math.min(PI / 2, -b.fall)) - 2F * lying;
		b.headZ = -2F * lying;
		b.rightArm.set(awake * 0.1F * (first + second) + 0.9F * during(t, 3.15F, 3.45F, 3.6F, 4F), 0F, 0.05F + 0.5F * lying);
		b.leftArm.set(awake * 0.1F * (first + second) + 0.9F * during(t, 3.15F, 3.45F, 3.6F, 4F), 0F, 0.05F + 0.62F * lying);
		b.rightLeg.out = 0.03F + 0.15F * lying;
		b.leftLeg.out = 0.03F + 0.12F * lying;
		// The belly goes up and down.
		b.bend += 0.02F * (breathe + 1F) * lying;
	}

	private static void flex(float t, Body b) {
		float round = t % 3.6F;
		float front = during(round, 1.6F, 1.95F, 3.1F, 3.5F);
		float up = 1F - front;
		float pump = sin(round * PI * 2F / 0.8F) * during(round, 0F, 0.2F, 1.4F, 1.6F);
		float tense = 0.02F * sin(t * 48F) * during(round, 2F, 2.15F, 2.9F, 3.1F);
		b.rightArm.set(0.92F * front + tense, 0.5F * front, up * (1.95F + 0.2F * pump) + 0.1F * front);
		b.leftArm.set(0.92F * front - tense, 0.5F * front, up * (1.95F - 0.2F * pump) + 0.1F * front);
		b.rightArm.y = b.leftArm.y = -0.8F * front;
		b.bend = -0.1F * up + 0.3F * front;
		b.twist = 0.16F * pump * up + tense;
		b.side = 0.07F * pump * up;
		b.headTurn = 0.42F * pump * up;
		b.nod = -0.05F * up - 0.12F * front + tense;
		b.rightLeg.out = 0.2F;
		b.leftLeg.out = 0.2F;
		b.rightLeg.forward = 0.12F * front;
		b.leftLeg.forward = -0.12F * front;
	}

	private static void noodle(float t, Body b) {
		float turns = t * 1.25F;
		float s = sin(turns * PI * 2F);
		// The arm that crosses the body goes in front of it, and behind it the next time.
		boolean even = ((int) turns & 1) == 0;
		float right = Math.max(0F, s);
		float left = Math.max(0F, -s);
		b.rightArm.set(cross(right, even), 0F, 0.12F - 0.72F * right + 0.78F * left);
		b.leftArm.set(cross(left, !even), 0F, 0.12F - 0.72F * left + 0.78F * right);
		b.x = -1.8F * s;
		b.side = 0.13F * s;
		b.twist = 0.1F * s;
		b.rightLeg.out = 0.1F + 0.13F * left;
		b.leftLeg.out = 0.1F + 0.13F * right;
		b.headTip = -0.08F * s;
		b.headTurn = 0.1F * s;
		b.lift = 0.5F * Math.abs(s);
	}

	private static float cross(float amount, boolean front) {
		// Out of the way first, then across.
		float away = amount * (2F - amount);
		return front ? 0.62F * away : -0.62F * away;
	}
}

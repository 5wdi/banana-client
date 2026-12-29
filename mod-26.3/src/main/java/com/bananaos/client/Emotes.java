package com.bananaos.client;

import com.bananaos.screen.EmoteWheelScreen;
import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Plays emotes on you and on others with Banana Client, and remembers which ones are on the wheel. */
public final class Emotes {
	public static final int WHEEL = 8;
	private static final List<Emote> FIRST_WHEEL = List.copyOf(Emote.ALL.subList(0, Math.min(WHEEL, Emote.ALL.size())));
	/** Written for an empty wheel, as nothing means the first emotes there are. */
	private static final String NONE = "-";
	/** What version 2.0.0 had, which didn't write down the emotes it knew. */
	private static final String FIRST_KNOWN = "take_the_l";
	/** How close somebody has to be to dance in step with you, and how far away you can join in. */
	private static final double TOGETHER = 24;
	private static final double JOIN = 8;
	/** Ticks between two times of telling you how to join in. */
	private static final int TELL = 30;
	/** Seconds to blend in and out. */
	private static final float BLEND = 0.2F;
	/** How far somebody may move in a tick before it counts as walking. */
	private static final double WALKING = 0.1;

	/** What one player is doing. */
	private static final class Play {
		@Nullable
		Emote emote;
		long started;
		/** Where in the dance it is counts from here. Before the start for somebody who joined in, so all of them are in step. */
		long since;
		/** When it was stopped, or 0. */
		long stopped;
		int number;
		/** The one before, which is still blending out. */
		@Nullable
		Emote before;
		long beforeStarted;
		long beforeSince;
		long beforeStopped;
		boolean here;

		/** @param partner somebody who does the same nearby, or null */
		void start(Emote emote, int number, @Nullable Play partner) {
			long now = Util.getNanos();
			this.before = this.emote;
			this.beforeStarted = this.started;
			this.beforeSince = this.since;
			this.beforeStopped = this.stopped == 0 ? now : this.stopped;
			this.emote = emote;
			this.number = number;
			this.started = now;
			this.since = partner == null ? now : partner.since;
			this.stopped = 0;
		}

		void stop() {
			if (this.stopped == 0) {
				this.stopped = Util.getNanos();
			}
		}

		boolean seen(long now) {
			return strength(this.emote, this.started, this.stopped, now) > 0F || now == this.started || strength(this.before, this.beforeStarted, this.beforeStopped, now) > 0F;
		}
	}

	/** Others who do or did an emote, for as long as they are around. */
	private static final Map<UUID, Play> OTHERS = new HashMap<>();
	/** Whoever is moving right now, by the number of the entity. Empty most of the time. */
	private static final Int2ObjectOpenHashMap<Play> MOVING = new Int2ObjectOpenHashMap<>();
	private static final Play YOU = new Play();
	private static final Emote.Body BODY = new Emote.Body();
	private static final Quaternionf TURN = new Quaternionf();
	private static final Matrix3f MATRIX = new Matrix3f();
	private static final Vector3f ANGLES = new Vector3f();

	private static String current = "";
	/** Starts out different every time, so others notice an emote after you were gone for a moment. */
	private static int number = (int) (System.currentTimeMillis() / 1000 % 1_000_000_000);
	private static int lastHurt;
	private static int tellIn;
	/** The view from before the emote, while it is still ours to give back. */
	@Nullable
	private static CameraType view;

	/** The emote shown on the next player that is drawn on the menu, or null. */
	@Nullable
	private static Emote previewing;
	private static float previewingAt;
	@Nullable
	private static AvatarRenderState previewState;
	@Nullable
	private static Emote previewEmote;
	private static float previewAt;

	private static boolean broken;
	private static String wheelText = "";
	private static String knownText = "";
	private static List<Emote> wheel = List.of();
	private static String keyText = "";
	private static int key = InputConstants.KEY_B;

	private Emotes() {
	}

	/** Id of the emote you are doing, or empty. */
	public static String current() {
		return current;
	}

	/** Goes up with every emote you start. */
	public static int number() {
		return number;
	}

	// --- your own emote ---

	/** Starts an emote, unless you are busy with something else. */
	public static void play(Emote emote) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || broken) {
			return;
		}
		if (busy(player)) {
			Compat.hint(Component.literal("You can't do an emote right now"));
			return;
		}
		boolean fresh = current.isEmpty();
		current = emote.id();
		number++;
		YOU.start(emote, number, partner(player, emote));
		MOVING.put(player.getId(), YOU);
		lastHurt = player.hurtTime;
		if (fresh) {
			showYourself();
		}
	}

	private static void stop() {
		if (!current.isEmpty()) {
			current = "";
			YOU.stop();
		}
	}

	/** Whether you are in the middle of something an emote doesn't go with. */
	private static boolean busy(Player player) {
		return player.isCrouching() || player.isPassenger() || player.isSwimming() || player.isVisuallySwimming() || player.isFallFlying() || player.isSleeping() || player.isDeadOrDying() || player.isSpectator();
	}

	/** Whether you want to do something else. */
	private static boolean interrupted(LocalPlayer player, float seconds) {
		Options options = Minecraft.getInstance().options;
		if (options.keyUp.isDown() || options.keyDown.isDown() || options.keyLeft.isDown() || options.keyRight.isDown() || options.keyJump.isDown() || options.keyShift.isDown()) {
			return true;
		}
		// The click on the wheel itself doesn't count.
		return player.hurtTime > lastHurt || seconds > BLEND && (options.keyAttack.isDown() || options.keyUse.isDown()) || busy(player) || seconds > 0.3F && walks(player);
	}

	private static boolean walks(Player player) {
		return player.position().distanceToSqr(player.xo, player.yo, player.zo) > WALKING * WALKING;
	}

	// --- the view ---

	/** Turns the camera around, so you see your own emote. */
	private static void showYourself() {
		Options options = Minecraft.getInstance().options;
		if (view == null && !FreeLook.active() && options.getCameraType() != CameraType.THIRD_PERSON_FRONT) {
			view = options.getCameraType();
			options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		}
	}

	private static void watchView() {
		if (view == null || FreeLook.active()) {
			// Free look puts the view back by itself, and after that it is our turn.
			return;
		}
		Options options = Minecraft.getInstance().options;
		if (options.getCameraType() != CameraType.THIRD_PERSON_FRONT) {
			// The player picked another one.
			view = null;
		} else if (current.isEmpty()) {
			options.setCameraType(view);
			view = null;
		}
	}

	// --- called by the game ---

	static void tick() {
		if (broken) {
			return;
		}
		try {
			update();
		} catch (RuntimeException e) {
			fail(e);
		}
	}

	private static void update() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer you = minecraft.player;
		if (you == null || minecraft.level == null) {
			return;
		}
		long now = Util.getNanos();
		if (!current.isEmpty()) {
			float seconds = seconds(YOU.started, now);
			if (interrupted(you, seconds) || YOU.emote == null || !YOU.emote.loops() && seconds >= YOU.emote.length()) {
				stop();
			}
		}
		lastHurt = you.hurtTime;
		watchView();

		tell(you);

		MOVING.clear();
		if (YOU.seen(now)) {
			MOVING.put(you.getId(), YOU);
		}
		for (Player player : minecraft.level.players()) {
			if (player != you) {
				follow(player, now);
			}
		}
		if (!OTHERS.isEmpty()) {
			OTHERS.values().removeIf(play -> !play.here);
			OTHERS.values().forEach(play -> play.here = false);
		}
	}

	// --- dancing together ---

	/** Whoever does the same emote around a player, and began first. Everybody sees the others in step that way. */
	@Nullable
	private static Play partner(Player player, Emote emote) {
		Play first = null;
		for (Player other : player.level().players()) {
			Play play = other == player ? null : Looks.isYou(other.getUUID()) ? YOU : OTHERS.get(other.getUUID());
			if (play != null && play.emote == emote && play.stopped == 0 && other.distanceToSqr(player) < TOGETHER * TOGETHER && (first == null || play.since - first.since < 0)) {
				first = play;
			}
		}
		return first;
	}

	/** The player you look at, when they are doing an emote. */
	@Nullable
	private static Player dancer(LocalPlayer you) {
		Vec3 eyes = you.getEyePosition();
		Vec3 end = eyes.add(you.getViewVector(1F).scale(JOIN));
		Player nearest = null;
		double distance = JOIN * JOIN;
		for (Player other : you.level().players()) {
			Play play = other == you ? null : OTHERS.get(other.getUUID());
			if (play == null || play.emote == null || play.stopped != 0 || other.isInvisible()) {
				continue;
			}
			// A bit bigger than they are, as arms and legs go everywhere.
			AABB box = other.getBoundingBox().inflate(0.5);
			Vec3 hit = box.contains(eyes) ? eyes : box.clip(eyes, end).orElse(null);
			if (hit != null && hit.distanceToSqr(eyes) < distance && you.hasLineOfSight(other)) {
				distance = hit.distanceToSqr(eyes);
				nearest = other;
			}
		}
		return nearest;
	}

	/** Says how to join in while you look at somebody who dances. */
	private static void tell(LocalPlayer you) {
		if (--tellIn > 0 || !current.isEmpty() || key() == 0) {
			return;
		}
		Player dancer = dancer(you);
		if (dancer != null) {
			tellIn = TELL;
			Compat.hint(Component.literal("Press " + Compat.key(key()).getDisplayName().getString() + " to dance with " + dancer.getName().getString()));
		}
	}

	/** Does what the player you look at does, in step with them. Returns false when there is nobody. */
	private static boolean join() {
		LocalPlayer you = Minecraft.getInstance().player;
		// Whoever dances already gets the wheel, to pick another one.
		Player dancer = you == null || !current.isEmpty() ? null : dancer(you);
		Play play = dancer == null ? null : OTHERS.get(dancer.getUUID());
		if (play == null || play.emote == null) {
			return false;
		}
		play(play.emote);
		return true;
	}

	/** Does what another player does. */
	private static void follow(Player player, long now) {
		Looks looks = Looks.of(player.getUUID());
		Play play = OTHERS.get(player.getUUID());
		Emote emote = looks == null || looks.emote().isEmpty() ? null : Emote.byId(looks.emote());
		if (play == null) {
			if (emote == null) {
				return;
			}
			play = new Play();
			OTHERS.put(player.getUUID(), play);
			play.start(emote, looks.emoteNumber(), partner(player, emote));
		} else if (emote == null) {
			play.stop();
		} else if (looks.emoteNumber() != play.number) {
			play.start(emote, looks.emoteNumber(), partner(player, emote));
		}
		// The last steps before it can still be on their way.
		if (play.stopped == 0 && (busy(player) || seconds(play.started, now) > 0.6F && walks(player))) {
			play.stop();
		}
		play.here = true;
		if (play.seen(now)) {
			MOVING.put(player.getId(), play);
		}
	}

	static void left() {
		current = "";
		YOU.emote = null;
		YOU.before = null;
		OTHERS.clear();
		MOVING.clear();
		previewState = null;
		if (view != null && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
			Minecraft.getInstance().options.setCameraType(view);
		}
		view = null;
	}

	/** A key went down while playing with no screen open. */
	static void pressed(int key) {
		// Ctrl and B belongs to the game's narrator.
		if (broken || key != key() || Minecraft.getInstance().hasControlDown()) {
			return;
		}
		// Also in the middle of an emote, to switch to another one. Moving stops it.
		if (!join()) {
			Compat.open(new EmoteWheelScreen());
		}
	}

	// --- moving the body ---

	private static float seconds(long since, long now) {
		return (now - since) / 1_000_000_000F;
	}

	/** How much of an emote is on the body, from 0 to 1. */
	private static float strength(@Nullable Emote emote, long started, long stopped, long now) {
		if (emote == null) {
			return 0F;
		}
		float at = seconds(started, now);
		float strength = Math.min(1F, at / BLEND);
		if (!emote.loops()) {
			strength = Math.min(strength, (emote.length() - at) / BLEND);
		}
		if (stopped != 0) {
			strength = Math.min(strength, 1F - seconds(stopped, now) / BLEND);
		}
		strength = Mth.clamp(strength, 0F, 1F);
		return strength * strength * (3F - 2F * strength);
	}

	/** Moves the player's body, after the game and the cat did. The game puts every part back before each time. */
	public static void pose(PlayerModel model, AvatarRenderState state) {
		if (broken || state != previewState && MOVING.isEmpty()) {
			return;
		}
		try {
			// Read before anything moves the head.
			float lookX = Mth.clamp(model.head.xRot, -1.2F, 1.2F);
			float lookY = Mth.clamp(model.head.yRot, -1.2F, 1.2F);
			if (state == previewState) {
				if (previewEmote != null) {
					apply(model, previewEmote, previewAt, 1F, lookX, lookY);
				}
				return;
			}
			Play play = MOVING.get(state.id);
			if (play != null && !state.isSpectator) {
				long now = Util.getNanos();
				apply(model, play.before, seconds(play.beforeSince, now), strength(play.before, play.beforeStarted, play.beforeStopped, now), lookX, lookY);
				apply(model, play.emote, seconds(play.since, now), strength(play.emote, play.started, play.stopped, now), lookX, lookY);
			}
		} catch (RuntimeException e) {
			fail(e);
		}
	}

	private static void apply(PlayerModel model, @Nullable Emote emote, float seconds, float amount, float lookX, float lookY) {
		if (emote == null || amount <= 0F) {
			return;
		}
		BODY.pose(emote, seconds, lookX, lookY);
		put(model.head, Emote.Body.HEAD, amount);
		put(model.body, Emote.Body.BODY, amount);
		put(model.rightArm, Emote.Body.RIGHT_ARM, amount);
		put(model.leftArm, Emote.Body.LEFT_ARM, amount);
		put(model.rightLeg, Emote.Body.RIGHT_LEG, amount);
		put(model.leftLeg, Emote.Body.LEFT_LEG, amount);
	}

	/** Takes a part some of the way. Sleeves and the like hang on the part, so they come along. */
	private static void put(ModelPart part, int which, float amount) {
		Vector3f at = BODY.at[which];
		part.setPos(Mth.lerp(amount, part.x, at.x), Mth.lerp(amount, part.y, at.y), Mth.lerp(amount, part.z, at.z));
		TURN.rotationZYX(part.zRot, part.yRot, part.xRot).slerp(BODY.turned[which], amount);
		MATRIX.rotation(TURN).getEulerAnglesZYX(ANGLES);
		part.setRotation(ANGLES.x, ANGLES.y, ANGLES.z);
	}

	private static void fail(RuntimeException e) {
		if (!broken) {
			left();
			broken = true;
			ClientSettings.LOGGER.error("Banana Client: emotes stopped working", e);
		}
	}

	// --- the player on the menu ---

	/**
	 * Draws a player who does an emote only in this picture. {@code draw} has to draw the player right away; what the game
	 * reads from the player meanwhile is marked by {@link #extracted}, and only that gets the emote.
	 */
	public static void preview(Emote emote, float seconds, Runnable draw) {
		previewing = emote;
		// Shows it over and over, with a moment in between.
		previewingAt = emote.loops() ? seconds : seconds % (emote.length() + 0.5F);
		try {
			draw.run();
		} finally {
			previewing = null;
		}
	}

	/** The game read everything it needs to draw a player. */
	public static void extracted(AvatarRenderState state) {
		if (previewing != null) {
			previewState = state;
			previewEmote = previewing.loops() || previewingAt < previewing.length() ? previewing : null;
			previewAt = previewingAt;
		} else if (previewState == state) {
			previewState = null;
		}
		if (moving(state)) {
			// Both hands are busy, so what they hold is out of sight.
			state.rightHandItemState.clear();
			state.leftHandItemState.clear();
		}
	}

	/** Whether this player is doing an emote right now, or still blending out of one. */
	private static boolean moving(AvatarRenderState state) {
		if (broken || state != previewState && MOVING.isEmpty()) {
			return false;
		}
		if (state == previewState) {
			return previewEmote != null;
		}
		Play play = MOVING.get(state.id);
		return play != null && !state.isSpectator && play.seen(Util.getNanos());
	}

	// --- the wheel and its key ---

	/** What is on the wheel, at most {@link #WHEEL}. Emotes that are newer than the saved wheel join it, but not the ones that were taken off. */
	public static List<Emote> wheel() {
		String text = ClientSettings.pick("emoteWheel");
		if (text.isEmpty()) {
			return FIRST_WHEEL;
		}
		String known = ClientSettings.pick("emotesKnown");
		if (!text.equals(wheelText) || !known.equals(knownText)) {
			wheelText = text;
			knownText = known;
			List<Emote> found = new ArrayList<>();
			for (String id : text.split(",")) {
				Emote emote = Emote.byId(id);
				if (emote != null && !found.contains(emote) && found.size() < WHEEL) {
					found.add(emote);
				}
			}
			List<String> old = List.of((known.isEmpty() ? FIRST_KNOWN : known).split(","));
			for (Emote emote : Emote.ALL) {
				if (!old.contains(emote.id()) && !found.contains(emote) && found.size() < WHEEL) {
					found.add(emote);
				}
			}
			wheel = List.copyOf(found);
		}
		return wheel;
	}

	/** Puts an emote on the wheel or takes it off. Returns false when there is no room left. */
	public static boolean star(Emote emote) {
		List<Emote> next = new ArrayList<>(wheel());
		if (!next.remove(emote)) {
			if (next.size() >= WHEEL) {
				return false;
			}
			next.add(emote);
		}
		ClientSettings.pick("emotesKnown", String.join(",", Emote.ALL.stream().map(Emote::id).toList()));
		ClientSettings.pick("emoteWheel", next.isEmpty() ? NONE : String.join(",", next.stream().map(Emote::id).toList()));
		return true;
	}

	/** The key that opens the wheel. */
	public static int key() {
		String text = ClientSettings.pick("emoteKey");
		if (!text.equals(keyText)) {
			keyText = text;
			key = InputConstants.KEY_B;
			if (!text.isEmpty()) {
				try {
					key = Math.max(0, InputConstants.getKey(text).getValue());
				} catch (IllegalArgumentException e) {
					// Not a key this version knows.
				}
			}
		}
		return key;
	}

	public static void key(int number) {
		ClientSettings.pick("emoteKey", Compat.key(number).getName());
	}
}

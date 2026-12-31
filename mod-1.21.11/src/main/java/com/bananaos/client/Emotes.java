package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Plays the emote of the owners, on you and on others with Banana Client. */
public final class Emotes {
	/** Seconds to blend in and out. */
	private static final float BLEND = 0.15F;
	/** How far somebody may move in a tick before it counts as walking. */
	private static final double WALKING = 0.1;
	/** Where the arms and legs are in a skin, and where their second layers are. */
	private static final int[][] SKIN = {{40, 16, 40, 32}, {32, 48, 48, 48}, {0, 16, 0, 32}, {16, 48, 0, 48}};

	/** What one player is doing. */
	private static final class Play {
		final Emote body = new Emote();
		long started;
		/** When it was stopped, or 0. */
		long stopped = 1;
		int number;
		boolean here;

		void start(int number) {
			this.number = number;
			this.started = Util.getNanos();
			this.stopped = 0;
		}

		void stop() {
			if (this.stopped == 0) {
				this.stopped = Util.getNanos();
			}
		}

		boolean goesOn() {
			return this.stopped == 0;
		}

		/** From 0 for just standing there to 1. */
		float strength(long now) {
			return this.started == 0 ? 0F : this.stopped == 0 ? Emote.ease(seconds(this.started, now), 0F, BLEND) : 1F - Emote.ease(seconds(this.stopped, now), 0F, BLEND);
		}

		boolean seen(long now) {
			return this.started != 0 && (this.stopped == 0 || this.strength(now) > 0F);
		}
	}

	private static final Map<UUID, Play> OTHERS = new HashMap<>();
	/** Whoever is moving right now, by the number of the entity. Empty most of the time. */
	private static final Int2ObjectOpenHashMap<Play> MOVING = new Int2ObjectOpenHashMap<>();
	private static final Play YOU = new Play();
	private static final Vector3f ANGLES = new Vector3f();

	/** Starts out different every time, so others notice an emote after you were gone for a moment. */
	private static int number = (int) (System.currentTimeMillis() / 1000 % 1_000_000_000);
	private static int lastHurt;
	/** The view from before the emote, while it is still ours to give back. */
	private static CameraType view;
	private static boolean broken;

	private Emotes() {
	}

	private static float seconds(long from, long now) {
		return (now - from) / 1_000_000_000F;
	}

	/** Id of the emote you are doing, or empty. */
	static String current() {
		return YOU.goesOn() ? Emote.TAKE_THE_L : "";
	}

	/** Goes up with every emote you start. */
	static int number() {
		return number;
	}

	// --- your own ---

	/** Its key was pressed. */
	static void pressed() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || broken) {
			return;
		}
		if (YOU.goesOn()) {
			YOU.stop();
			return;
		}
		if (busy(player)) {
			Compat.hint(Component.literal("You can't do an emote right now"));
			return;
		}
		YOU.start(++number);
		MOVING.put(player.getId(), YOU);
		lastHurt = player.hurtTime;
		Options options = Minecraft.getInstance().options;
		if (Modules.EMOTE_CAMERA.chosen() == 1 && view == null && !FreeLook.active() && options.getCameraType() != CameraType.THIRD_PERSON_FRONT) {
			view = options.getCameraType();
			options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		}
	}

	/** Whether a player is in the middle of something an emote doesn't go with. */
	private static boolean busy(Player player) {
		return player.isCrouching() || player.isPassenger() || player.isSwimming() || player.isVisuallySwimming() || player.isFallFlying() || player.isSleeping() || player.isDeadOrDying() || player.isSpectator();
	}

	/** Whether you want to do something else. */
	private static boolean interrupted(LocalPlayer player, float seconds) {
		Options options = Minecraft.getInstance().options;
		if (options.keyUp.isDown() || options.keyDown.isDown() || options.keyLeft.isDown() || options.keyRight.isDown() || options.keyJump.isDown() || options.keyShift.isDown()) {
			return true;
		}
		return player.hurtTime > lastHurt || options.keyAttack.isDown() || options.keyUse.isDown() || busy(player) || seconds > 0.3F && walks(player);
	}

	private static boolean walks(Player player) {
		return player.position().distanceToSqr(player.xo, player.yo, player.zo) > WALKING * WALKING;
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
		} else if (!YOU.goesOn()) {
			options.setCameraType(view);
			view = null;
		}
	}

	// --- called by the game ---

	static void tick(LocalPlayer you) {
		if (broken) {
			return;
		}
		try {
			long now = Util.getNanos();
			if (YOU.goesOn() && (interrupted(you, seconds(YOU.started, now)) || !Modules.TAKE_THE_L.isOn())) {
				YOU.stop();
			}
			lastHurt = you.hurtTime;
			watchView();
			MOVING.clear();
			if (YOU.seen(now)) {
				MOVING.put(you.getId(), YOU);
			}
			for (Player player : you.level().players()) {
				if (player != you) {
					follow(player, now);
				}
			}
			if (!OTHERS.isEmpty()) {
				OTHERS.values().removeIf(play -> !play.here);
				OTHERS.values().forEach(play -> play.here = false);
			}
		} catch (RuntimeException e) {
			fail(e);
		}
	}

	/** Does what another player does. */
	private static void follow(Player player, long now) {
		Looks looks = Online.looks(player.getUUID());
		Play play = OTHERS.get(player.getUUID());
		boolean emotes = looks != null && looks.rank() == Rank.OWNER && looks.emote().equals(Emote.TAKE_THE_L);
		if (play == null) {
			if (!emotes) {
				return;
			}
			play = new Play();
			OTHERS.put(player.getUUID(), play);
			play.start(looks.emoteNumber());
		} else if (!emotes) {
			play.stop();
		} else if (looks.emoteNumber() != play.number) {
			play.start(looks.emoteNumber());
		}
		// The last steps before it can still be on their way.
		if (play.goesOn() && (busy(player) || seconds(play.started, now) > 0.6F && walks(player))) {
			play.stop();
		}
		play.here = true;
		if (play.seen(now)) {
			MOVING.put(player.getId(), play);
		}
	}

	static void left() {
		YOU.started = 0;
		YOU.stopped = 1;
		view = null;
		OTHERS.clear();
		MOVING.clear();
	}

	private static void fail(RuntimeException e) {
		broken = true;
		MOVING.clear();
		ClientSettings.LOGGER.error("Banana Client: emotes are off until the next start", e);
	}

	/** Both hands are busy, and armor has no elbows and knees, so all of that is out of sight for a moment. */
	public static void extracted(AvatarRenderState state) {
		if (MOVING.isEmpty() || !MOVING.containsKey(state.id)) {
			return;
		}
		Compat.emptyHands(state);
		state.headEquipment = ItemStack.EMPTY;
		state.chestEquipment = ItemStack.EMPTY;
		state.legsEquipment = ItemStack.EMPTY;
		state.feetEquipment = ItemStack.EMPTY;
	}

	/** Moves the head and the body, and hides the stiff arms and legs. {@link #submit} draws better ones. */
	public static void pose(PlayerModel model, AvatarRenderState state) {
		Play play = broken || MOVING.isEmpty() ? null : MOVING.get(state.id);
		if (play == null || state.isSpectator) {
			return;
		}
		long now = Util.getNanos();
		float seconds = seconds(play.started, play.stopped == 0 ? now : play.stopped) + (play.stopped == 0 ? 0F : seconds(play.stopped, now));
		float lookX = Mth.clamp(model.head.xRot, -1.2F, 1.2F);
		float lookY = Mth.clamp(model.head.yRot, -1.2F, 1.2F);
		play.body.pose(seconds, play.strength(now), lookX, lookY);
		put(model.head, play.body.headAt, play.body.head);
		put(model.body, play.body.bodyAt, play.body.body);
		model.rightArm.visible = false;
		model.leftArm.visible = false;
		model.rightLeg.visible = false;
		model.leftLeg.visible = false;
	}

	private static void put(ModelPart part, Vector3f at, Quaternionf turned) {
		turned.getEulerAnglesZYX(ANGLES);
		part.setPos(at.x, at.y, at.z);
		part.setRotation(ANGLES.x, ANGLES.y, ANGLES.z);
	}

	/** Draws the arms and legs with elbows and knees, from the player's own skin. */
	static void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
		Play play = broken || MOVING.isEmpty() ? null : MOVING.get(state.id);
		if (play == null || state.isSpectator || state.skin == null) {
			return;
		}
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0F);
		float arm = state.skin.model() == PlayerModelType.SLIM ? 3F : 4F;
		boolean[] shown = {state.showRightSleeve, state.showLeftSleeve, state.showRightPants, state.showLeftPants};
		Emote body = play.body;
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(state.skin.body().texturePath()), (at, buffer) -> {
			for (int i = 0; i < 4; i++) {
				boolean leg = i >= Emote.RIGHT_LEG;
				float wide = leg ? 4F : arm;
				Emote.Box.draw(at, buffer, body.limbs[i], SKIN[i][0], SKIN[i][1], wide, leg ? 0F : 2F, 0F, light, overlay);
				if (shown[i]) {
					Emote.Box.draw(at, buffer, body.limbs[i], SKIN[i][2], SKIN[i][3], wide, leg ? 0F : 2F, 0.25F, light, overlay);
				}
			}
		});
	}
}

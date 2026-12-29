package com.bananaos.client;

import com.bananaos.BananaOs;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.Mth;

/** Looks around yourself while you keep walking the same way. */
public final class FreeLook {
	private static boolean on;
	private static float yaw;
	private static float pitch;
	private static CameraType before = CameraType.FIRST_PERSON;

	private FreeLook() {
	}

	/** Its key went down or up. */
	static void key(boolean down) {
		boolean toggles = Modules.FREE_LOOK_KEY.chosen() == 1;
		if (toggles && !down) {
			return;
		}
		if (down && !(toggles && on)) {
			start();
		} else {
			stop();
		}
	}

	private static void start() {
		Minecraft minecraft = Minecraft.getInstance();
		if (on || !Modules.FREE_LOOK.isOn() || minecraft.player == null) {
			return;
		}
		if (forbidden(minecraft.getCurrentServer())) {
			Compat.hint(BananaOs.text("client.freelook.forbidden"));
			return;
		}
		before = minecraft.options.getCameraType();
		yaw = minecraft.player.getViewYRot(1F);
		pitch = minecraft.player.getViewXRot(1F);
		on = true;
		minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
	}

	private static void stop() {
		if (!on) {
			return;
		}
		on = false;
		// Unless the player picked another view meanwhile.
		if (Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
			Minecraft.getInstance().options.setCameraType(before);
		}
	}

	/** Hypixel's rules don't allow it, so it stays off there and nobody gets banned for it. */
	static boolean forbidden(ServerData server) {
		return server != null && server.ip != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel.");
	}

	static void tick() {
		if (on && (Minecraft.getInstance().player == null || !Modules.FREE_LOOK.isOn())) {
			stop();
		}
	}

	public static boolean active() {
		return on;
	}

	/** Returns whether the mouse moved the view, and not the player. */
	public static boolean turn(double x, double y) {
		if (!on) {
			return false;
		}
		// As much as the game turns a player.
		yaw += (float) x * 0.15F;
		pitch = Mth.clamp(pitch + (float) y * 0.15F, -90F, 90F);
		return true;
	}

	public static float yaw(float normal) {
		return on ? yaw : normal;
	}

	public static float pitch(float normal) {
		return on ? pitch : normal;
	}
}

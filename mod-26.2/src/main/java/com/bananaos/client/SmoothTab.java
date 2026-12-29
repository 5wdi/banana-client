package com.bananaos.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fStack;

/** Lets the player list slide in from above the screen, and back out when the key is let go. */
public final class SmoothTab {
	private static final float MILLIS = 180F;
	/** After this long without being asked, the game wasn't showing its HUD at all. */
	private static final float FORGET = 250F;

	/** 0 when it is gone and 1 when it is all the way down. */
	private static float progress;
	private static long last;
	/** Where the list ends, as it was drawn the last time; 0 when that isn't known. */
	private static int bottom;
	private static int measuring;

	private SmoothTab() {
	}

	/** Whether the list is drawn this frame. Asked once a frame, with whether the key is held. */
	public static boolean shown(boolean held) {
		long now = Util.getNanos();
		float passed = (now - last) / 1_000_000F;
		last = now;
		if (!Modules.SMOOTH_TAB.isOn()) {
			progress = held ? 1F : 0F;
			return held;
		}
		if (passed > FORGET) {
			progress = 0F;
			bottom = 0;
		} else {
			progress = Math.max(0F, Math.min(1F, progress + (held ? passed : -passed) / MILLIS));
		}
		return held || progress > 0F;
	}

	/** Draws the list the way the game does, as far down as it is by now. */
	public static void draw(GuiGraphicsExtractor graphics, Runnable game) {
		measuring = 0;
		if (progress >= 1F) {
			game.run();
			bottom = measuring;
			return;
		}
		Matrix3x2fStack pose = graphics.pose();
		// The list may have been moved or made bigger, but it always comes from above the screen.
		float far = (bottom > 0 ? bottom : graphics.guiHeight()) + Math.max(0F, pose.m21() / Math.max(0.1F, pose.m11()));
		float left = 1F - progress;
		pose.pushMatrix();
		try {
			pose.translate(0F, -far * left * left * left);
			game.run();
		} finally {
			pose.popMatrix();
		}
		bottom = measuring;
	}

	/** Called for every background of the list. */
	public static int measure(int y) {
		measuring = Math.max(measuring, y);
		return y;
	}
}

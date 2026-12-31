package com.bananaos.client;

import com.bananaos.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fStack;

/** Lets the player list roll in from the top like a blind, or slide in, and go away the same way when the key is let go. */
public final class SmoothTab {
	private static final float[] MILLIS = {430F, 280F, 170F};
	/** After this long without being asked, the game wasn't showing its HUD at all. */
	private static final float FORGET = 250F;
	private static final int ROLLS = 0;
	/** Further than any list goes to the sides. */
	private static final int WIDE = 4000;
	/** How thick the roll is while most of the list is still on it. */
	private static final float THICK = 9F;

	/** 0 when it is gone and 1 when it is all the way down. */
	private static float progress;
	private static long last;
	/** Where the list ends, as it was drawn the last time; 0 when that isn't known. */
	private static int bottom;
	private static int left;
	private static int right;
	private static int measuring;
	private static int measuringLeft;
	private static int measuringRight;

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
			// Going away is always a bit quicker, as nobody wants to wait for that.
			float takes = MILLIS[Modules.TAB_SPEED.chosen()] * (held ? 1F : 0.75F);
			progress = Math.max(0F, Math.min(1F, progress + (held ? passed : -passed) / takes));
		}
		return held || progress > 0F;
	}

	/** Slow at both ends and quick in between, a bit softer at the end. */
	private static float eased(float t) {
		float in = t * t * (3F - 2F * t);
		float out = 1F - (1F - t) * (1F - t) * (1F - t);
		return in + (out - in) * 0.6F;
	}

	/** Draws the list the way the game does, as far down as it is by now. */
	public static void draw(GuiGraphicsExtractor graphics, Runnable game) {
		float size = Modules.TAB_SIZE.get() / 100F;
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		try {
			if (size != 1F) {
				// It stays in the middle at the top.
				pose.translate(graphics.guiWidth() / 2F, 0F);
				pose.scale(size, size);
				pose.translate(-graphics.guiWidth() / 2F, 0F);
			}
			drawSized(graphics, game);
		} finally {
			pose.popMatrix();
		}
	}

	private static void drawSized(GuiGraphicsExtractor graphics, Runnable game) {
		measuring = 0;
		measuringLeft = WIDE;
		measuringRight = 0;
		if (progress >= 1F) {
			game.run();
		} else if (Modules.TAB_MOTION.chosen() == ROLLS && bottom > 0) {
			roll(graphics, game, eased(progress));
		} else {
			// Also for the very first moment, when nobody knows yet how long the list is.
			slide(graphics, game);
		}
		bottom = measuring;
		left = measuringLeft;
		right = measuringRight;
	}

	private static void slide(GuiGraphicsExtractor graphics, Runnable game) {
		Matrix3x2fStack pose = graphics.pose();
		// The list may have been moved or made bigger, but it always comes from above the screen.
		float far = (bottom > 0 ? bottom : graphics.guiHeight()) + Math.max(0F, pose.m21() / Math.max(0.1F, pose.m11()));
		float missing = 1F - progress;
		pose.pushMatrix();
		try {
			pose.translate(0F, -far * missing * missing * missing);
			game.run();
		} finally {
			pose.popMatrix();
		}
	}

	/** Shows the part that is unrolled already, and below it the roll with the rest. */
	private static void roll(GuiGraphicsExtractor graphics, Runnable game, float shown) {
		// A bit more than the list, so the roll is off its end when it is done.
		float down = (bottom + 2) * shown;
		int end = Math.round(down);
		Matrix3x2fStack pose = graphics.pose();
		// The whole screen above that line. The list may have been moved or made bigger, so the edges of the screen are elsewhere for it.
		float sizeX = Math.max(0.1F, pose.m00());
		float sizeY = Math.max(0.1F, pose.m11());
		int screenLeft = (int) Math.ceil(-pose.m20() / sizeX);
		int screenTop = (int) Math.ceil(-pose.m21() / sizeY);
		int screenRight = (int) Math.floor((graphics.guiWidth() - pose.m20()) / sizeX);
		int screenBottom = (int) Math.floor((graphics.guiHeight() - pose.m21()) / sizeY);
		graphics.enableScissor(screenLeft, screenTop, screenRight, Math.max(screenTop, Math.min(end, screenBottom)));
		pose.pushMatrix();
		try {
			// It is pulled down a little along with the roll.
			pose.translate(0F, -(1F - shown) * 7F);
			game.run();
		} finally {
			pose.popMatrix();
			graphics.disableScissor();
		}
		if (right <= left) {
			return;
		}
		// The more is off the roll, the thinner it is. At the very end it is gone.
		float thick = (2F + THICK * (float) Math.sqrt(1F - shown)) * Math.min(1F, (1F - shown) * 14F);
		int lines = Math.max(1, Math.round(thick));
		float seen = Math.min(1F, (1F - shown) * 20F);
		int from = left - 1;
		int to = right + 1;
		for (int i = 0; i < 5; i++) {
			// Its shadow on what is behind it.
			graphics.fill(from, end + lines + i, to, end + lines + i + 1, Ui.alpha(0x000000, 0.22F * seen * (1F - i / 5F)));
		}
		for (int i = 0; i < lines; i++) {
			// Round, with the light from above.
			float round = (float) Math.sin(Math.PI * (i + 0.5F) / lines);
			float lit = Math.max(0F, (float) Math.sin(Math.PI * (i + 0.5F) / lines * 1.35F));
			int color = Ui.mix(0xFF17171B, Ui.mix(0xFF6B6B75, HudRenderer.YELLOW, 0.22F), 0.25F * round + 0.65F * lit * lit);
			graphics.fill(from, end + i, to, end + i + 1, Ui.fade(color, 0.94F * seen));
		}
	}

	/** Called for every background of the list. */
	public static int measure(int y) {
		measuring = Math.max(measuring, y);
		return y;
	}

	public static int measureLeft(int x) {
		measuringLeft = Math.min(measuringLeft, x);
		return x;
	}

	public static int measureRight(int x) {
		measuringRight = Math.max(measuringRight, x);
		return x;
	}
}

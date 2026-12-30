package com.bananaos.client;

import com.bananaos.Ui;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/** Small messages that slide in from the top right, in the world and over every screen. */
public final class Toasts {
	public enum Sound {
		NONE, SOFT, BIG
	}

	private static final int MOST_SHOWN = 3;
	private static final int MOST_WAITING = 6;
	private static final float TIME = 5000;
	private static final float IN = 280;
	private static final float OUT = 220;
	private static final float WIDTH = 300;
	private static final float EDGE = 12;
	private static final float GAP = 8;
	private static final float LINE = 16;
	private static final int MOST_LINES = 3;

	private static final class Toast {
		private final String symbol;
		private final String title;
		private final String text;
		private final Sound sound;
		private Component shownTitle = Component.empty();
		private List<Component> lines = List.of();
		private final Anim y = new Anim();
		private float age;

		Toast(String symbol, String title, String text, Sound sound) {
			this.symbol = symbol;
			this.title = title;
			this.text = text;
			this.sound = sound;
		}

		/** Only when it is drawn for the first time, as the fonts may still be loading before. */
		void measure() {
			this.shownTitle = Ui.fit(Ui.Type.STRONG, Component.literal(title), WIDTH - 72);
			this.lines = text.isEmpty() ? List.of() : wrap(Ui.Type.CAPTION, text, WIDTH - 72, MOST_LINES);
		}

		float height() {
			return Math.max(54, 36 + this.lines.size() * LINE);
		}
	}

	private static final List<Toast> SHOWN = new ArrayList<>();
	private static final ArrayDeque<Toast> WAITING = new ArrayDeque<>();
	private static long lastFrame;
	private static boolean broken;

	private Toasts() {
	}

	/**
	 * Shows a message for five seconds. Only call it on the game's thread, with text that is safe to show.
	 *
	 * @param text more about it, or empty
	 */
	public static void show(String symbol, String title, String text, Sound sound) {
		if (broken || Settings.MESSAGES.chosen() == 0) {
			return;
		}
		for (Toast each : SHOWN) {
			if (each.title.equals(title) && each.text.equals(text)) {
				// Stays a bit longer instead of being there twice.
				each.age = Math.min(each.age, IN);
				return;
			}
		}
		if (WAITING.size() >= MOST_WAITING || WAITING.stream().anyMatch(each -> each.title.equals(title) && each.text.equals(text))) {
			return;
		}
		WAITING.add(new Toast(symbol, title, text, sound));
	}

	private static void play(Sound sound) {
		if (Settings.MESSAGES.chosen() != 2) {
			return;
		}
		if (sound == Sound.SOFT) {
			play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.35F);
		} else if (sound == Sound.BIG) {
			play(SoundEvents.PLAYER_LEVELUP, 1F, 0.3F);
		}
	}

	private static void play(SoundEvent sound, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	/** Whether there is anything to draw. */
	public static boolean showing() {
		return !broken && (!SHOWN.isEmpty() || !WAITING.isEmpty());
	}

	/** Draws them over everything else. Call between {@link Ui#begin} and {@link Ui#end}. */
	public static void draw() {
		if (!showing() || Compat.screen() == null && Compat.hudHidden()) {
			// With F1 they wait.
			lastFrame = 0;
			return;
		}
		try {
			long now = Util.getMillis();
			// By frames, so one can't run out while the game is stuck loading.
			float passed = lastFrame == 0 ? 0 : Math.min(100, now - lastFrame);
			lastFrame = now;
			while (SHOWN.size() < MOST_SHOWN && !WAITING.isEmpty()) {
				Toast next = WAITING.poll();
				next.measure();
				play(next.sound);
				SHOWN.add(next);
			}
			float y = EDGE;
			for (Toast toast : SHOWN) {
				toast.age += passed;
				float there = Ui.easeOut(toast.age / IN) * (1F - Ui.easeOut((toast.age - TIME) / OUT));
				drawOne(toast, toast.y.to(y, 90F), there);
				y += toast.height() + GAP;
			}
			SHOWN.removeIf(toast -> toast.age >= TIME + OUT);
			if (SHOWN.isEmpty()) {
				lastFrame = 0;
			}
		} catch (RuntimeException e) {
			broken = true;
			SHOWN.clear();
			WAITING.clear();
			ClientSettings.LOGGER.error("Banana Client: the small messages stopped working", e);
		} finally {
			Ui.opacity(1F);
		}
	}

	private static void drawOne(Toast toast, float y, float there) {
		boolean light = ClientSettings.light;
		float w = Math.min(WIDTH, Ui.width() - 2 * EDGE);
		float h = toast.height();
		float x = Ui.width() - EDGE - w + (1F - there) * (w + EDGE);
		Ui.opacity(there);
		Ui.glow(x, y + 4, w, h, 14, 16, 0x60000000);
		Ui.glow(x, y, w, h, 14, 18, Ui.alpha(HudRenderer.YELLOW, 0.2F));
		Ui.card(x, y, w, h, 14, light ? 0xFAFFFFFF : 0xF5141417, Ui.alpha(HudRenderer.YELLOW, 0.55F));
		Ui.gradient(x + 10, y + (h - 34) / 2, 34, 34, 10, HudRenderer.YELLOW, HudRenderer.ORANGE);
		Ui.symbol(toast.symbol, x + 17, y + (h - 20) / 2, 20, 0xFF2B2410);
		float textY = y + (h - 18 - toast.lines.size() * LINE) / 2 + 9;
		Ui.text(Ui.Type.STRONG, toast.shownTitle, x + 56, textY, light ? 0xFF2B2410 : 0xFFFFFFFF);
		for (int i = 0; i < toast.lines.size(); i++) {
			Ui.text(Ui.Type.CAPTION, toast.lines.get(i), x + 56, textY + 18 + i * LINE, light ? 0xFF85795A : 0xFFB4B4BA);
		}
	}

	/** Breaks a text into lines. What doesn't fit on the last one ends with dots. */
	public static List<Component> wrap(Ui.Type type, String text, float width, int most) {
		List<Component> lines = new ArrayList<>();
		String line = "";
		String[] words = text.split(" ");
		for (int i = 0; i < words.length; i++) {
			String longer = line.isEmpty() ? words[i] : line + " " + words[i];
			if (line.isEmpty() || Ui.textWidth(type, Component.literal(longer)) <= width) {
				line = longer;
			} else if (lines.size() + 1 >= most) {
				line = line + " " + String.join(" ", List.of(words).subList(i, words.length));
				break;
			} else {
				lines.add(Ui.fit(type, Component.literal(line), width));
				line = words[i];
			}
		}
		lines.add(Ui.fit(type, Component.literal(line), width));
		return List.copyOf(lines);
	}
}

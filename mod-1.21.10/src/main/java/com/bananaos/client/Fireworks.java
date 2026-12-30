package com.bananaos.client;

import com.bananaos.Ui;
import java.time.Duration;
import java.time.LocalDateTime;
import net.minecraft.network.chat.Component;

/** The New Year theme: fireworks behind the menu, and the time that is left. */
public final class Fireworks {
	private static final int ROCKETS = 7;
	private static final int[] COLORS = {0xFFFFD66B, 0xFFFF6FA5, 0xFF7FD4FF, 0xFFB78CFF, 0xFF8CF5A2, 0xFFFF9A5A, 0xFFFFFFFF};
	private static final float RISE = 0.3F;

	private static String text = "";
	private static Component shown = Component.empty();

	private Fireworks() {
	}

	/** Always the same number between 0 and 1 for the same two. */
	private static float random(int a, int b) {
		int mixed = a * 374_761_393 + b * 668_265_263;
		mixed = (mixed ^ mixed >>> 13) * 1_274_126_177;
		return ((mixed ^ mixed >>> 16) & 0xFFFFFF) / (float) 0x1000000;
	}

	/** Draws them over an area as wide and high as the screen. */
	public static void draw(long now, float w, float h, float strength) {
		for (int i = 0; i < ROCKETS; i++) {
			float takes = 2700 + 1500 * random(i, 1);
			double along = (now % 100_000_000L + 100_000 * random(i, 2)) / takes;
			rocket(i, (int) along, (float) (along - Math.floor(along)), takes / 1000F, w, h, strength);
		}
	}

	private static void rocket(int which, int turn, float t, float takes, float w, float h, float strength) {
		int seed = which * 7919 + turn;
		// Mostly beside the window, where more of them can be seen.
		float place = random(seed, 3);
		float x = w * (which % 3 == 0 ? 0.05F + 0.9F * place : which % 3 == 1 ? 0.02F + 0.18F * place : 0.8F + 0.18F * place);
		float y = h * (0.1F + 0.36F * random(seed, 4));
		int first = COLORS[(int) (random(seed, 5) * COLORS.length)];
		int second = COLORS[(int) (random(seed, 6) * COLORS.length)];
		if (t < RISE) {
			// On its way up, with a short tail.
			float[] tail = new float[10 * 4];
			for (int i = 0; i < 10; i++) {
				float before = Math.max(0F, t / RISE - i * 0.022F);
				float up = 1F - (1F - before) * (1F - before);
				put(tail, i, x + (float) Math.sin(before * 9 + which) * 3, h + 10 - (h + 10 - y) * up, i == 0 ? 5F : 4F - i * 0.3F, (1F - i / 10F) * 0.8F);
			}
			Ui.lights(tail, Ui.alpha(0xFFE9B0, strength));
			return;
		}
		float s = (t - RISE) / (1F - RISE);
		float seconds = s * takes * (1F - RISE);
		if (seconds < 0.35F) {
			float flash = 1F - seconds / 0.35F;
			Ui.lights(new float[] {x, y, 90 + 60 * (1F - flash), 0.55F * flash * flash}, Ui.alpha(first, strength));
		}
		int kind = (int) (random(seed, 7) * 4);
		int count = kind == 1 ? 30 : 44;
		float reach = h * (0.13F + 0.09F * random(seed, 8));
		float drag = kind == 2 ? 1.7F : 2.5F;
		float fall = kind == 2 ? h * 0.1F : h * 0.055F;
		int trail = kind == 2 ? 6 : 4;
		float[] one = new float[(count + 1) / 2 * trail * 4];
		float[] two = new float[count / 2 * trail * 4];
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2 * (i + random(seed, 9)) / count * (kind == 0 ? 2.4 : 1);
			// Seen from the side a ball of sparks is fuller in the middle.
			float speed = kind == 1 ? 1F : 0.45F + 0.55F * (float) Math.sqrt(random(seed + i, 10));
			if (kind == 3) {
				// A heart.
				double a = Math.PI * 2 * i / count;
				double hx = 16 * Math.pow(Math.sin(a), 3);
				double hy = -(13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a));
				angle = Math.atan2(hy, hx);
				speed = (float) Math.hypot(hx, hy) / 17F;
			}
			float dx = (float) Math.cos(angle) * speed * reach;
			float dy = (float) Math.sin(angle) * speed * reach;
			float blink = s > 0.55F ? 0.5F + 0.5F * (float) Math.sin(seconds * 34 + i * 2.7) : 1F;
			float left = (1F - s) * (1F - 0.45F * s) * blink;
			float[] to = i % 2 == 0 ? one : two;
			for (int k = 0; k < trail; k++) {
				float time = Math.max(0F, seconds - k * 0.045F);
				float gone = 1F - (float) Math.exp(-drag * time);
				put(to, i / 2 * trail + k, x + dx * gone, y + dy * gone + fall * time * time * 0.5F, 3.6F - k * 0.4F, left * (1F - k / (float) trail) * (k == 0 ? 1F : 0.55F));
			}
		}
		Ui.lights(one, Ui.alpha(first, strength));
		Ui.lights(two, Ui.alpha(second, strength));
	}

	private static void put(float[] to, int at, float x, float y, float size, float strength) {
		to[at * 4] = x;
		to[at * 4 + 1] = y;
		to[at * 4 + 2] = Math.max(1F, size);
		to[at * 4 + 3] = strength;
	}

	/** How long it is until the new year, or a wish in its first days. */
	public static Component greeting(LocalDateTime now) {
		String next;
		if (now.getMonthValue() == 1 && now.getDayOfMonth() <= 7) {
			next = "Happy New Year " + now.getYear() + "!";
		} else {
			long left = Math.max(0, Duration.between(now, LocalDateTime.of(now.getYear() + 1, 1, 1, 0, 0)).toSeconds());
			long days = left / 86_400;
			String clock = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", left / 3600 % 24, left / 60 % 60, left % 60);
			next = now.getYear() + 1 + " in " + (days == 0 ? "" : days == 1 ? "1 day " : days + " days ") + clock;
		}
		if (!next.equals(text)) {
			text = next;
			shown = Component.literal(next);
		}
		return shown;
	}
}

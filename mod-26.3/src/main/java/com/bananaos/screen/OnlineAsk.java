package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.HudRenderer;
import com.bananaos.client.Online;
import com.bananaos.client.Toasts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Asks once whether to go online, on top of the menu, and says exactly what that shares. Nothing is sent before the
 * answer. The Friends tab can open it again.
 */
final class OnlineAsk {
	private static final String INTRO = "Friends, giveaways and showing others your cosmetics need our own small server. Do you want to use it?";
	private static final String[] SHARED = {
		"Your Minecraft name and id, signed by your game so nobody can pretend to be you",
		"What you wear: cat and where it sits, pet, cape, emote and effects. Players around you with Banana Client can see it",
		"The ids of the players around you, to look up what they wear",
		"Your friends list and the giveaways you join. Friends see when you are online",
		"Only if you want: your role in our Discord, and what you write in Live Chat",
	};
	private static final String NEVER = "Your password or login, the server you play on, and your Minecraft chat";
	private static final String NOTE = "Like every website, it also sees your internet address. You can change this or delete your data any time in the Friends tab. Discord Status has its own switch in Visuals and loads one small file from our website.";
	private static final float LINE = 16;
	private static final float BOTTOM = 62;

	/** One line of the text, already broken to fit. */
	private record Line(Ui.Type type, Component text, float x, float y, int look) {
	}

	private static final int TEXT = 0;
	private static final int MUTED = 1;
	private static final int HEADING = 2;
	private static final int YES = 3;
	private static final int NO = 4;

	/** Opened again by the player, who already answered once. */
	private static boolean again;
	private static List<Line> lines = List.of();
	private static float linesFor;
	private static float linesHeight;

	private OnlineAsk() {
	}

	/** Whether it still has to be asked. */
	static boolean needed() {
		return again || !Online.wasAsked();
	}

	/** Shows it once more. */
	static void open() {
		again = true;
	}

	/** Forgets that it was opened again, when the menu was closed without an answer. */
	static void reset() {
		again = false;
	}

	private static void answer(boolean yes) {
		again = false;
		Online.want(yes);
	}

	private static float add(List<Line> to, Ui.Type type, String text, float x, float y, float width, int look) {
		for (Component line : Toasts.wrap(type, text, width - x, 6)) {
			to.add(new Line(type, line, x, y, look));
			y += type == Ui.Type.BODY ? 19 : LINE;
		}
		return y;
	}

	private static void measure(float width) {
		List<Line> all = new ArrayList<>();
		float y = add(all, Ui.Type.BODY, INTRO, 0, 0, width, TEXT) + 6;
		y = add(all, Ui.Type.STRONG, "It gets", 0, y, width, HEADING) + 3;
		for (String each : SHARED) {
			all.add(new Line(Ui.Type.CAPTION, Component.empty(), 0, y, YES));
			y = add(all, Ui.Type.CAPTION, each, 16, y, width, TEXT) + 2;
		}
		y = add(all, Ui.Type.STRONG, "It never gets", 0, y + 5, width, HEADING) + 3;
		all.add(new Line(Ui.Type.CAPTION, Component.empty(), 0, y, NO));
		y = add(all, Ui.Type.CAPTION, NEVER, 16, y, width, TEXT) + 7;
		y = add(all, Ui.Type.CAPTION, NOTE, 0, y, width, MUTED);
		lines = List.copyOf(all);
		linesFor = width;
		linesHeight = y;
	}

	/** Draws the question in the middle of the window. Everything under it is already covered. */
	static void draw(BananaClientScreen screen, float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		float panelW = Math.min(520, w - 24);
		float inner = panelW - 40;
		if (lines.isEmpty() || linesFor != inner) {
			measure(inner);
		}
		float panelH = 58 + linesHeight + BOTTOM;
		// The window may be partly off the screen, but this never is.
		float left = Math.max(8, Math.min(Ui.width() - panelW - 8, x + (w - panelW) / 2));
		float top = Math.max(8, Math.min(Ui.height() - panelH - 8, y + (h - panelH) / 2));

		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 1400.0);
		Ui.opacity(screen.opacity);
		Ui.glow(left, top + 8, panelW, panelH, 16, 28, 0x80000000);
		Ui.glow(left, top, panelW, panelH, 16, 34, Ui.alpha(HudRenderer.YELLOW, 0.14F + 0.06F * pulse));
		Ui.card(left, top, panelW, panelH, 16, 0xFF000000 | c.window(), Ui.alpha(HudRenderer.YELLOW, 0.45F));
		Ui.gradient(left + 20, top + 14, 32, 32, 10, HudRenderer.YELLOW, HudRenderer.ORANGE);
		Ui.symbol("people", left + 26, top + 20, 20, BananaClientScreen.DARK_TEXT);
		Ui.text(Ui.Type.SUBTITLE, Component.literal("Go online?"), left + 64, top + 30, c.text());

		float textX = left + 20;
		float textY = top + 66;
		for (Line line : lines) {
			if (line.look == YES || line.look == NO) {
				Ui.round(textX + 3, textY + line.y - 2.5F, 5, 5, 2.5F, line.look == YES ? HudRenderer.ORANGE : c.muted());
			} else {
				Ui.text(line.type, line.text, textX + line.x, textY + line.y, line.look == TEXT ? c.text() : line.look == MUTED ? c.muted() : c.accent());
			}
		}

		float buttonY = top + panelH - 50;
		float right = screen.pill("client.online.yes", Component.literal("Go online"), left + panelW - 20, buttonY, true, c, () -> answer(true));
		screen.pill("client.online.no", Component.literal(Online.wanted() ? "Go offline" : "Not now"), right - 8, buttonY, false, c, () -> answer(false));
	}
}

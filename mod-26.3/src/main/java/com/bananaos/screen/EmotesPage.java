package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Emote;
import com.bananaos.client.Emotes;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** All the emotes, which of them are on the wheel, and the key that opens it. */
final class EmotesPage extends Page {
	private static final String CARD = "client.emotes.play.";
	private static final String STAR = "client.emotes.star.";
	private static final float CARD_HEIGHT = 92;
	private static final float NARROWEST = 104;
	private static final long FULL_TIME = 2500;
	private static final Component KEY_NAME = Component.literal("Open the emote wheel");
	private static final Component LOOPS = Component.literal("Until you move");
	private static final Component FULL = Component.literal("The wheel is full");

	/** Texts of an emote, made once. */
	private record Texts(Component name, Component length) {
	}

	private final Map<String, Texts> texts = new HashMap<>();
	/** The emote your player shows, and since when. */
	private Emote shown;
	private long shownAt = Util.getMillis();
	private final long openedAt = Util.getMillis();
	private boolean asking;
	private long drawnAt;
	/** Somebody tried to put a ninth emote on the wheel until then. */
	private long fullUntil;

	EmotesPage(BananaClientScreen screen) {
		super(screen);
		for (Emote emote : Emote.ALL) {
			this.texts.put(emote.id(), new Texts(Component.literal(emote.name()), emote.loops() ? LOOPS : Component.literal(Math.round(emote.length()) + " seconds")));
		}
		this.shown = Emote.ALL.getFirst();
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		this.drawnAt = now;
		float previewW = Math.max(132, Math.min(230, w * 0.34F));
		float gridW = w - previewW - 24 - BananaClientScreen.GAP;
		float gridH = h - BananaClientScreen.KEY_ROW - 12;
		int columns = Math.max(1, (int) ((gridW + BananaClientScreen.GAP) / (NARROWEST + BananaClientScreen.GAP)));
		float cardW = (gridW - BananaClientScreen.GAP * (columns - 1)) / columns;
		int rows = (Emote.ALL.size() + columns - 1) / columns;
		float step = CARD_HEIGHT + BananaClientScreen.GAP;

		List<Emote> wheel = Emotes.wheel();
		Emote pointedAt = null;
		this.screen.startScroll(x, y, gridW + 24, gridH, rows * step - BananaClientScreen.GAP + 24);
		for (int i = 0; i < Emote.ALL.size(); i++) {
			Emote emote = Emote.ALL.get(i);
			float cardY = y + 12 + i / columns * step - this.screen.scroll;
			if (cardY + CARD_HEIGHT > y - 20 && cardY < y + gridH + 20) {
				this.drawCard(emote, wheel.contains(emote), x + 12 + i % columns * (cardW + BananaClientScreen.GAP), cardY, cardW, this.screen.appeared(now, Math.min(i, 12) + 1), c);
				if (this.screen.isHovered(CARD + emote.id()) || this.screen.isHovered(STAR + emote.id())) {
					pointedAt = emote;
				}
			}
		}
		this.screen.endScroll(x, y, gridW + 24, gridH, c);
		if (pointedAt != null) {
			this.show(pointedAt);
		}

		this.screen.drawKey("client.emotes.key", KEY_NAME, Emotes.key(), this.asksKey(), x + 12, y + gridH, gridW, this.screen.appeared(now, 3), c, () -> this.asking = !this.asking, null);
		this.drawPreview(x + w - 12 - previewW, y + 12, previewW, h - 24, wheel.size(), c, now);
		Ui.opacity(this.screen.opacity);
	}

	private void show(Emote emote) {
		if (this.shown != emote) {
			this.shown = emote;
			this.shownAt = Util.getMillis();
		}
	}

	private void drawCard(Emote emote, boolean starred, float x, float y, float w, float appeared, BananaClientScreen.Colors c) {
		String id = CARD + emote.id();
		Texts texts = this.texts.get(emote.id());
		float h = CARD_HEIGHT;
		float glow = this.screen.button(id, texts.name, x, y, w, h, () -> {
			this.show(emote);
			Emotes.play(emote);
			this.screen.onClose();
		});
		float lit = Math.max(0F, Math.min(1F, this.screen.spring("on." + id, emote.id().equals(Emotes.current()) ? 1F : 0F)));
		float star = Math.max(0F, Math.min(1.2F, this.screen.spring("star." + id, starred ? 1F : 0F)));
		float starSize = 26;
		float starX = x + w - starSize - 5;
		float starGlow = this.screen.button(STAR + emote.id(), Component.literal((starred ? "Take off the wheel: " : "Put on the wheel: ") + emote.name()), starX, y + 5, starSize, starSize, () -> this.star(emote));

		Ui.opacity(this.screen.opacity * appeared);
		y += (1F - appeared) * 22 - 2 * glow;
		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y + 2, w, h, 12, 8 + 6 * glow, Ui.alpha(BananaClientScreen.YELLOW, 0.1F * lit + 0.14F * glow));
		}
		int fill = Ui.over(Ui.over(c.card(), Ui.alpha(BananaClientScreen.YELLOW, lit * (ClientSettings.light ? 0.22F : 0.09F))), Ui.alpha(c.text(), 0.04F * glow));
		Ui.card(x, y, w, h, 12, fill, Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), 0.65F * lit + 0.2F * glow)));

		float tile = 36;
		float tileX = x + (w - tile) / 2;
		Ui.pushScale(x + w / 2, y + 10 + tile / 2, 1F + 0.07F * glow);
		Ui.round(tileX, y + 10, tile, tile, 11, c.tile());
		if (lit > 0.01F) {
			Ui.gradient(tileX, y + 10, tile, tile, 11, Ui.alpha(BananaClientScreen.YELLOW, lit), Ui.alpha(BananaClientScreen.ORANGE, lit));
		}
		Ui.symbol(emote.symbol(), tileX + 8, y + 18, 20, Ui.over(c.accent(), Ui.alpha(BananaClientScreen.DARK_TEXT, lit)));
		Ui.pop();
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, texts.name, w - 12), x + w / 2, y + 59, c.text());
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, texts.length, w - 12), x + w / 2, y + 77, c.muted());

		float middleX = starX + starSize / 2;
		float middleY = y + 5 + starSize / 2;
		Ui.pushScale(middleX, middleY, 1F + 0.08F * starGlow);
		if (star > 0.02F) {
			float size = 22 * star;
			Ui.gradient(middleX - size / 2, middleY - size / 2, size, size, size / 2, BananaClientScreen.YELLOW, BananaClientScreen.ORANGE);
		}
		if (starGlow > 0.02F && star < 0.9F) {
			Ui.round(middleX - 11, middleY - 11, 22, 22, 11, Ui.alpha(c.text(), 0.1F * starGlow));
		}
		Ui.symbol("star", middleX - 7, middleY - 7, 14, Ui.over(Ui.over(c.muted(), Ui.alpha(c.text(), starGlow)), Ui.alpha(BananaClientScreen.DARK_TEXT, star)));
		Ui.pop();
	}

	private void star(Emote emote) {
		if (!Emotes.star(emote)) {
			this.fullUntil = Util.getMillis() + FULL_TIME;
		}
	}

	private void drawPreview(float x, float y, float w, float h, int onWheel, BananaClientScreen.Colors c, long now) {
		float appeared = this.screen.appeared(now, 3);
		Ui.opacity(this.screen.opacity * appeared);
		Ui.card(x, y, w, h, 12, c.card(), c.line());
		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 900.0);
		float textY = y + h - 44;
		float room = textY - 14 - y;
		Ui.glow(x + w / 2 - 1, y + room * 0.55F, 2, 2, 1, Math.min(w, room) * 0.45F, Ui.alpha(BananaClientScreen.YELLOW, 0.2F + 0.1F * pulse));
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, this.texts.get(this.shown.id()).name, w - 16), x + w / 2, textY, c.text());
		boolean full = now < this.fullUntil;
		Component count = full ? FULL : Component.literal("On the wheel: " + onWheel + " of " + Emotes.WHEEL);
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, count, w - 12), x + w / 2, textY + 20, full ? c.accent() : c.muted());

		// The game draws the player by itself, so it can't fade or grow along with the window.
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null && this.screen.opacity > 0.98F && now - this.openedAt > 260 && appeared > 0.6F && room > 40) {
			// Not taller than this, or arms that are stretched out wouldn't fit.
			float high = Math.min(room - 4, (w - 4) * 1.55F);
			float top = y + 2 + (room - 4 - high) / 2;
			Emotes.preview(this.shown, (now - this.shownAt) / 1000F, () -> Ui.player(x + 2, top, w - 4, high, this.screen.mouseX, this.screen.mouseY, minecraft.player));
		}
	}

	/** A right click is a short way to the star. */
	@Override
	void clickedRight(String id) {
		if (id.startsWith(CARD) || id.startsWith(STAR)) {
			Emote emote = Emote.byId(id.substring(id.lastIndexOf('.') + 1));
			if (emote != null) {
				this.star(emote);
			}
		}
	}

	// --- the key ---

	/** Whether the next key becomes the one for the wheel. Going to another page ends that. */
	boolean asksKey() {
		return this.asking && Util.getMillis() - this.drawnAt < 500;
	}

	/** A key was pressed while {@link #asksKey}. */
	void pressed(KeyEvent event) {
		if (event.isEscape()) {
			this.asking = false;
		} else if (event.key() > 0 && event.key() != InputConstants.KEY_RSHIFT) {
			this.asking = false;
			Emotes.key(event.key());
		}
	}
}

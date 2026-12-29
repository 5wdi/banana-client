package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.Anim;
import com.bananaos.client.Capes;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Online;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** All capes as big pictures, and you with the one under the mouse. */
final class CapesPage extends Page {
	private static final float SMALLEST_CARD = 112;
	private static final Component ON = Component.literal("On");
	private static final Component NONE = Component.literal("No cape");
	private static final Component HINT = Component.literal("Click one to put it on");
	private static final Component OTHERS = Component.literal("Banana players see it too");
	private static final Component ONLY_YOU = Component.literal("Only you see it right now");

	private final long since = Util.getMillis();
	private final Anim pop = new Anim(1F);
	private String popped = "";

	CapesPage(BananaClientScreen screen) {
		super(screen);
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		float gap = BananaClientScreen.GAP;
		boolean wide = w > 460;
		float previewW = wide ? Math.min(230, w * 0.38F) : 0;
		// Leaves room for the scroll bar at the right.
		float gridW = w - 24 - (wide ? previewW + gap : 0);
		int columns = Math.max(2, (int) ((gridW + gap) / (SMALLEST_CARD + gap)));
		float cardW = (gridW - gap * (columns - 1)) / columns;
		float cardH = Math.max(140, Math.min(184, h * 0.46F));
		int rows = (Capes.ALL.size() + columns - 1) / columns;

		String picked = ClientSettings.pick("cape");
		String shown = picked;
		this.screen.startScroll(x, y, w, h, rows * (cardH + gap) - gap + 24);
		for (int i = 0; i < Capes.ALL.size(); i++) {
			Capes.Cape cape = Capes.ALL.get(i);
			float cardY = y + 12 + i / columns * (cardH + gap) - this.screen.scroll;
			if (cardY + cardH > y - 20 && cardY < y + h + 20) {
				this.drawCape(cape, x + 12 + i % columns * (cardW + gap), cardY, cardW, cardH, cape.id().equals(picked), this.screen.appeared(now, Math.min(i, 9) + 1), c);
				shown = this.screen.isHovered(button(cape)) ? cape.id() : shown;
			}
		}
		this.screen.endScroll(x, y, w, h, c);
		if (wide) {
			this.drawPreview(shown, x + w - 12 - previewW, y + 12, previewW, h - 24, this.screen.appeared(now, 3), c, now);
		}
		Ui.opacity(this.screen.opacity);
	}

	private static String button(Capes.Cape cape) {
		return "client.capes." + cape.id();
	}

	private void drawCape(Capes.Cape cape, float x, float y, float w, float h, boolean on, float appeared, BananaClientScreen.Colors c) {
		float glow = this.screen.button(button(cape), cape.name(), x, y, w, h, () -> {
			// Another click takes it off again.
			ClientSettings.pick("cape", on ? "" : cape.id());
			this.popped = cape.id();
			this.pop.jump(1.15F);
		});
		float lit = Math.max(0F, Math.min(1F, this.screen.spring("cape." + cape.id(), on ? 1F : 0F)));
		Ui.opacity(this.screen.opacity * appeared);
		y += (1F - appeared) * 22 - 2 * glow;
		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y + 2, w, h, 12, 8 + 6 * glow, Ui.alpha(BananaClientScreen.YELLOW, 0.18F * lit + 0.14F * glow));
		}
		int fill = Ui.over(Ui.over(c.card(), Ui.alpha(BananaClientScreen.YELLOW, lit * (ClientSettings.light ? 0.22F : 0.09F))), Ui.alpha(c.text(), 0.04F * glow));
		Ui.card(x, y, w, h, 12, fill, Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), 0.65F * lit + 0.2F * glow)));

		float picture = h - 48;
		float pictureX = x + (w - picture) / 2;
		float pictureY = y + 12;
		float size = this.popped.equals(cape.id()) ? this.pop.spring(1F) : 1F;
		Ui.pushScale(x + w / 2, pictureY + picture / 2, size + 0.05F * glow);
		// The cape is 10 wide and 16 high, in the middle of a square picture.
		float capeW = picture * 10 / 16;
		Ui.glow(x + (w - capeW) / 2, pictureY + 3, capeW, picture, 5, 9, 0x50000000);
		Ui.symbol("cape_" + cape.id(), pictureX, pictureY, picture, Ui.WHITE);
		Ui.pop();
		if (lit > 0.02F) {
			float onW = Ui.textWidth(Ui.Type.CAPTION, ON) + 14;
			Ui.gradient(x + w - onW - 8, y + 8, onW, 20, 10, Ui.alpha(BananaClientScreen.YELLOW, lit), Ui.alpha(BananaClientScreen.ORANGE, lit));
			Ui.centered(Ui.Type.CAPTION, ON, x + w - onW / 2 - 8, y + 18, Ui.alpha(BananaClientScreen.DARK_TEXT, lit));
		}
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, cape.name(), w - 16), x + w / 2, y + h - 18, c.text());
	}

	/** You from behind, turning a little from side to side. */
	private void drawPreview(String cape, float x, float y, float w, float h, float appeared, BananaClientScreen.Colors c, long now) {
		Ui.opacity(this.screen.opacity * appeared);
		Ui.card(x, y, w, h, 12, c.card(), c.line());
		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 900.0);
		Ui.glow(x + w / 2 - 1, y + h * 0.45F, 2, 2, 1, Math.min(w, h) * 0.45F, Ui.alpha(BananaClientScreen.YELLOW, 0.2F + 0.1F * pulse));
		Component name = NONE;
		for (Capes.Cape each : Capes.ALL) {
			name = each.id().equals(cape) ? each.name() : name;
		}
		Component note = cape.isEmpty() ? HINT : Online.connected() ? OTHERS : ONLY_YOU;
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, name, w - 20), x + w / 2, y + h - 36, c.text());
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, note, w - 20), x + w / 2, y + h - 17, c.muted());
		// The game draws the player by itself, so it can't fade or grow along with the window.
		var player = Minecraft.getInstance().player;
		if (player != null && this.screen.opacity > 0.98F && now - this.since > 260 && appeared > 0.6F) {
			float angle = 180F + 32F * (float) Math.sin(now / 1500.0);
			Capes.preview(cape, angle, () -> Ui.player(x + 2, y + 2, w - 4, h - 54, this.screen.mouseX, this.screen.mouseY, player));
		}
	}
}

package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import com.bananaos.client.Anim;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.client.HudRenderer;
import com.bananaos.client.Module;
import com.bananaos.client.Modules;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** The Banana Client menu, opened with right shift while playing. */
public class BananaClientScreen extends PcScreen {
	private record Colors(int window, int inner, int card, int text, int muted, int accent, int line, int tile) {
	}

	/** A click spreading over a card. */
	private record Ripple(String id, float x, float y, long at) {
	}

	private static final int YELLOW = HudRenderer.YELLOW;
	private static final int ORANGE = HudRenderer.ORANGE;
	private static final int DARK_TEXT = 0xFF2B2410;
	private static final Colors DARK = new Colors(0xF5101013, 0x66060608, 0xFF1C1C20, 0xFFFFFFFF, 0xFF9A9AA0, YELLOW, 0x1EFFFFFF, 0xFF2B2B31);
	private static final Colors LIGHT = new Colors(0xFAFFFFFF, 0x80FFF6D6, 0xFFFFFFFF, 0xFF2B2410, 0xFF85795A, 0xFFB98A00, 0x30A07800, 0xFFF4EBCB);

	private static final float SIDEBAR = 200;
	private static final float HEADER = 78;
	private static final float FOOTER = 62;
	private static final float MARGIN = 14;
	private static final float RADIUS = 20;
	private static final float CARD = 68;
	private static final float GAP = 10;
	private static final float KEY_ROW = 52;
	private static final long CLOSE_TIME = 150;

	private final long openedAt = Util.getMillis();
	private long closingAt;
	private long pageAt = Util.getMillis() + 60;
	private int pageFrom = 1;
	private final Map<String, Anim> springs = new HashMap<>();
	private float grabX = Float.NaN;
	private float grabY;
	private float scroll;
	private float scrollTarget;
	private float maxScroll;
	@Nullable
	private Ripple ripple;
	/** "Turn all off" needs a second click before this time. */
	private long confirmUntil;
	private float opacity;
	/** Waiting for the new key that picks up the cat. */
	private boolean askingKey;

	public BananaClientScreen() {
		super(BananaOs.text("client"));
	}

	private static Colors colors() {
		return ClientSettings.light ? LIGHT : DARK;
	}

	private float spring(String id, float target) {
		return this.springs.computeIfAbsent(id, key -> new Anim()).spring(target);
	}

	// --- opening and closing ---

	@Override
	public void onClose() {
		if (this.closingAt == 0) {
			this.closingAt = Util.getMillis();
			ClientSettings.flush();
		}
	}

	@Override
	public void tick() {
		if (this.closingAt != 0 && Util.getMillis() - this.closingAt >= CLOSE_TIME) {
			super.onClose();
		}
	}

	@Override
	public void removed() {
		ClientSettings.flush();
	}

	/** A bit further than the end and back. */
	private static float overshoot(float t) {
		float left = Math.min(1F, Math.max(0F, t)) - 1F;
		return 1F + 2.4F * left * left * left + 1.4F * left * left;
	}

	@Override
	protected void draw() {
		long now = Util.getMillis();
		float opening = (now - this.openedAt) / 260F;
		float closing = this.closingAt == 0 ? 0F : Math.min(1F, (now - this.closingAt) / (float) CLOSE_TIME);
		if (closing >= 1F) {
			return;
		}
		this.opacity = Ui.easeOut(opening) * (1F - closing);
		float size = (0.9F + 0.1F * overshoot(opening)) * (1F - 0.06F * closing);

		float w = Math.min(900, Ui.width() - 32);
		float h = Math.min(590, Ui.height() - 32);
		// Part of the window may leave the screen, but never so much that it can't be grabbed again.
		ClientSettings.windowX = Math.max(-(Ui.width() + w) / 2 + 160, Math.min((Ui.width() + w) / 2 - 160, ClientSettings.windowX));
		ClientSettings.windowY = Math.max(-(Ui.height() - h) / 2, Math.min((Ui.height() + h) / 2 - 60, ClientSettings.windowY));
		float x = (Ui.width() - w) / 2 + ClientSettings.windowX;
		float y = (Ui.height() - h) / 2 + ClientSettings.windowY;
		Colors c = colors();

		Ui.blurBehind();
		Ui.opacity(this.opacity);
		Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, 0x5A000000);
		Ui.sparks(now, 46, 0x90FFD23F);
		Ui.pushScale(x + w / 2, y + h / 2, size);
		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 1400.0);
		Ui.glow(x, y + 10, w, h, RADIUS, 34, 0x70000000);
		Ui.glow(x, y, w, h, RADIUS, 60, Ui.alpha(YELLOW, 0.13F + 0.08F * pulse));
		Ui.card(x, y, w, h, RADIUS, c.window, Ui.alpha(YELLOW, 0.3F + 0.15F * pulse));
		this.drawLights(x, y, w, h, now);

		this.draggable("client.move", x, y, w, h, this::move);
		float innerX = x + SIDEBAR;
		float innerW = w - SIDEBAR - MARGIN;
		this.drawSidebar(x, y, h, c, now);
		this.drawPage(innerX, y, innerW, h, c, now);
		this.drawFooter(x, y + h - FOOTER, w, c);
		Ui.pop();
		Ui.opacity(1F);
	}

	/** Slow, soft lights inside the window. */
	private void drawLights(float x, float y, float w, float h, long now) {
		double t = now / 5200.0;
		float strength = ClientSettings.light ? 0.16F : 0.085F;
		Ui.clip(x + 1, y + 1, w - 2, h - 2);
		Ui.glow(x + w * 0.38F + (float) Math.sin(t) * w * 0.08F, y + h * 0.45F + (float) Math.cos(t * 1.3) * h * 0.06F, 2, 2, 1, h * 0.42F, Ui.alpha(YELLOW, strength));
		Ui.glow(x + w * 0.7F + (float) Math.cos(t * 0.8) * w * 0.07F, y + h * 0.52F + (float) Math.sin(t * 1.1) * h * 0.06F, 2, 2, 1, h * 0.42F, Ui.alpha(ORANGE, strength));
		Ui.unclip();
	}

	// --- sidebar ---

	private void drawSidebar(float x, float y, float h, Colors c, long now) {
		float bob = (float) Math.sin(now / 700.0) * 1.6F;
		Ui.glow(x + 24, y + 24 + bob, 22, 22, 11, 20, Ui.alpha(YELLOW, 0.3F));
		Ui.logo(x + 14, y + 14 + bob, 42, 1F);
		Ui.text(Ui.Type.STRONG, this.title, x + 64, y + 28, c.text);
		Component version = BananaOs.text("client.version", BananaOs.version());
		Ui.text(Ui.Type.CAPTION, version, x + 64, y + 46, c.accent);

		float first = y + HEADER + 6;
		float pillY = first + this.spring("tab", ClientSettings.tab.ordinal() * 48);
		Ui.glow(x + 12, pillY, SIDEBAR - 26, 42, 12, 14, Ui.alpha(YELLOW, 0.22F));
		Ui.gradient(x + 12, pillY, SIDEBAR - 26, 42, 12, YELLOW, ORANGE);
		for (Module.Tab tab : Module.Tab.values()) {
			float rowY = first + tab.ordinal() * 48;
			float glow = this.button("client.tab." + tab.name(), tab.title, x + 12, rowY, SIDEBAR - 26, 42, () -> this.open(tab));
			// Follows the moving pill, so the text changes colour as it passes.
			float under = Math.max(0F, 1F - Math.abs(pillY - rowY) / 30F);
			if (glow > 0.02F && under < 1F) {
				Ui.round(x + 12, rowY, SIDEBAR - 26, 42, 12, Ui.alpha(c.text, 0.08F * glow * (1F - under)));
			}
			float shift = 4 * glow * (1F - under);
			Ui.symbol(tab.symbol, x + 26 + shift, rowY + 12, 18, Ui.over(c.muted, Ui.alpha(DARK_TEXT, under)));
			Ui.text(Ui.Type.STRONG, tab.title, x + 56 + shift, rowY + 21, Ui.over(c.text, Ui.alpha(DARK_TEXT, under)));
			int on = 0;
			for (Module module : Modules.ALL) {
				on += module.tab == tab && module.isOn() ? 1 : 0;
			}
			if (on > 0) {
				Component count = Component.literal("" + on);
				float countW = Ui.textWidth(Ui.Type.CAPTION, count) + 12;
				Ui.round(x + SIDEBAR - 24 - countW, rowY + 12, countW, 18, 9, Ui.over(c.tile, Ui.alpha(DARK_TEXT, under)));
				Ui.centered(Ui.Type.CAPTION, count, x + SIDEBAR - 24 - countW / 2, rowY + 21, Ui.over(c.accent, Ui.alpha(YELLOW, under)));
			}
		}

		float bottom = y + h - FOOTER - 52;
		if (bottom < first + Module.Tab.values().length * 48 + 8) {
			return;
		}
		Ui.avatar(x + 18, bottom + 6, 34);
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Ui.username(), SIDEBAR - 82), x + 64, bottom + 15, c.text);
		Ui.text(Ui.Type.CAPTION, BananaOs.text("client.online"), x + 64, bottom + 32, c.muted);
		float beat = now % 1800 / 1800F;
		Ui.round(x + 41 + 4.5F - 4.5F - 5 * beat, bottom + 31 - 5 * beat, 9 + 10 * beat, 9 + 10 * beat, 4.5F + 5 * beat, Ui.alpha(0x2FBF5B, 0.5F * (1F - beat)));
		Ui.round(x + 41, bottom + 31, 9, 9, 4.5F, 0xFF2FBF5B);
	}

	private void open(Module.Tab tab) {
		if (tab == ClientSettings.tab) {
			return;
		}
		this.pageFrom = tab.ordinal() > ClientSettings.tab.ordinal() ? 1 : -1;
		this.pageAt = Util.getMillis();
		this.scroll = 0;
		this.scrollTarget = 0;
		this.maxScroll = 0;
		this.askingKey = false;
		ClientSettings.tab = tab;
		ClientSettings.save();
	}

	// --- pages ---

	/** How far something on the page has appeared; later ones follow a moment after the first. */
	private float appeared(long now, int order) {
		return Ui.easeOut((now - this.pageAt - order * 32L) / 300F);
	}

	private void drawPage(float x, float y, float w, float h, Colors c, long now) {
		Module.Tab tab = ClientSettings.tab;
		float title = this.appeared(now, 0);
		Ui.opacity(this.opacity * title);
		Ui.text(Ui.Type.SUBTITLE, tab.title, x + 4, y + 30 + (1F - title) * 10 * this.pageFrom, c.text);
		Ui.text(Ui.Type.CAPTION, tab.description, x + 4, y + 53 + (1F - title) * 16 * this.pageFrom, c.muted);
		Ui.opacity(this.opacity);

		float pageY = y + HEADER;
		float pageH = h - HEADER - FOOTER;
		Ui.round(x, pageY, w, pageH, 12, c.inner);
		switch (tab) {
			case UI -> this.drawModules(x, pageY, w, pageH, c, now);
			case COSMETICS -> this.drawCosmetics(x, pageY, w, pageH, c, now);
			case VISUALS -> this.drawSoon(x, pageY, w, pageH, c, now);
		}
		Ui.opacity(this.opacity);
		Ui.stroke(x, pageY, w, pageH, 12, c.line);
	}

	private static List<Module> of(Module.Tab tab) {
		return Modules.ALL.stream().filter(module -> module.tab == tab).toList();
	}

	/** A light under the mouse. */
	private void spotlight(float x, float y, float w, float h) {
		if (this.mouseX >= x && this.mouseX < x + w && this.mouseY >= y && this.mouseY < y + h) {
			Ui.glow(this.mouseX - 1, this.mouseY - 1, 2, 2, 1, 120, Ui.alpha(YELLOW, ClientSettings.light ? 0.2F : 0.1F));
		}
	}

	private void drawModules(float x, float y, float w, float h, Colors c, long now) {
		List<Module> modules = of(Module.Tab.UI);
		int columns = w > 500 ? 2 : 1;
		float cardW = (w - 24 - GAP * (columns - 1)) / columns;
		int rows = (modules.size() + columns - 1) / columns;
		this.maxScroll = Math.max(0, rows * (CARD + GAP) - GAP + 24 - h);
		this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget));
		this.scroll += (this.scrollTarget - this.scroll) * Ui.approach(this.frameTime, 70F);
		if (Math.abs(this.scrollTarget - this.scroll) < 0.4F) {
			this.scroll = this.scrollTarget;
		}

		Ui.clip(x + 1, y + 1, w - 2, h - 2);
		this.clipAreas(x, y + 1, w, h - 2);
		this.spotlight(x, y, w, h);
		for (int i = 0; i < modules.size(); i++) {
			float cardY = y + 12 + i / columns * (CARD + GAP) - this.scroll;
			if (cardY + CARD > y - 20 && cardY < y + h + 20) {
				this.drawCard(modules.get(i), x + 12 + i % columns * (cardW + GAP), cardY, cardW, CARD, this.appeared(now, i + 1), c, now);
			}
		}
		this.unclipAreas();
		Ui.unclip();

		if (this.maxScroll > 0) {
			float track = h - 20;
			float thumb = Math.max(30, track * h / (h + this.maxScroll));
			Ui.round(x + w - 8, y + 10 + (track - thumb) * this.scroll / this.maxScroll, 4, thumb, 2, Ui.fade(c.muted, 0.6F));
			this.draggable("client.scroll", x + w - 12, y, 12, h, (mouseX, mouseY) -> {
				this.scrollTarget = (mouseY - y - 10 - thumb / 2) / (track - thumb) * this.maxScroll;
			});
		}
	}

	private void drawCard(Module module, float x, float y, float w, float h, float appeared, Colors c, long now) {
		boolean on = module.isOn();
		float cardX = x;
		float cardY = y;
		float glow = this.button("client.module." + module.id, module.name, x, y, w, h, () -> {
			module.set(!module.isOn());
			this.springs.computeIfAbsent("pop." + module.id, key -> new Anim()).jump(1.3F);
			this.ripple = new Ripple(module.id, this.mouseX - cardX, this.mouseY - cardY, Util.getMillis());
		});
		float slide = this.spring("on." + module.id, on ? 1F : 0F);
		float lit = Math.max(0F, Math.min(1F, slide));
		Ui.opacity(this.opacity * appeared);
		y += (1F - appeared) * 22 - 2 * glow;

		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y + 2, w, h, 12, 8 + 6 * glow, Ui.alpha(YELLOW, 0.1F * lit + 0.14F * glow));
		}
		int fill = Ui.over(Ui.over(c.card, Ui.alpha(YELLOW, lit * (ClientSettings.light ? 0.22F : 0.09F))), Ui.alpha(c.text, 0.04F * glow));
		Ui.card(x, y, w, h, 12, fill, Ui.over(Ui.over(c.window, c.line), Ui.alpha(c.accent, 0.65F * lit + 0.2F * glow)));

		if (this.ripple != null && this.ripple.id.equals(module.id)) {
			float age = (now - this.ripple.at) / 480F;
			if (age < 1F) {
				float reach = Ui.easeOut(age) * w;
				Ui.clip(x + 3, y + 3, w - 6, h - 6);
				Ui.round(x + this.ripple.x - reach, y + this.ripple.y - reach, reach * 2, reach * 2, reach, Ui.alpha(YELLOW, 0.2F * (1F - age)));
				Ui.unclip();
			}
		}

		float tile = 40;
		float tileY = y + (h - tile) / 2;
		float pop = this.spring("pop." + module.id, 1F);
		Ui.pushScale(x + 14 + tile / 2, tileY + tile / 2, pop + 0.05F * glow);
		Ui.round(x + 14, tileY, tile, tile, 11, c.tile);
		if (lit > 0.01F) {
			Ui.gradient(x + 14, tileY, tile, tile, 11, Ui.alpha(YELLOW, lit), Ui.alpha(ORANGE, lit));
		}
		Ui.symbol(module.symbol, x + 14 + (tile - 22) / 2, tileY + (tile - 22) / 2, 22, Ui.over(c.accent, Ui.alpha(DARK_TEXT, lit)));
		Ui.pop();

		float textW = w - 68 - 64;
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, module.name, textW), x + 68, y + h / 2 - 9, c.text);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, module.description, textW), x + 68, y + h / 2 + 11, c.muted);
		drawToggle(x + w - 56, y + h / 2 - 11, slide, glow);
	}

	/** @param on 0 for off and 1 for on; goes past the end for a moment when it bounces */
	private static void drawToggle(float x, float y, float on, float glow) {
		float lit = Math.max(0F, Math.min(1F, on));
		if (lit > 0.02F) {
			Ui.glow(x, y, 42, 22, 11, 9, Ui.alpha(YELLOW, 0.3F * lit));
		}
		Ui.round(x, y, 42, 22, 11, ClientSettings.light ? 0xFFCFC7AE : 0xFF3A3A40);
		if (lit > 0.01F) {
			Ui.gradient(x, y, 42, 22, 11, Ui.alpha(YELLOW, lit), Ui.alpha(ORANGE, lit));
		}
		float dot = 7.5F + 0.8F * glow;
		// Stretches while it moves.
		float stretch = 5F * (1F - Math.abs(2 * lit - 1F));
		float center = x + 11 + 20 * on;
		Ui.round(center - dot - stretch / 2, y + 11 - dot, dot * 2 + stretch, dot * 2, dot, Ui.WHITE);
	}

	private void drawCosmetics(float x, float y, float w, float h, Colors c, long now) {
		List<Module> modules = of(Module.Tab.COSMETICS);
		boolean wide = w > 480;
		float previewW = wide ? Math.min(250, w * 0.4F) : 0;
		float cardW = w - 24 - (wide ? previewW + GAP : 0);
		// A bit lower in a small window, so all of them and the notes fit.
		float cardH = Math.max(52, Math.min(84, (h - 64 - KEY_ROW - GAP) / modules.size() - GAP));
		Ui.clip(x + 1, y + 1, w - 2, h - 2);
		this.spotlight(x, y, w, h);
		for (int i = 0; i < modules.size(); i++) {
			this.drawCard(modules.get(i), x + 12, y + 12 + i * (cardH + GAP), cardW, cardH, this.appeared(now, i + 1), c, now);
		}
		float keyY = y + 12 + modules.size() * (cardH + GAP);
		this.drawCatKey(x + 12, keyY, cardW, this.appeared(now, modules.size() + 1), c);
		Ui.unclip();
		float appeared = this.appeared(now, 3);
		Ui.opacity(this.opacity * appeared);
		float noteY = keyY + KEY_ROW + GAP + 6;
		if (noteY + 28 < y + h) {
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text("client.cosmetics.view"), cardW - 8), x + 16, noteY, c.muted);
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text("client.cosmetics.you"), cardW - 8), x + 16, noteY + 18, c.muted);
		}
		if (!wide) {
			return;
		}
		float left = x + w - 12 - previewW;
		float top = y + 12;
		float high = h - 24;
		Ui.card(left, top, previewW, high, 12, c.card, c.line);
		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 900.0);
		Ui.glow(left + previewW / 2 - 1, top + high * 0.55F, 2, 2, 1, Math.min(previewW, high) * 0.45F, Ui.alpha(YELLOW, 0.2F + 0.1F * pulse));
		// The game draws the player by itself, so it can't fade or grow along with the window.
		if (this.minecraft.player != null && this.opacity > 0.98F && now - this.openedAt > 260 && appeared > 0.6F) {
			Ui.player(left + 2, top + 2, previewW - 4, high - 4, this.mouseX, this.mouseY, this.minecraft.player);
		}
	}

	/** Shows the key that picks up the cat, and asks for another one when it is clicked. */
	private void drawCatKey(float x, float y, float w, float appeared, Colors c) {
		Component name = BananaOs.text("client.cat.key");
		float glow = this.button("client.cat.key", name, x, y, w, KEY_ROW, () -> this.askingKey = !this.askingKey);
		float asking = this.spring("asking", this.askingKey ? 1F : 0F);
		float lit = Math.max(0F, Math.min(1F, asking));
		Ui.opacity(this.opacity * appeared);
		y += (1F - appeared) * 22 - 2 * glow;
		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y + 2, w, KEY_ROW, 12, 8 + 6 * glow, Ui.alpha(YELLOW, 0.1F * lit + 0.14F * glow));
		}
		Ui.card(x, y, w, KEY_ROW, 12, Ui.over(c.card, Ui.alpha(c.text, 0.04F * glow)), Ui.over(Ui.over(c.window, c.line), Ui.alpha(c.accent, 0.65F * lit + 0.2F * glow)));

		Component key = this.askingKey ? Component.literal("...") : Compat.key(ClientSettings.catKey).getDisplayName();
		key = Ui.fit(Ui.Type.STRONG, key, w * 0.4F);
		float keyW = Math.max(32, Ui.textWidth(Ui.Type.STRONG, key) + 20);
		float keyX = x + w - 14 - keyW;
		float keyY = y + (KEY_ROW - 30) / 2;
		float textW = keyX - x - 26;
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, name, textW), x + 14, y + KEY_ROW / 2 - 9, c.text);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text(this.askingKey ? "client.cat.press" : "client.cat.change"), textW), x + 14, y + KEY_ROW / 2 + 11, c.muted);
		Ui.pushScale(keyX + keyW / 2, keyY + 15, 1F + 0.05F * glow + (this.askingKey ? 0.05F * (float) Math.sin(Util.getMillis() / 160.0) : 0F));
		Ui.gradient(keyX, keyY + 2, keyW, 28, 8, 0xFFB98A00, 0xFFB96A00);
		Ui.gradient(keyX, keyY, keyW, 27, 8, YELLOW, ORANGE);
		Ui.centered(Ui.Type.STRONG, key, keyX + keyW / 2, keyY + 13.5F, DARK_TEXT);
		Ui.pop();
	}

	private void drawSoon(float x, float y, float w, float h, Colors c, long now) {
		float appeared = this.appeared(now, 1);
		Ui.opacity(this.opacity * appeared);
		float centerX = x + w / 2;
		float centerY = y + h / 2 + (1F - appeared) * 20;
		Ui.clip(x + 1, y + 1, w - 2, h - 2);
		for (int i = 0; i < 3; i++) {
			double turn = now / 1900.0 + i * Math.PI * 2 / 3;
			Ui.glow(centerX + (float) Math.cos(turn) * 110, centerY + (float) Math.sin(turn) * 46, 2, 2, 1, 105, Ui.alpha(i == 1 ? 0xFFFF6B9E : i == 2 ? ORANGE : YELLOW, 0.24F));
		}
		Ui.unclip();
		float pulse = (float) Math.sin(now / 600.0);
		Ui.pushScale(centerX, centerY - 62, 1F + 0.07F * pulse);
		Ui.gradient(centerX - 30, centerY - 92, 60, 60, 18, YELLOW, ORANGE);
		Ui.symbol("sparkle", centerX - 17, centerY - 79, 34, DARK_TEXT);
		Ui.pop();

		// Every letter moves up and lights up a moment after the one before it.
		String text = BananaOs.text("client.soon").getString();
		Component[] letters = new Component[text.length()];
		float total = 0;
		for (int i = 0; i < letters.length; i++) {
			letters[i] = Component.literal(text.substring(i, i + 1));
			total += Ui.textWidth(Ui.Type.TITLE, letters[i]);
		}
		float at = centerX - total / 2;
		for (int i = 0; i < letters.length; i++) {
			float wave = Math.max(0F, (float) Math.sin(now / 420.0 - i * 0.45));
			Ui.text(Ui.Type.TITLE, letters[i], at, centerY + 4 - 5 * wave, Ui.over(c.text, Ui.alpha(c.accent, wave)));
			at += Ui.textWidth(Ui.Type.TITLE, letters[i]);
		}
		Ui.centered(Ui.Type.BODY, BananaOs.text("client.soon.hint"), centerX, centerY + 38, c.muted);
		for (int i = 0; i < 3; i++) {
			float jump = Math.max(0F, (float) Math.sin(now / 230.0 - i * 0.8));
			Ui.round(centerX - 19 + i * 15, centerY + 64 - 7 * jump, 8, 8, 4, Ui.over(c.muted, Ui.alpha(YELLOW, jump)));
		}
	}

	// --- footer ---

	private void drawFooter(float x, float y, float w, Colors c) {
		Component mode = BananaOs.text("client.light");
		float textWidth = Ui.textWidth(Ui.Type.STRONG, mode);
		float glow = this.button("client.light", mode, x + 12, y + 15, textWidth + 68, 32, () -> {
			ClientSettings.light = !ClientSettings.light;
			ClientSettings.save();
		});
		Ui.text(Ui.Type.STRONG, mode, x + 20, y + 31, c.text);
		drawToggle(x + 32 + textWidth, y + 20, this.spring("light", ClientSettings.light ? 1F : 0F), glow);

		boolean confirming = Util.getMillis() < this.confirmUntil;
		float right = this.pill("client.edit", BananaOs.text("client.edit"), x + w - MARGIN, y + 13, true, c, () -> Compat.open(new HudEditorScreen()));
		right = this.pill("client.off", BananaOs.text(confirming ? "client.off.sure" : "client.off"), right - 8, y + 13, false, c, () -> {
			if (Util.getMillis() < this.confirmUntil) {
				Modules.ALL.forEach(module -> module.set(false));
				this.confirmUntil = 0;
			} else {
				this.confirmUntil = Util.getMillis() + 3000;
			}
		});
		float hintX = x + SIDEBAR + 4;
		float hintW = right - 16 - hintX;
		if (hintW > 90) {
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text("client.hint"), hintW), hintX, y + 31, c.muted);
		}
	}

	/** Button that ends at {@code right}; returns where it starts. */
	private float pill(String id, Component name, float right, float y, boolean filled, Colors c, Runnable click) {
		float w = Ui.textWidth(Ui.Type.STRONG, name) + 32;
		float x = right - w;
		float glow = this.button(id, name, x, y, w, 36, click);
		Ui.pushScale(x + w / 2, y + 18, 1F + 0.035F * glow);
		if (filled) {
			Ui.glow(x, y, w, 36, 11, 12, Ui.alpha(YELLOW, 0.16F + 0.24F * glow));
			Ui.gradient(x, y, w, 36, 11, Ui.over(YELLOW, Ui.alpha(0xFFFFFF, 0.2F * glow)), Ui.over(ORANGE, Ui.alpha(0xFFFFFF, 0.2F * glow)));
		} else {
			Ui.card(x, y, w, 36, 11, Ui.over(c.card, Ui.alpha(c.text, 0.12F * glow)), c.line);
		}
		Ui.centered(Ui.Type.STRONG, name, x + w / 2, y + 18, filled ? DARK_TEXT : c.text);
		Ui.pop();
		return x;
	}

	// --- moving and keys ---

	/** Whether the next key becomes the one that picks up the cat. */
	public boolean isAskingKey() {
		return this.askingKey;
	}

	private void move(float mouseX, float mouseY) {
		if (!Float.isNaN(this.grabX)) {
			ClientSettings.windowX += mouseX - this.grabX;
			ClientSettings.windowY += mouseY - this.grabY;
		}
		this.grabX = mouseX;
		this.grabY = mouseY;
	}

	@Override
	protected void dragFinished() {
		if (!Float.isNaN(this.grabX)) {
			this.grabX = Float.NaN;
			ClientSettings.save();
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget - (float) vertical * (CARD + GAP)));
		return true;
	}

	@Override
	protected boolean onKey(KeyEvent event) {
		if (this.askingKey) {
			this.askingKey = false;
			if (!event.isEscape() && event.key() > 0) {
				ClientSettings.catKey = event.key();
				ClientSettings.save();
			}
			return true;
		}
		if (event.isEscape()) {
			this.onClose();
			return true;
		}
		return false;
	}
}

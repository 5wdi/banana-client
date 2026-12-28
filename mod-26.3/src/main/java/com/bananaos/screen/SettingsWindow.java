package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** A Windows 11 style Settings app in its own window: pages on the left, cards on the right. */
final class SettingsWindow {
	enum Page {
		SYSTEM("video"), DEVICES("controls"), NETWORK("multiplayer"), PERSONAL("packs"), APPS("mods"), LANGUAGE("language"), ACCESSIBILITY("accessibility");

		private final String icon;

		Page(String icon) {
			this.icon = icon;
		}

		private Component title() {
			return BananaOs.text("page." + this.name().toLowerCase(java.util.Locale.ROOT));
		}
	}

	private static final float TITLE_BAR = 40;
	private static final float CARD = 66;

	private final DesktopScreen desktop;
	private Page page = Page.SYSTEM;
	private boolean running;
	private boolean minimized;
	private boolean maximized;
	private long shownAt;
	private float offsetX;
	private float offsetY;
	private float grabX = Float.NaN;
	private float grabY;
	private float scroll;
	private float contentHeight;
	private float viewHeight;

	// Where the next card goes while a page is being drawn.
	private float cardX;
	private float cardY;
	private float cardWidth;

	SettingsWindow(DesktopScreen desktop) {
		this.desktop = desktop;
	}

	void open() {
		if (!this.isShowing()) {
			this.shownAt = Util.getMillis();
		}
		this.running = true;
		this.minimized = false;
	}

	void open(Page wanted) {
		this.select(wanted);
		this.open();
	}

	boolean isRunning() {
		return this.running;
	}

	boolean isShowing() {
		return this.running && !this.minimized;
	}

	/** Like Windows: opens the app, or hides and shows it once it is running. */
	void taskbarClicked() {
		if (this.isShowing()) {
			this.minimized = true;
		} else {
			this.open();
		}
	}

	private void select(Page wanted) {
		this.page = wanted;
		this.scroll = 0;
	}

	void scroll(float steps) {
		if (this.isShowing()) {
			this.scroll = Math.max(0, Math.min(Math.max(0, this.contentHeight - this.viewHeight), this.scroll - steps * 48));
		}
	}

	void draw() {
		if (!this.isShowing()) {
			return;
		}
		float areaHeight = Ui.height() - DesktopScreen.TASKBAR;
		boolean full = this.maximized || Ui.width() < 900 || areaHeight < 560;
		float w = full ? Ui.width() : Math.min(1040, Ui.width() - 80);
		float h = full ? areaHeight : Math.min(680, areaHeight - 40);
		if (full) {
			this.offsetX = 0;
			this.offsetY = 0;
		}
		// Keep enough of the window on screen to grab it again.
		this.offsetX = Math.max(-(Ui.width() + w) / 2 + 160, Math.min((Ui.width() + w) / 2 - 160, this.offsetX));
		this.offsetY = Math.max(-(areaHeight - h) / 2, Math.min((areaHeight + h) / 2 - TITLE_BAR, this.offsetY));
		float x = (Ui.width() - w) / 2 + this.offsetX;
		float y = (areaHeight - h) / 2 + this.offsetY;
		float rise = (1F - Ui.easeOut((Util.getMillis() - this.shownAt) / 220F)) * 24;

		Ui.push(0, rise);
		Ui.panel(x, y, w, h, full ? 0 : 8, 0xF4202020);
		if (!full) {
			Ui.stroke(x, y, w, h, 8, 0x38FFFFFF);
		}
		this.desktop.solid(x, y, w, h);
		this.drawTitleBar(x, y, w, full);
		boolean wide = w >= 760;
		float nav = wide ? 300 : 60;
		this.drawPages(x, y + TITLE_BAR, nav, wide);
		this.drawPage(x + nav, y + TITLE_BAR, w - nav, h - TITLE_BAR);
		Ui.pop();
	}

	private void drawTitleBar(float x, float y, float w, boolean full) {
		if (!full) {
			this.desktop.draggable("settings.title", x, y, w, TITLE_BAR, this::moveWindow);
		}
		Ui.text(Ui.Type.CAPTION, BananaOs.text("app.settings"), x + 18, y + 20, Ui.WHITE);
		this.caption("minimize", x + w - 138, y, false, () -> this.minimized = true);
		this.caption("maximize", x + w - 92, y, false, () -> this.maximized = !this.maximized);
		this.caption("close", x + w - 46, y, true, () -> {
			this.running = false;
			this.offsetX = 0;
			this.offsetY = 0;
		});
	}

	private void moveWindow(float mouseX, float mouseY) {
		if (!Float.isNaN(this.grabX)) {
			this.offsetX += mouseX - this.grabX;
			this.offsetY += mouseY - this.grabY;
		}
		this.grabX = mouseX;
		this.grabY = mouseY;
	}

	void released() {
		this.grabX = Float.NaN;
	}

	private void caption(String key, float x, float y, boolean red, Runnable click) {
		float glow = this.desktop.button("window." + key, BananaOs.text("window." + key), x, y + 1, 45, 32, click);
		if (glow > 0.02F) {
			Ui.round(x, y + 1, 45, 32, red ? 7 : 0, red ? Ui.alpha(0xC42B1C, glow) : Ui.alpha(0xFFFFFF, 0.08F * glow));
		}
		Ui.symbol(key, x + 15, y + 9, 16, Ui.WHITE);
	}

	private void drawPages(float x, float y, float w, boolean wide) {
		float itemY = y + 8;
		if (wide) {
			Ui.avatar(x + 20, y + 12, 56);
			Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Ui.username(), w - 110), x + 90, y + 31, Ui.WHITE);
			Ui.text(Ui.Type.CAPTION, BananaOs.text("account"), x + 90, y + 50, Ui.MUTED);
			itemY = y + 88;
		}
		for (Page entry : Page.values()) {
			boolean selected = entry == this.page;
			this.desktop.subtle("page." + entry.icon, entry.title(), x + 10, itemY, w - 20, 36, selected, () -> this.select(entry));
			if (selected) {
				Ui.round(x + 10, itemY + 10, 3, 16, 1.5F, Ui.ACCENT);
			}
			Ui.icon(entry.icon, x + 22, itemY + 9, 18, 1F);
			if (wide) {
				Ui.text(Ui.Type.BODY, entry.title(), x + 54, itemY + 18, Ui.WHITE);
			}
			itemY += 40;
		}
	}

	private void drawPage(float x, float y, float w, float h) {
		Ui.text(Ui.Type.TITLE, this.page.title(), x + 24, y + 30, Ui.WHITE);
		float top = y + 66;
		this.viewHeight = h - 66;
		Ui.clip(x, top, w, this.viewHeight);
		this.desktop.clipAreas(x, top, w, this.viewHeight);
		this.cardX = x + 24;
		this.cardWidth = w - 48;
		this.cardY = top - this.scroll;
		this.drawCards();
		this.contentHeight = this.cardY + this.scroll - top + 16;
		this.desktop.unclipAreas();
		Ui.unclip();
		if (this.contentHeight > this.viewHeight) {
			float bar = this.viewHeight * this.viewHeight / this.contentHeight;
			Ui.round(x + w - 9, top + (this.viewHeight - bar) * this.scroll / (this.contentHeight - this.viewHeight), 3, bar, 1.5F, 0xFF9E9E9E);
		}
		this.scroll(0);
	}

	private void drawCards() {
		Options options = this.desktop.options();
		switch (this.page) {
			case SYSTEM -> {
				this.app("video");
				this.slider("brightness", "video", options.gamma());
				this.app("sound");
				this.slider("volume", "sound", this.desktop.volume());
				this.toggle("fullscreen", "video", options.fullscreen());
				this.toggle("vsync", "video", options.enableVsync());
			}
			case DEVICES -> {
				this.app("controls");
				this.app("mouse");
			}
			case NETWORK -> {
				this.app("multiplayer");
				this.app("realms");
				this.link("friends", "multiplayer", this.desktop::openFriends);
				this.link("online", "language", () -> this.desktop.show(new OnlineOptionsScreen(this.desktop, options)));
				this.app("discord");
			}
			case PERSONAL -> {
				this.app("packs");
				this.app("skin");
				this.toggle("bobbing", "skin", options.bobView());
			}
			case APPS -> {
				if (this.desktop.app("mods") != null) {
					this.app("mods");
				}
				this.app("chat");
				this.link("all", "settings", () -> this.desktop.show(new OptionsScreen(this.desktop, options)));
			}
			case LANGUAGE -> this.app("language");
			case ACCESSIBILITY -> {
				this.app("accessibility");
				this.toggle("subtitles", "chat", options.showSubtitles());
			}
		}
	}

	// --- cards ---

	/** Card that opens an app's screen. */
	private void app(String id) {
		App app = this.desktop.app(id);
		float glow = this.desktop.button("card." + id, app.name(), this.cardX, this.cardY, this.cardWidth, CARD, this.desktop.opener(app));
		this.card(id, app.name(), app.enabled() ? BananaOs.text("card." + id) : app.disabledReason(), glow, 60);
		this.chevron();
	}

	private void link(String key, String icon, Runnable click) {
		Component title = BananaOs.text("title." + key);
		float glow = this.desktop.button("card." + key, title, this.cardX, this.cardY, this.cardWidth, CARD, click);
		this.card(icon, title, BananaOs.text("card." + key), glow, 60);
		this.chevron();
	}

	private void toggle(String key, String icon, OptionInstance<Boolean> option) {
		Component title = BananaOs.text("quick." + key);
		float glow = this.desktop.button("card." + key, title, this.cardX, this.cardY, this.cardWidth, CARD, () -> {
			option.set(!option.get());
			this.desktop.options().save();
		});
		this.card(icon, title, BananaOs.text("card." + key), glow, 110);
		float right = this.cardX + this.cardWidth - 20;
		this.desktop.drawSwitch(right - 40, this.cardY + CARD / 2 - 10, option.get(), glow);
		Ui.right(Ui.Type.BODY, BananaOs.text(option.get() ? "on" : "off"), right - 52, this.cardY + CARD / 2, Ui.WHITE);
		this.next();
	}

	private void slider(String key, String icon, OptionInstance<Double> option) {
		float width = Math.min(220, this.cardWidth * 0.36F);
		this.card(icon, BananaOs.text("quick." + key), BananaOs.text("card." + key), 0F, width + 90);
		float right = this.cardX + this.cardWidth - 28;
		float center = this.cardY + CARD / 2;
		this.desktop.slider("card." + key, BananaOs.text("quick." + key), right - width, center, width, option.get().floatValue(), option::set);
		Ui.right(Ui.Type.BODY, Component.literal(Integer.toString((int) Math.round(option.get() * 100))), right - width - 20, center, Ui.WHITE);
		this.next();
	}

	private void card(String icon, Component title, Component detail, float glow, float reserved) {
		Ui.round(this.cardX, this.cardY, this.cardWidth, CARD, 4, 0xFF2B2B2B);
		Ui.round(this.cardX, this.cardY, this.cardWidth, CARD, 4, Ui.alpha(0xFFFFFF, 0.035F * glow));
		Ui.stroke(this.cardX, this.cardY, this.cardWidth, CARD, 4, 0xFF1D1D1D);
		Ui.icon(icon, this.cardX + 18, this.cardY + CARD / 2 - 12, 24, 1F);
		float space = this.cardWidth - 60 - reserved;
		Ui.text(Ui.Type.BODY, Ui.fit(Ui.Type.BODY, title, space), this.cardX + 60, this.cardY + 24, Ui.WHITE);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, detail, space), this.cardX + 60, this.cardY + 43, Ui.MUTED);
	}

	private void chevron() {
		Ui.symbol("right", this.cardX + this.cardWidth - 34, this.cardY + CARD / 2 - 7, 14, Ui.WHITE);
		this.next();
	}

	private void next() {
		this.cardY += CARD + 4;
	}
}

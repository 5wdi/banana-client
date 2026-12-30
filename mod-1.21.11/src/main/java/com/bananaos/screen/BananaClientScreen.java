package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import com.bananaos.client.Anim;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.client.Fireworks;
import com.bananaos.client.HudRenderer;
import com.bananaos.client.Module;
import com.bananaos.client.Modules;
import com.bananaos.client.NameTags;
import com.bananaos.client.Online;
import com.bananaos.client.Option;
import com.bananaos.client.Settings;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** The Banana Client menu, opened with right shift while playing. */
public class BananaClientScreen extends PcScreen {
	record Colors(int window, int inner, int card, int text, int muted, int accent, int line, int tile) {
	}

	/** A click spreading over a card. */
	private record Ripple(String id, float x, float y, long at) {
	}

	static final int DARK_TEXT = 0xFF2B2410;
	private static final Colors DARK = new Colors(0xF5101013, 0x66060608, 0xFF1C1C20, 0xFFFFFFFF, 0xFF9A9AA0, 0, 0x1EFFFFFF, 0xFF2B2B31);
	private static final Colors LIGHT = new Colors(0xFAFFFFFF, 0x80FFF6D6, 0xFFFFFFFF, 0xFF2B2410, 0xFF85795A, 0, 0x30A07800, 0xFFF4EBCB);
	/** A clear winter night, through which the fireworks shine a little. */
	private static final Colors NIGHT = new Colors(0xCE0A0C20, 0x4803040E, 0xF2171A38, 0xFFFFFFFF, 0xFFA6ABCF, 0, 0x2AFFFFFF, 0xFF292E58);

	private static final float SIDEBAR = 200;
	private static final float HEADER = 78;
	private static final float FOOTER = 62;
	private static final float MARGIN = 14;
	private static final float RADIUS = 20;
	static final float CARD = 68;
	static final float GAP = 10;
	static final float KEY_ROW = 52;
	private static final long CLOSE_TIME = 150;
	private static final int LONGEST_SEARCH = 30;
	private static final Component OFFLINE = Component.literal("Offline, click here");

	private final long openedAt = Util.getMillis();
	private long closingAt;
	private long pageAt = Util.getMillis() + 60;
	private int pageFrom = 1;
	private final Map<String, Anim> springs = new HashMap<>();
	private float grabX = Float.NaN;
	private float grabY;
	float scroll;
	private float scrollTarget;
	private float maxScroll;
	@Nullable
	private Ripple ripple;
	/** "Turn all off" needs a second click before this time. */
	private long confirmUntil;
	float opacity;
	/** Waiting for the new key that picks up the cat. */
	private boolean askingKey;
	private String query = "";
	/** Whether typing goes into the search bar. */
	private boolean searching;
	/** The module that was right-clicked. */
	@Nullable
	private Module settings;
	private long settingsAt;
	/** Waiting for the new key of the module that was right-clicked. */
	private boolean askingModuleKey;
	@Nullable
	private Option askingOption;

	private final Map<Module.Tab, Page> pages;
	private Page.@Nullable Field typing;
	/** The name of the cat that is on, and which cat that is. */
	private final Page.Field catName = new Page.Field("client.cat.name", NameTags.LONGEST);
	private String catNamed = "";
	/** How far down the settings of one module are, when there are too many for the screen. */
	private float panelScroll;
	private float panelMost;

	public BananaClientScreen() {
		super(BananaOs.text("client"));
		this.pages = Map.of(Module.Tab.PETS, new PetsPage(this), Module.Tab.FRIENDS, new FriendsPage(this), Module.Tab.GIVEAWAYS, new GiveawaysPage(this),
			Module.Tab.MUSIC, new MusicPage(this), Module.Tab.SETTINGS, new SettingsPage(this));
	}

	private static Colors colors() {
		Colors base = ClientSettings.light ? LIGHT : Settings.newYear() ? NIGHT : DARK;
		int accent = ClientSettings.light ? Ui.mix(Ui.mix(HudRenderer.YELLOW, HudRenderer.ORANGE, 0.35F), 0xFF000000, 0.28F) : HudRenderer.YELLOW;
		return new Colors(base.window, base.inner, base.card, base.text, base.muted, accent, base.line, base.tile);
	}

	float spring(String id, float target) {
		return this.springs.computeIfAbsent(id, key -> new Anim()).spring(target);
	}

	// --- opening and closing ---

	@Override
	public void onClose() {
		if (this.closingAt == 0) {
			this.closingAt = Util.getMillis();
			this.search(false);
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
		this.search(false);
		this.type((Page.Field) null);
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

		if (Settings.BLUR.chosen() == 1) {
			Ui.blurBehind();
		}
		Ui.opacity(this.opacity);
		Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, 0x5A000000);
		if (Settings.newYear()) {
			Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, 0x66050818);
			Fireworks.draw(now, Ui.width(), Ui.height(), this.opacity);
			if (y > 44) {
				Component greeting = Fireworks.greeting(LocalDateTime.now());
				float half = Ui.textWidth(Ui.Type.SUBTITLE, greeting) / 2;
				Ui.glow(x + w / 2 - half, y - 26, half * 2, 4, 2, 26, 0xA0050818);
				Ui.centered(Ui.Type.SUBTITLE, greeting, x + w / 2, y - 24, HudRenderer.YELLOW);
			}
		} else if (Settings.LIGHTS.chosen() == 1) {
			Ui.sparks(now, 46, Ui.alpha(HudRenderer.YELLOW, 0.56F));
		}
		Ui.pushScale(x + w / 2, y + h / 2, size);
		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 1400.0);
		Ui.glow(x, y + 10, w, h, RADIUS, 34, 0x70000000);
		Ui.glow(x, y, w, h, RADIUS, 60, Ui.alpha(HudRenderer.YELLOW, 0.13F + 0.08F * pulse));
		Ui.card(x, y, w, h, RADIUS, c.window, Ui.alpha(HudRenderer.YELLOW, 0.3F + 0.15F * pulse));
		if (Settings.LIGHTS.chosen() == 1) {
			this.drawLights(x, y, w, h, now);
		}

		this.draggable("client.move", x, y, w, h, this::move);
		float innerX = x + SIDEBAR;
		float innerW = w - SIDEBAR - MARGIN;
		this.drawSidebar(x, y, h, c, now);
		this.drawPage(innerX, y, innerW, h, c, now);
		this.drawFooter(x, y + h - FOOTER, w, c);
		if (this.settings != null) {
			this.drawSettings(this.settings, x, y, w, h, c, now);
		} else if (OnlineAsk.needed()) {
			this.cover();
			Ui.round(x, y, w, h, RADIUS, 0x90000000);
			OnlineAsk.draw(this, x, y, w, h, c, now);
		}
		Ui.pop();
		Ui.opacity(1F);
	}

	/** Slow, soft lights inside the window. */
	private void drawLights(float x, float y, float w, float h, long now) {
		double t = now / 5200.0;
		float strength = ClientSettings.light ? 0.16F : 0.085F;
		Ui.clip(x + 1, y + 1, w - 2, h - 2);
		Ui.glow(x + w * 0.38F + (float) Math.sin(t) * w * 0.08F, y + h * 0.45F + (float) Math.cos(t * 1.3) * h * 0.06F, 2, 2, 1, h * 0.42F, Ui.alpha(HudRenderer.YELLOW, strength));
		Ui.glow(x + w * 0.7F + (float) Math.cos(t * 0.8) * w * 0.07F, y + h * 0.52F + (float) Math.sin(t * 1.1) * h * 0.06F, 2, 2, 1, h * 0.42F, Ui.alpha(HudRenderer.ORANGE, strength));
		Ui.unclip();
	}

	// --- sidebar ---

	private void drawSidebar(float x, float y, float h, Colors c, long now) {
		float bob = (float) Math.sin(now / 700.0) * 1.6F;
		Ui.glow(x + 24, y + 24 + bob, 22, 22, 11, 20, Ui.alpha(HudRenderer.YELLOW, 0.3F));
		Ui.logo(x + 14, y + 14 + bob, 42, 1F);
		Ui.text(Ui.Type.STRONG, this.title, x + 64, y + 28, c.text);
		Component version = BananaOs.text("client.version", BananaOs.version());
		Ui.text(Ui.Type.CAPTION, version, x + 64, y + 46, c.accent);

		float first = y + HEADER + 6;
		// All of them fit, also in a small window.
		float row = Math.max(28, Math.min(48, (h - HEADER - 6 - FOOTER - 60) / Module.Tab.values().length));
		float high = row - 6;
		float pillY = first + this.spring("tab", ClientSettings.tab.ordinal()) * row;
		Ui.glow(x + 12, pillY, SIDEBAR - 26, high, 12, 14, Ui.alpha(HudRenderer.YELLOW, 0.22F));
		Ui.gradient(x + 12, pillY, SIDEBAR - 26, high, Math.min(12, high / 2), HudRenderer.YELLOW, HudRenderer.ORANGE);
		for (Module.Tab tab : Module.Tab.values()) {
			float rowY = first + tab.ordinal() * row;
			float glow = this.button("client.tab." + tab.name(), tab.title, x + 12, rowY, SIDEBAR - 26, high, () -> this.open(tab));
			// Follows the moving pill, so the text changes colour as it passes.
			float under = Math.max(0F, 1F - Math.abs(pillY - rowY) / 30F);
			if (glow > 0.02F && under < 1F) {
				Ui.round(x + 12, rowY, SIDEBAR - 26, high, Math.min(12, high / 2), Ui.alpha(c.text, 0.08F * glow * (1F - under)));
			}
			float shift = 4 * glow * (1F - under);
			Ui.symbol(tab.symbol, x + 26 + shift, rowY + high / 2 - 9, 18, Ui.over(c.muted, Ui.alpha(DARK_TEXT, under)));
			Ui.text(Ui.Type.STRONG, tab.title, x + 56 + shift, rowY + high / 2, Ui.over(c.text, Ui.alpha(DARK_TEXT, under)));
			int on = 0;
			for (Module module : Modules.ALL) {
				on += module.tab == tab && module.isOn() ? 1 : 0;
			}
			if (on > 0) {
				Component count = Component.literal("" + on);
				float countW = Ui.textWidth(Ui.Type.CAPTION, count) + 12;
				Ui.round(x + SIDEBAR - 24 - countW, rowY + high / 2 - 9, countW, 18, 9, Ui.over(c.tile, Ui.alpha(DARK_TEXT, under)));
				Ui.centered(Ui.Type.CAPTION, count, x + SIDEBAR - 24 - countW / 2, rowY + high / 2, Ui.over(c.accent, Ui.alpha(HudRenderer.YELLOW, under)));
			}
		}

		float bottom = y + h - FOOTER - 52;
		if (bottom < first + Module.Tab.values().length * row) {
			return;
		}
		// The way to the friends server, as nobody sees anybody without it.
		float me = this.button("client.me", Component.literal("Friends server"), x + 12, bottom, SIDEBAR - 26, 46, () -> {
			if (Online.connected()) {
				this.open(Module.Tab.FRIENDS);
			} else {
				OnlineAsk.open();
			}
		});
		Ui.round(x + 12, bottom, SIDEBAR - 26, 46, 12, Ui.alpha(c.text, 0.08F * me));
		Ui.avatar(x + 18, bottom + 6, 34);
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Ui.username(), SIDEBAR - 82), x + 64, bottom + 15, c.text);
		boolean online = Online.connected();
		Ui.text(Ui.Type.CAPTION, online ? BananaOs.text("client.online") : OFFLINE, x + 64, bottom + 32, c.muted);
		if (!online) {
			Ui.round(x + 41, bottom + 31, 9, 9, 4.5F, 0xFF8A8A90);
			return;
		}
		float beat = now % 1800 / 1800F;
		Ui.round(x + 41 + 4.5F - 4.5F - 5 * beat, bottom + 31 - 5 * beat, 9 + 10 * beat, 9 + 10 * beat, 4.5F + 5 * beat, Ui.alpha(0x2FBF5B, 0.5F * (1F - beat)));
		Ui.round(x + 41, bottom + 31, 9, 9, 4.5F, 0xFF2FBF5B);
	}

	private void open(Module.Tab tab) {
		boolean found = this.finding();
		this.query = "";
		if (tab == ClientSettings.tab) {
			if (found) {
				this.startPage();
			}
			return;
		}
		this.pageFrom = tab.ordinal() > ClientSettings.tab.ordinal() ? 1 : -1;
		this.startPage();
		ClientSettings.tab = tab;
		ClientSettings.save();
	}

	private void startPage() {
		this.pageAt = Util.getMillis();
		this.scroll = 0;
		this.scrollTarget = 0;
		this.maxScroll = 0;
		this.askingKey = false;
		this.type((Page.Field) null);
	}

	// --- search ---

	private boolean finding() {
		return !this.query.isBlank();
	}

	/** Starts or stops typing in the search bar. What was typed stays. */
	private void search(boolean on) {
		if (this.searching != on) {
			this.searching = on;
			Compat.typing(this, on);
		}
	}

	private void query(String text) {
		boolean before = this.finding();
		this.query = text;
		if (before != this.finding()) {
			this.startPage();
		}
		this.scrollTarget = 0;
	}

	/** Modules of every tab; those with the text in their name come first. */
	private List<Module> found() {
		String wanted = this.query.trim().toLowerCase(Locale.ROOT);
		List<Module> found = new ArrayList<>();
		List<Module> described = new ArrayList<>();
		for (Module module : Modules.ALL) {
			if (module == Settings.MODULE) {
				continue;
			}
			if (module.name.getString().toLowerCase(Locale.ROOT).contains(wanted)) {
				found.add(module);
			} else if (module.description.getString().toLowerCase(Locale.ROOT).contains(wanted)) {
				described.add(module);
			}
		}
		found.addAll(described);
		return found;
	}

	private void drawSearch(float x, float y, float w, Colors c, long now) {
		Component name = BananaOs.text("client.search");
		float glow = this.button("client.search", name, x, y, w, 36, () -> this.search(true));
		float lit = Math.max(0F, Math.min(1F, this.spring("search", this.searching ? 1F : 0F)));
		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y, w, 36, 11, 10, Ui.alpha(HudRenderer.YELLOW, 0.1F * glow + 0.2F * lit));
		}
		Ui.card(x, y, w, 36, 11, Ui.over(c.card, Ui.alpha(c.text, 0.04F * glow)), Ui.over(Ui.over(c.window, c.line), Ui.alpha(c.accent, 0.3F * glow + 0.7F * lit)));
		Ui.symbol("find", x + 11, y + 10, 16, Ui.over(c.muted, Ui.alpha(c.accent, lit)));
		float textX = x + 35;
		float textW = w - 35 - (this.query.isEmpty() ? 12 : 34);
		float end = textX;
		if (this.query.isEmpty()) {
			if (!this.searching) {
				Ui.text(Ui.Type.BODY, Ui.fit(Ui.Type.BODY, name, textW), textX, y + 18, c.muted);
			}
		} else {
			// The end of a long text matters more than its start.
			String shown = this.query;
			while (shown.length() > 1 && Ui.textWidth(Ui.Type.BODY, Component.literal(shown)) > textW) {
				shown = shown.substring(shown.offsetByCodePoints(0, 1));
			}
			Component text = Component.literal(shown);
			Ui.text(Ui.Type.BODY, text, textX, y + 18, c.text);
			end += Ui.textWidth(Ui.Type.BODY, text) + 1;
			float close = this.button("client.search.clear", BananaOs.text("client.search.clear"), x + w - 31, y + 5, 26, 26, () -> this.query(""));
			Ui.round(x + w - 31, y + 5, 26, 26, 8, Ui.alpha(c.text, 0.1F * close));
			Ui.symbol("close", x + w - 25, y + 11, 14, Ui.over(c.muted, Ui.alpha(c.text, close)));
		}
		if (this.searching && now % 1000 < 550) {
			Ui.rect(end, y + 10, 1.5F, 16, c.accent);
		}
	}

	// --- text on the pages ---

	/** Starts typing into a field, or stops with null. */
	void type(Page.@Nullable Field field) {
		if (this.typing != field) {
			if (field != null) {
				this.search(false);
				this.clearFocus();
			}
			this.typing = field;
			Compat.typing(this, field != null);
		}
	}

	/** A line to type into, 36 high. */
	void drawField(Page.Field field, String hint, float x, float y, float w, Colors c, long now) {
		boolean active = this.typing == field;
		Component name = Component.literal(hint);
		float glow = this.button(field.id, name, x, y, w, 36, () -> this.type(field));
		float lit = this.slide("field." + field.id, active ? 1F : 0F);
		Ui.card(x, y, w, 36, 11, Ui.over(c.card, Ui.alpha(c.text, 0.04F * glow)), Ui.over(Ui.over(c.window, c.line), Ui.alpha(c.accent, 0.3F * glow + 0.7F * lit)));
		String shown = field.text;
		while (shown.length() > 1 && Ui.textWidth(Ui.Type.BODY, Component.literal(shown)) > w - 26) {
			shown = shown.substring(shown.offsetByCodePoints(0, 1));
		}
		float end = x + 12;
		if (!shown.isEmpty()) {
			Ui.text(Ui.Type.BODY, Component.literal(shown), end, y + 18, c.text);
			end += Ui.textWidth(Ui.Type.BODY, Component.literal(shown)) + 1;
		} else if (!active) {
			Ui.text(Ui.Type.BODY, Ui.fit(Ui.Type.BODY, name, w - 24), end, y + 18, c.muted);
		}
		if (active && now % 1000 < 550) {
			Ui.rect(end, y + 10, 1.5F, 16, c.accent);
		}
	}

	private static void append(Page.Field field, String text) {
		if (field.text.length() + text.length() <= field.longest) {
			field.text += text;
		}
	}

	private void fieldKey(Page.Field field, KeyEvent event) {
		if (event.isEscape()) {
			this.type((Page.Field) null);
		} else if (event.key() == InputConstants.KEY_BACKSPACE) {
			field.text = event.hasControlDown() || field.text.isEmpty() ? "" : field.text.substring(0, field.text.offsetByCodePoints(field.text.length(), -1));
		} else if (event.isPaste()) {
			this.minecraft.keyboardHandler.getClipboard().codePoints().filter(letter -> letter >= ' ' && letter != 127).limit(field.longest).forEach(letter -> append(field, Character.toString(letter)));
		} else if (event.isConfirmation()) {
			this.type((Page.Field) null);
			if (field.enter != null) {
				field.enter.run();
			}
		}
	}

	// --- pages ---

	/** How far something on the page has appeared; later ones follow a moment after the first. */
	float appeared(long now, int order) {
		return Ui.easeOut((now - this.pageAt - order * 32L) / 300F);
	}

	private void drawPage(float x, float y, float w, float h, Colors c, long now) {
		Module.Tab tab = ClientSettings.tab;
		float title = this.appeared(now, 0);
		Ui.opacity(this.opacity * title);
		List<Module> found = this.finding() ? this.found() : null;
		Component name = found != null ? BananaOs.text("client.search.results") : tab.title;
		Component description = found != null ? BananaOs.text("client.search.count", found.size()) : tab.description;
		float searchW = Math.min(230, w * 0.46F);
		float titleW = w - searchW - 20;
		Ui.text(Ui.Type.SUBTITLE, Ui.fit(Ui.Type.SUBTITLE, name, titleW), x + 4, y + 30 + (1F - title) * 10 * this.pageFrom, c.text);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, description, titleW), x + 4, y + 53 + (1F - title) * 16 * this.pageFrom, c.muted);
		Ui.opacity(this.opacity);
		this.drawSearch(x + w - searchW, y + 22, searchW, c, now);

		float pageY = y + HEADER;
		float pageH = h - HEADER - FOOTER;
		Ui.round(x, pageY, w, pageH, 12, c.inner);
		if (found != null && found.isEmpty()) {
			Ui.symbol("find", x + w / 2 - 16, pageY + pageH / 2 - 40, 32, Ui.fade(c.muted, 0.7F));
			Ui.centered(Ui.Type.STRONG, BananaOs.text("client.search.nothing"), x + w / 2, pageY + pageH / 2 + 10, c.muted);
		} else if (found != null) {
			this.drawModules(found, x, pageY, w, pageH, c, now);
		} else if (tab == Module.Tab.COSMETICS) {
			this.drawCosmetics(x, pageY, w, pageH, c, now);
		} else if (this.pages.containsKey(tab)) {
			this.pages.get(tab).draw(x, pageY, w, pageH, c, now);
		} else {
			this.drawModules(of(tab), x, pageY, w, pageH, c, now);
		}
		Ui.opacity(this.opacity);
		Ui.stroke(x, pageY, w, pageH, 12, c.line);
	}

	private static List<Module> of(Module.Tab tab) {
		return Modules.ALL.stream().filter(module -> module.tab == tab).toList();
	}

	/** A light under the mouse. */
	void spotlight(float x, float y, float w, float h) {
		if (this.mouseX >= x && this.mouseX < x + w && this.mouseY >= y && this.mouseY < y + h) {
			Ui.glow(this.mouseX - 1, this.mouseY - 1, 2, 2, 1, 120, Ui.alpha(HudRenderer.YELLOW, ClientSettings.light ? 0.2F : 0.1F));
		}
	}

	private void drawModules(List<Module> modules, float x, float y, float w, float h, Colors c, long now) {
		int columns = w > 500 ? 2 : 1;
		float cardW = (w - 24 - GAP * (columns - 1)) / columns;
		int rows = (modules.size() + columns - 1) / columns;
		this.startScroll(x, y, w, h, rows * (CARD + GAP) - GAP + 24);
		for (int i = 0; i < modules.size(); i++) {
			float cardY = y + 12 + i / columns * (CARD + GAP) - this.scroll;
			if (cardY + CARD > y - 20 && cardY < y + h + 20) {
				this.drawCard(modules.get(i), x + 12 + i % columns * (cardW + GAP), cardY, cardW, CARD, this.appeared(now, i + 1), c, now);
			}
		}
		this.endScroll(x, y, w, h, c);
	}

	/** Starts a part of the page that scrolls; everything in it goes up by {@link #scroll}. */
	void startScroll(float x, float y, float w, float h, float contentHeight) {
		this.maxScroll = Math.max(0, contentHeight - h);
		this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget));
		this.scroll += (this.scrollTarget - this.scroll) * Ui.approach(this.frameTime, 70F);
		if (Math.abs(this.scrollTarget - this.scroll) < 0.4F) {
			this.scroll = this.scrollTarget;
		}
		Ui.clip(x + 1, y + 1, w - 2, h - 2);
		this.clipAreas(x, y + 1, w, h - 2);
		this.spotlight(x, y, w, h);
	}

	/** Ends it and draws the scroll bar. */
	void endScroll(float x, float y, float w, float h, Colors c) {
		this.unclipAreas();
		Ui.unclip();
		Ui.opacity(this.opacity);
		if (this.maxScroll > 0) {
			float track = h - 20;
			float thumb = Math.max(30, track * h / (h + this.maxScroll));
			Ui.round(x + w - 8, y + 10 + (track - thumb) * this.scroll / this.maxScroll, 4, thumb, 2, Ui.fade(c.muted, 0.6F));
			this.draggable("client.scroll", x + w - 12, y, 12, h, (mouseX, mouseY) -> {
				this.scrollTarget = (mouseY - y - 10 - thumb / 2) / (track - thumb) * this.maxScroll;
			});
		}
	}

	void drawCard(Module module, float x, float y, float w, float h, float appeared, Colors c, long now) {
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
			Ui.glow(x, y + 2, w, h, 12, 8 + 6 * glow, Ui.alpha(HudRenderer.YELLOW, 0.1F * lit + 0.14F * glow));
		}
		int fill = Ui.over(Ui.over(c.card, Ui.alpha(HudRenderer.YELLOW, lit * (ClientSettings.light ? 0.22F : 0.09F))), Ui.alpha(c.text, 0.04F * glow));
		Ui.card(x, y, w, h, 12, fill, Ui.over(Ui.over(c.window, c.line), Ui.alpha(c.accent, 0.65F * lit + 0.2F * glow)));

		if (this.ripple != null && this.ripple.id.equals(module.id)) {
			float age = (now - this.ripple.at) / 480F;
			if (age < 1F) {
				float reach = Ui.easeOut(age) * w;
				Ui.clip(x + 3, y + 3, w - 6, h - 6);
				Ui.round(x + this.ripple.x - reach, y + this.ripple.y - reach, reach * 2, reach * 2, reach, Ui.alpha(HudRenderer.YELLOW, 0.2F * (1F - age)));
				Ui.unclip();
			}
		}

		float tile = 40;
		float tileY = y + (h - tile) / 2;
		float pop = this.spring("pop." + module.id, 1F);
		Ui.pushScale(x + 14 + tile / 2, tileY + tile / 2, pop + 0.05F * glow);
		Ui.round(x + 14, tileY, tile, tile, 11, c.tile);
		if (lit > 0.01F) {
			Ui.gradient(x + 14, tileY, tile, tile, 11, Ui.alpha(HudRenderer.YELLOW, lit), Ui.alpha(HudRenderer.ORANGE, lit));
		}
		Ui.symbol(module.symbol, x + 14 + (tile - 22) / 2, tileY + (tile - 22) / 2, 22, Ui.over(c.accent, Ui.alpha(DARK_TEXT, lit)));
		Ui.pop();

		float textW = w - 68 - 64;
		if (module.key != 0) {
			Component key = Ui.fit(Ui.Type.CAPTION, Compat.key(module.key).getDisplayName(), w * 0.22F);
			float keyW = Math.max(22, Ui.textWidth(Ui.Type.CAPTION, key) + 12);
			float keyX = x + w - 64 - keyW;
			Ui.card(keyX, y + h / 2 - 10, keyW, 20, 6, c.tile, c.line);
			Ui.centered(Ui.Type.CAPTION, key, keyX + keyW / 2, y + h / 2, c.accent);
			textW -= keyW + 8;
		}
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, module.name, textW), x + 68, y + h / 2 - 9, c.text);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, module.description, textW), x + 68, y + h / 2 + 11, c.muted);
		drawToggle(x + w - 56, y + h / 2 - 11, slide, glow);
	}

	/** @param on 0 for off and 1 for on; goes past the end for a moment when it bounces */
	static void drawToggle(float x, float y, float on, float glow) {
		float lit = Math.max(0F, Math.min(1F, on));
		if (lit > 0.02F) {
			Ui.glow(x, y, 42, 22, 11, 9, Ui.alpha(HudRenderer.YELLOW, 0.3F * lit));
		}
		Ui.round(x, y, 42, 22, 11, ClientSettings.light ? 0xFFCFC7AE : 0xFF3A3A40);
		if (lit > 0.01F) {
			Ui.gradient(x, y, 42, 22, 11, Ui.alpha(HudRenderer.YELLOW, lit), Ui.alpha(HudRenderer.ORANGE, lit));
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
		String cat = NameTags.yourCat();
		float nameH = cat.isEmpty() ? 0 : 36 + GAP;
		float cardH = Math.max(46, Math.min(84, (h - 64 - KEY_ROW - GAP - nameH) / modules.size() - GAP));
		Ui.clip(x + 1, y + 1, w - 2, h - 2);
		this.spotlight(x, y, w, h);
		for (int i = 0; i < modules.size(); i++) {
			this.drawCard(modules.get(i), x + 12, y + 12 + i * (cardH + GAP), cardW, cardH, this.appeared(now, i + 1), c, now);
		}
		float keyY = y + 12 + modules.size() * (cardH + GAP);
		this.drawCatKey(x + 12, keyY, cardW, this.appeared(now, modules.size() + 1), c);
		if (!cat.isEmpty()) {
			Ui.opacity(this.opacity * this.appeared(now, modules.size() + 2));
			this.catNamed = this.nameField(this.catName, "cat", cat, this.catNamed, "Give your cat a name", x + 12, keyY + KEY_ROW + GAP, cardW, c, now);
			keyY += nameH;
		}
		Ui.unclip();
		float appeared = this.appeared(now, 3);
		Ui.opacity(this.opacity * appeared);
		float noteY = keyY + KEY_ROW + GAP + 6;
		if (noteY + 28 < y + h) {
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text("client.cosmetics.cat"), cardW - 8), x + 16, noteY, c.muted);
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text(Online.connected() ? "client.cosmetics.all" : "client.cosmetics.you"), cardW - 8), x + 16, noteY + 18, c.muted);
		}
		if (!wide) {
			return;
		}
		float left = x + w - 12 - previewW;
		float top = y + 12;
		float high = h - 24;
		Ui.card(left, top, previewW, high, 12, c.card, c.line);
		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 900.0);
		Ui.glow(left + previewW / 2 - 1, top + high * 0.55F, 2, 2, 1, Math.min(previewW, high) * 0.45F, Ui.alpha(HudRenderer.YELLOW, 0.2F + 0.1F * pulse));
		// The game draws the player by itself, so it can't fade or grow along with the window.
		if (this.minecraft.player != null && this.opacity > 0.98F && now - this.openedAt > 260 && appeared > 0.6F) {
			Ui.player(left + 2, top + 2, previewW - 4, high - 4, this.mouseX, this.mouseY, this.minecraft.player);
		}
	}

	/** A line for the name of a cat or a pet. What is typed is its name right away. Returns which one it was about. */
	String nameField(Page.Field field, String what, String id, String before, String hint, float x, float y, float w, Colors c, long now) {
		if (!id.equals(before)) {
			field.text = NameTags.given(what, id);
		} else if (!field.text.strip().equals(NameTags.given(what, id))) {
			NameTags.give(what, id, field.text);
		}
		this.drawField(field, hint, x, y, w, c, now);
		return id;
	}

	/** Shows the key that picks up the cat, and asks for another one when it is clicked. */
	private void drawCatKey(float x, float y, float w, float appeared, Colors c) {
		this.drawKey("client.cat.key", BananaOs.text("client.cat.key"), ClientSettings.catKey, this.askingKey, x, y, w, appeared, c, () -> this.askingKey = !this.askingKey, null);
	}

	/** @param clear takes the key away, or null when there always has to be one */
	void drawKey(String id, Component name, int number, boolean asking, float x, float y, float w, float appeared, Colors c, Runnable click, @Nullable Runnable clear) {
		float glow = this.button(id, name, x, y, w, KEY_ROW, click);
		float lit = Math.max(0F, Math.min(1F, this.spring("asking." + id, asking ? 1F : 0F)));
		Ui.opacity(this.opacity * appeared);
		float rowY = y;
		y += (1F - appeared) * 22 - 2 * glow;
		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y + 2, w, KEY_ROW, 12, 8 + 6 * glow, Ui.alpha(HudRenderer.YELLOW, 0.1F * lit + 0.14F * glow));
		}
		Ui.card(x, y, w, KEY_ROW, 12, Ui.over(c.card, Ui.alpha(c.text, 0.04F * glow)), Ui.over(Ui.over(c.window, c.line), Ui.alpha(c.accent, 0.65F * lit + 0.2F * glow)));

		Component key = asking ? Component.literal("...") : number == 0 ? BananaOs.text("client.settings.key.none") : Compat.key(number).getDisplayName();
		key = Ui.fit(Ui.Type.STRONG, key, w * 0.4F);
		float keyW = Math.max(32, Ui.textWidth(Ui.Type.STRONG, key) + 20);
		float keyX = x + w - 14 - keyW;
		float keyY = y + (KEY_ROW - 30) / 2;
		float textW = keyX - x - 26;
		if (clear != null && number != 0) {
			float clearX = keyX - 32;
			float close = this.button(id + ".clear", BananaOs.text("client.settings.key.clear"), clearX, rowY + KEY_ROW / 2 - 13, 26, 26, clear);
			Ui.round(clearX, y + KEY_ROW / 2 - 13, 26, 26, 8, Ui.alpha(c.text, 0.1F * close));
			Ui.symbol("close", clearX + 6, y + KEY_ROW / 2 - 7, 14, Ui.over(c.muted, Ui.alpha(c.text, close)));
			textW -= 32;
		}
		Component hint = BananaOs.text(asking ? clear == null ? "client.cat.press" : "client.settings.key.press" : "client.cat.change");
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, name, textW), x + 14, y + KEY_ROW / 2 - 9, c.text);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, hint, textW), x + 14, y + KEY_ROW / 2 + 11, c.muted);
		Ui.pushScale(keyX + keyW / 2, keyY + 15, 1F + 0.05F * glow + (asking ? 0.05F * (float) Math.sin(Util.getMillis() / 160.0) : 0F));
		if (number == 0 && !asking) {
			Ui.card(keyX, keyY, keyW, 29, 8, c.tile, c.line);
			Ui.centered(Ui.Type.STRONG, key, keyX + keyW / 2, keyY + 14.5F, c.muted);
		} else {
			Ui.gradient(keyX, keyY + 2, keyW, 28, 8, 0xFFB98A00, 0xFFB96A00);
			Ui.gradient(keyX, keyY, keyW, 27, 8, HudRenderer.YELLOW, HudRenderer.ORANGE);
			Ui.centered(Ui.Type.STRONG, key, keyX + keyW / 2, keyY + 13.5F, DARK_TEXT);
		}
		Ui.pop();
	}

	// --- settings of one module ---

	@Override
	protected void clickedRight(String id) {
		Page page = this.pages.get(ClientSettings.tab);
		if (page != null && !this.finding() && this.settings == null && this.closingAt == 0) {
			page.clickedRight(id);
		}
		if (this.settings != null || this.closingAt != 0 || !id.startsWith("client.module.")) {
			return;
		}
		for (Module module : Modules.ALL) {
			if (id.equals("client.module." + module.id)) {
				this.search(false);
				this.askingKey = false;
				this.askingModuleKey = false;
				this.askingOption = null;
				this.settings = module;
				this.settingsAt = Util.getMillis();
				this.panelScroll = 0;
			}
		}
	}

	private void closeSettings() {
		this.settings = null;
		this.askingModuleKey = false;
		this.askingOption = null;
	}

	private static float widest(Option option) {
		float widest = 0;
		for (Component choice : option.choices) {
			widest = Math.max(widest, Ui.textWidth(Ui.Type.CAPTION, choice));
		}
		return widest;
	}

	/** Whether the name and the choices fit next to each other. */
	private static boolean oneLine(Option option, float w) {
		return Ui.textWidth(Ui.Type.STRONG, option.name) + 16 + (widest(option) + 20) * option.choices.length <= w;
	}

	static float optionHeight(Option option, float w) {
		return option.isKey ? KEY_ROW + 8 : option.choices.length == 0 ? 50 : oneLine(option, w) ? 42 : 62;
	}

	private void drawSettings(Module module, float x, float y, float w, float h, Colors c, long now) {
		float opened = Ui.easeOut((now - this.settingsAt) / 170F);
		float panelW = Math.min(390, w - 24);
		float innerW = panelW - 32;
		float panelH = 70 + KEY_ROW + 14 + 12;
		float all = 0;
		for (Option option : module.options) {
			all += optionHeight(option, innerW);
		}
		boolean resets = !module.options.isEmpty();
		panelH += resets ? 44 : 0;
		// Too many for the screen scroll.
		float room = Math.min(all, Math.max(100, Ui.height() - 24 - panelH));
		panelH += room;
		this.panelMost = Math.max(0, all - room);
		this.panelScroll = Math.max(0, Math.min(this.panelMost, this.panelScroll));
		float scrolled = this.slide("client.settings.scroll", this.panelScroll);
		// The window may be partly off the screen, but this never is.
		float left = Math.max(8, Math.min(Ui.width() - panelW - 8, x + (w - panelW) / 2));
		float top = Math.max(8, Math.min(Ui.height() - panelH - 8, y + (h - panelH) / 2));

		// A click next to it closes it.
		this.draggable("client.settings.outside", 0, 0, Ui.width() + 1, Ui.height() + 1, (mouseX, mouseY) -> this.closeSettings());
		this.solid(left, top, panelW, panelH);
		Ui.opacity(this.opacity * opened);
		Ui.round(x, y, w, h, RADIUS, 0x90000000);
		top += (1F - opened) * 18;
		Ui.glow(left, top + 8, panelW, panelH, 16, 28, 0x80000000);
		Ui.glow(left, top, panelW, panelH, 16, 34, Ui.alpha(HudRenderer.YELLOW, 0.16F));
		Ui.card(left, top, panelW, panelH, 16, 0xFF000000 | c.window, Ui.alpha(HudRenderer.YELLOW, 0.45F));

		float inner = left + 16;
		float on = this.spring("on." + module.id, module.isOn() ? 1F : 0F);
		float lit = Math.max(0F, Math.min(1F, on));
		Ui.round(inner, top + 16, 40, 40, 11, c.tile);
		if (lit > 0.01F) {
			Ui.gradient(inner, top + 16, 40, 40, 11, Ui.alpha(HudRenderer.YELLOW, lit), Ui.alpha(HudRenderer.ORANGE, lit));
		}
		Ui.symbol(module.symbol, inner + 9, top + 25, 22, Ui.over(c.accent, Ui.alpha(DARK_TEXT, lit)));
		float closeX = left + panelW - 14 - 28;
		float close = this.button("client.settings.close", BananaOs.text("window.close"), closeX, top + 22, 28, 28, this::closeSettings);
		Ui.round(closeX, top + 22, 28, 28, 8, Ui.alpha(c.text, 0.12F * close));
		Ui.symbol("close", closeX + 7, top + 29, 14, Ui.over(c.muted, Ui.alpha(c.text, close)));
		float toggleX = closeX - 10 - 42;
		float glow = this.button("client.settings.on", module.name, toggleX - 4, top + 20, 50, 32, () -> {
			module.set(!module.isOn());
			this.springs.computeIfAbsent("pop." + module.id, key -> new Anim()).jump(1.3F);
		});
		drawToggle(toggleX, top + 25, on, glow);
		float textX = inner + 52;
		float textW = toggleX - 10 - textX;
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, module.name, textW), textX, top + 27, c.text);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, module.description, textW), textX, top + 47, c.muted);

		float rowY = top + 70;
		Component keyName = module.holdsKey ? BananaOs.text("client.settings.hold", module.name.getString().toLowerCase(Locale.ROOT)) : BananaOs.text("client.settings.toggle");
		this.drawKey("client.settings.key", keyName, module.key, this.askingModuleKey, inner, rowY, innerW, opened, c, () -> {
			this.askingOption = null;
			this.askingModuleKey = !this.askingModuleKey;
		}, () -> this.setKey(module, 0));
		rowY += KEY_ROW + 14;
		float optionsY = rowY;
		if (this.panelMost > 0) {
			Ui.clip(left + 1, optionsY, panelW - 2, room);
			this.clipAreas(left, optionsY, panelW, room);
			rowY -= scrolled;
		}
		for (Option option : module.options) {
			if (option.isKey) {
				this.drawKey("client.option." + option.id, option.name, option.key(), this.askingOption == option, inner, rowY, innerW, opened, c, () -> {
					this.askingModuleKey = false;
					this.askingOption = this.askingOption == option ? null : option;
				}, () -> {
					this.askingOption = null;
					option.setKey(0);
					ClientSettings.save();
				});
			} else if (option.choices.length == 0) {
				this.drawNumber(option, inner, rowY, innerW, c);
			} else {
				this.drawChoices(option, inner, rowY, innerW, c);
			}
			rowY += optionHeight(option, innerW);
		}
		if (this.panelMost > 0) {
			this.unclipAreas();
			Ui.unclip();
			float thumb = Math.max(24, room * room / all);
			Ui.round(left + panelW - 8, optionsY + (room - thumb) * scrolled / this.panelMost, 4, thumb, 2, Ui.fade(c.muted, 0.6F));
		}
		rowY = optionsY + room;
		if (resets) {
			this.pill("client.settings.reset", BananaOs.text("client.edit.reset"), left + panelW - 16, rowY + 2, false, c, () -> {
				module.options.forEach(Option::reset);
				ClientSettings.save();
			});
		}
		Ui.opacity(this.opacity);
	}

	private void setKey(Module module, int key) {
		module.key = key;
		this.askingModuleKey = false;
		ClientSettings.save();
	}

	void drawNumber(Option option, float x, float y, float w, Colors c) {
		String id = "client.option." + option.id;
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, option.name, w - 70), x, y + 10, c.text);
		Ui.right(Ui.Type.STRONG, option.shown(), x + w, y + 10, c.accent);
		float from = x + 8;
		float wide = w - 16;
		float middle = y + 31;
		this.draggable(id, x, middle - 12, w, 24, (mouseX, mouseY) -> {
			float share = Math.max(0F, Math.min(1F, (mouseX - from) / wide));
			option.set(option.min + share * (option.max - option.min));
			ClientSettings.save();
		});
		float glow = this.slide("knob." + id, this.isHovered(id) ? 1F : 0F);
		float share = this.slide("share." + id, (option.get() - option.min) / (option.max - option.min));
		Ui.round(from, middle - 2.5F, wide, 5, 2.5F, ClientSettings.light ? 0xFFDDD3B4 : 0xFF3A3A40);
		if (wide * share >= 5) {
			Ui.gradient(from, middle - 2.5F, wide * share, 5, 2.5F, HudRenderer.YELLOW, HudRenderer.ORANGE);
		}
		float knob = from + wide * share;
		float dot = 7.5F + 1.5F * glow;
		Ui.glow(knob - dot, middle - dot, dot * 2, dot * 2, dot, 8, Ui.alpha(HudRenderer.YELLOW, 0.25F + 0.3F * glow));
		Ui.round(knob - dot, middle - dot, dot * 2, dot * 2, dot, HudRenderer.ORANGE);
		Ui.round(knob - dot + 2.5F, middle - dot + 2.5F, dot * 2 - 5, dot * 2 - 5, dot - 2.5F, Ui.WHITE);
	}

	void drawChoices(Option option, float x, float y, float w, Colors c) {
		boolean oneLine = oneLine(option, w);
		int count = option.choices.length;
		float each = oneLine ? widest(option) + 20 : w / count;
		float left = oneLine ? x + w - each * count : x;
		float top = oneLine ? y + 6 : y + 24;
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, option.name, w), x, oneLine ? y + 20 : y + 10, c.text);
		Ui.round(left, top, each * count, 28, 9, ClientSettings.light ? c.tile : 0xFF26262B);
		float at = this.spring("choice." + option.id, option.chosen());
		float side = Math.max(0F, Math.min(count - 1F, at));
		Ui.gradient(left + 2 + each * side, top + 2, each - 4, 24, 7, HudRenderer.YELLOW, HudRenderer.ORANGE);
		for (int i = 0; i < count; i++) {
			int choice = i;
			float glow = this.button("client.option." + option.id + "." + i, option.choices[i], left + each * i, top, each, 28, () -> {
				option.set(choice);
				ClientSettings.save();
			});
			float under = Math.max(0F, 1F - Math.abs(side - i));
			Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, option.choices[i], each - 4), left + each * (i + 0.5F), top + 14, Ui.over(Ui.over(c.muted, Ui.alpha(c.text, glow)), Ui.alpha(DARK_TEXT, under)));
		}
	}

	// --- footer ---

	private void drawFooter(float x, float y, float w, Colors c) {
		Component mode = BananaOs.text("client.light");
		float textWidth = Ui.textWidth(Ui.Type.STRONG, mode);
		float glow = this.button("client.light", mode, x + 12, y + 15, textWidth + 68, 32, () -> {
			Settings.THEME.set(ClientSettings.light ? Settings.DARK : Settings.WHITE);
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
	float pill(String id, Component name, float right, float y, boolean filled, Colors c, Runnable click) {
		float w = Ui.textWidth(Ui.Type.STRONG, name) + 32;
		float x = right - w;
		float glow = this.button(id, name, x, y, w, 36, click);
		Ui.pushScale(x + w / 2, y + 18, 1F + 0.035F * glow);
		if (filled) {
			Ui.glow(x, y, w, 36, 11, 12, Ui.alpha(HudRenderer.YELLOW, 0.16F + 0.24F * glow));
			Ui.gradient(x, y, w, 36, 11, Ui.over(HudRenderer.YELLOW, Ui.alpha(0xFFFFFF, 0.2F * glow)), Ui.over(HudRenderer.ORANGE, Ui.alpha(0xFFFFFF, 0.2F * glow)));
		} else {
			Ui.card(x, y, w, 36, 11, Ui.over(c.card, Ui.alpha(c.text, 0.12F * glow)), c.line);
		}
		Ui.centered(Ui.Type.STRONG, name, x + w / 2, y + 18, filled ? DARK_TEXT : c.text);
		Ui.pop();
		return x;
	}

	// --- moving and keys ---

	/** Whether the next key belongs to this menu, as part of a search or as a new key for something. */
	public boolean isTyping() {
		return this.askingKey || this.askingModuleKey || this.askingOption != null || this.searching || this.typing != null;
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

	/** A click anywhere else ends the typing, but the search stays. */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.searching && !this.isHovered("client.search") && !this.isHovered("client.search.clear")) {
			this.search(false);
		}
		if (this.typing != null && !this.isHovered(this.typing.id)) {
			this.type((Page.Field) null);
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (this.typing != null && event.isAllowedChatCharacter()) {
			append(this.typing, event.codepointAsString());
			return true;
		}
		if (!this.searching || !event.isAllowedChatCharacter()) {
			return false;
		}
		this.clearFocus();
		this.type(event.codepointAsString());
		return true;
	}

	private void type(String text) {
		if (this.query.length() < LONGEST_SEARCH) {
			this.query(this.query + text);
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (this.settings != null) {
			this.panelScroll = Math.max(0, Math.min(this.panelMost, this.panelScroll - (float) vertical * 50));
			return true;
		}
		this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget - (float) vertical * (CARD + GAP)));
		return true;
	}

	@Override
	protected boolean onKey(KeyEvent event) {
		if (this.askingKey || this.askingModuleKey || this.askingOption != null) {
			this.setAskedKey(event);
			return true;
		}
		if (this.typing != null) {
			this.fieldKey(this.typing, event);
			return true;
		}
		if (this.settings != null) {
			if (event.isEscape()) {
				this.closeSettings();
			}
			return true;
		}
		if (event.isEscape() && (this.searching || !this.query.isEmpty())) {
			this.query("");
			this.search(false);
			return true;
		}
		if (this.searching) {
			this.searchKey(event);
			return true;
		}
		if (event.isEscape()) {
			this.onClose();
			return true;
		}
		return false;
	}

	private void setAskedKey(KeyEvent event) {
		// Right shift always belongs to this menu, and some keys have no number.
		if (!event.isEscape() && (event.key() <= 0 || event.key() == InputConstants.KEY_RSHIFT)) {
			return;
		}
		if (this.askingKey) {
			this.askingKey = false;
			if (!event.isEscape()) {
				ClientSettings.catKey = event.key();
				ClientSettings.save();
			}
			return;
		}
		boolean clear = event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE;
		if (this.askingOption != null) {
			if (!event.isEscape()) {
				this.askingOption.setKey(clear ? 0 : event.key());
				ClientSettings.save();
			}
			this.askingOption = null;
			return;
		}
		this.askingModuleKey = false;
		if (this.settings != null && !event.isEscape()) {
			this.setKey(this.settings, clear ? 0 : event.key());
		}
	}

	private void searchKey(KeyEvent event) {
		if (event.key() == InputConstants.KEY_BACKSPACE) {
			if (event.hasControlDown()) {
				this.query("");
			} else if (!this.query.isEmpty()) {
				this.query(this.query.substring(0, this.query.offsetByCodePoints(this.query.length(), -1)));
			}
		} else if (event.isPaste()) {
			this.minecraft.keyboardHandler.getClipboard().codePoints().filter(letter -> letter >= ' ' && letter != 127).limit(LONGEST_SEARCH).forEach(letter -> this.type(Character.toString(letter)));
		} else if (event.isConfirmation()) {
			this.search(false);
		}
	}
}

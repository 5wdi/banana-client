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
import com.bananaos.client.LiveChat;
import com.bananaos.client.Online;
import com.bananaos.client.Option;
import com.bananaos.client.Rank;
import com.bananaos.client.Settings;
import com.bananaos.client.Toasts;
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
	private static final Colors EVENING = new Colors(0xF52A1230, 0x59140618, 0xFF3A1B40, 0xFFFFF3EA, 0xFFCBA4BA, 0, 0x2CFFC9A0, 0xFF532A52);

	private static final float SIDEBAR = 200;
	private static final float HEADER = 78;
	private static final float FOOTER = 62;
	private static final float MARGIN = 14;
	private static final float RADIUS = 20;
	static final float CARD = 68;
	static final float GAP = 10;
	static final float KEY_ROW = 52;
	private static final float HEADING = 30;
	private static final float SWATCH = 36;
	private static final float SMALLEST_W = 560;
	private static final float SMALLEST_H = 400;
	private static final float BIGGEST_W = 1500;
	private static final float BIGGEST_H = 1000;
	/** How close the window gets to the edge of the screen. */
	private static final float EDGE = 6;
	/** How big the corners are that make it bigger or smaller. */
	private static final float CORNER = 18;
	private static final float OPEN_TIME = 340F;
	private static final long CLOSE_TIME = 190;
	/** The banana that comes before the menu, and the greeting after it. */
	private static final long INTRO_TIME = 1500;
	private static final long GREETING_TIME = 2300;
	private static boolean greeted;
	private static final int LONGEST_SEARCH = 30;
	private static final Component OFFLINE = Component.literal("Offline, click here");

	private long openedAt = Util.getMillis();
	private final boolean greets;
	private long closingAt;
	private long pageAt = Util.getMillis() + 60;
	private int pageFrom = 1;
	private final Map<String, Anim> springs = new HashMap<>();
	/** Where the window is on the screen right now. */
	private float windowX;
	private float windowY;
	private float windowW;
	private float windowH;
	/** The corner that stays where it is while another one is dragged, and how far from it the mouse is. */
	private float @Nullable [] pinned;
	private float grabX = Float.NaN;
	private float grabY;
	float scroll;
	private float scrollTarget;
	private float maxScroll;
	private boolean keepsEnd;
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
	/** How far down the settings of one module are, when there are too many for the screen. */
	private float panelScroll;
	private float panelMost;

	public BananaClientScreen() {
		super(BananaOs.text("client"));
		int welcome = Settings.WELCOME.chosen();
		this.greets = welcome == 3 || welcome == 2 && !greeted || welcome == 1 && ClientSettings.pick("welcomed").isEmpty();
		if (this.greets) {
			greeted = true;
			ClientSettings.pick("welcomed", "yes");
			this.openedAt += INTRO_TIME;
			this.pageAt += INTRO_TIME;
		}
		this.pages = Map.of(Module.Tab.CHAT, new ChatPage(this), Module.Tab.PETS, new PetsPage(this), Module.Tab.FRIENDS, new FriendsPage(this), Module.Tab.GIVEAWAYS, new GiveawaysPage(this),
			Module.Tab.MUSIC, new MusicPage(this), Module.Tab.SETTINGS, new SettingsPage(this));
	}

	private static Colors colors() {
		Colors base = ClientSettings.light ? LIGHT : Settings.newYear() ? NIGHT : Settings.THEME.chosen() == Settings.SUNSET ? EVENING : DARK;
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

	/** Starts quickly and lands very softly. */
	private static float settle(float t) {
		float left = 1F - Math.min(1F, Math.max(0F, t));
		return 1F - left * left * left * left;
	}

	private static float soft(float t) {
		float x = Math.min(1F, Math.max(0F, t));
		return x * x * (3F - 2F * x);
	}

	/** Puts the window where it was left, but always all of it on the screen. */
	private void place() {
		float mostW = Ui.width() - 2 * EDGE;
		float mostH = Ui.height() - 2 * EDGE;
		this.windowW = Math.min(mostW, Math.max(SMALLEST_W, Math.min(BIGGEST_W, ClientSettings.windowW)));
		this.windowH = Math.min(mostH, Math.max(SMALLEST_H, Math.min(BIGGEST_H, ClientSettings.windowH)));
		float sideways = (mostW - this.windowW) / 2;
		float upDown = (mostH - this.windowH) / 2;
		ClientSettings.windowX = Math.max(-sideways, Math.min(sideways, ClientSettings.windowX));
		ClientSettings.windowY = Math.max(-upDown, Math.min(upDown, ClientSettings.windowY));
		this.windowX = (Ui.width() - this.windowW) / 2 + ClientSettings.windowX;
		this.windowY = (Ui.height() - this.windowH) / 2 + ClientSettings.windowY;
	}

	/** Only a banana in the middle of the screen, which comes and goes before the menu does. */
	private void drawIntro(long now) {
		float t = 1F - (this.openedAt - now) / (float) INTRO_TIME;
		float shown = soft(t / 0.32F) * (1F - soft((t - 0.72F) / 0.28F));
		Ui.opacity(1F);
		Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, Ui.alpha(0, 0.36F * soft(t / 0.32F)));
		float size = 120 * (0.82F + 0.18F * settle(t / 0.4F) + 0.1F * soft((t - 0.72F) / 0.28F));
		float x = Ui.width() / 2;
		float y = Ui.height() / 2 - 4 * (float) Math.sin(t * Math.PI);
		Ui.opacity(shown);
		Ui.glow(x - 2, y - 2, 4, 4, 2, 150, Ui.alpha(HudRenderer.YELLOW, 0.3F));
		Ui.logo(x - size / 2, y - size / 2, size, shown);
		Ui.opacity(1F);
	}

	/** "Welcome" over the menu, right after it opened. */
	private void drawGreeting(float x, float y, float w, float h, Colors c, long now) {
		float age = now - this.openedAt - 160;
		if (!this.greets || age < 0 || age > GREETING_TIME) {
			return;
		}
		float gone = soft((age - GREETING_TIME + 520) / 520);
		float shown = soft(age / 320) * (1F - gone);
		Ui.opacity(this.opacity * shown);
		Ui.round(x, y, w, h, RADIUS, Ui.alpha(c.window, 0.86F));
		float centerX = x + w / 2;
		float centerY = y + h / 2 + 18 * (1F - settle(age / 520)) - 22 * gone;
		Ui.glow(centerX - 60, centerY - 40, 120, 40, 20, 110, Ui.alpha(HudRenderer.YELLOW, 0.2F));
		Ui.logo(centerX - 38, centerY - 78 + 3 * (float) Math.sin(age / 260), 76, this.opacity * shown);
		Ui.centered(Ui.Type.BODY, Component.literal("Welcome"), centerX, centerY + 20, c.muted);
		Ui.centered(Ui.Type.TITLE, Ui.fit(Ui.Type.TITLE, Ui.username(), w - 40), centerX, centerY + 46, c.accent);
		Ui.opacity(this.opacity);
	}

	@Override
	protected void draw() {
		long now = Util.getMillis();
		Settings.color();
		this.place();
		if (now < this.openedAt) {
			if (this.closingAt == 0) {
				this.drawIntro(now);
			}
			return;
		}
		float opening = (now - this.openedAt) / OPEN_TIME;
		float closing = this.closingAt == 0 ? 0F : Math.min(1F, (now - this.closingAt) / (float) CLOSE_TIME);
		if (closing >= 1F) {
			return;
		}
		closing = soft(closing);
		this.opacity = soft(opening / 0.8F) * (1F - closing);
		float size = (0.94F + 0.06F * settle(opening)) * (1F - 0.04F * closing);

		float w = this.windowW;
		float h = this.windowH;
		float x = this.windowX;
		float y = this.windowY;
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
		}
		// The greeting began on a darker screen, which gets lighter now.
		if (this.greets && opening < 1F) {
			Ui.opacity(1F);
			Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, Ui.alpha(0, 0.36F * (1F - soft(opening))));
			Ui.opacity(this.opacity);
		}
		Ui.pushScale(x + w / 2, y + h / 2, size);
		Ui.push(0, 16 * (1F - settle(opening)));
		Ui.glow(x, y + 10, w, h, RADIUS, 30, 0x66000000);
		Ui.card(x, y, w, h, RADIUS, c.window, Ui.alpha(HudRenderer.YELLOW, 0.32F));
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
		} else {
			this.drawCorners(x, y, w, h, c);
		}
		this.drawGreeting(x, y, w, h, c, now);
		Ui.pop();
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

	/** Every corner makes the window bigger or smaller; the one at the bottom right shows it. */
	private void drawCorners(float x, float y, float w, float h, Colors c) {
		for (int i = 0; i < 4; i++) {
			boolean right = (i & 1) == 0;
			boolean bottom = (i & 2) == 0;
			String id = "client.size." + (bottom ? "bottom" : "top") + (right ? "right" : "left");
			this.draggable(id, right ? x + w - CORNER + 3 : x - 3, bottom ? y + h - CORNER + 3 : y - 3, CORNER, CORNER, (mouseX, mouseY) -> this.resize(right, bottom, mouseX, mouseY));
			float glow = this.slide(id, this.isHovered(id) || this.pinned != null && this.pinned[4] == i ? 1F : 0F);
			if (glow < 0.02F && i != 0) {
				continue;
			}
			// Three dots along the rounded corner.
			float middleX = right ? x + w - RADIUS : x + RADIUS;
			float middleY = bottom ? y + h - RADIUS : y + RADIUS;
			for (int dot = 0; dot < 3; dot++) {
				double turn = Math.toRadians(22 + dot * 23);
				float dotX = middleX + (right ? 1 : -1) * (float) Math.cos(turn) * (RADIUS - 6);
				float dotY = middleY + (bottom ? 1 : -1) * (float) Math.sin(turn) * (RADIUS - 6);
				float r = 1.5F + 0.6F * glow;
				Ui.round(dotX - r, dotY - r, 2 * r, 2 * r, r, Ui.over(c.muted, Ui.alpha(c.accent, glow)));
			}
		}
	}

	private void resize(boolean right, boolean bottom, float mouseX, float mouseY) {
		if (this.pinned == null) {
			float cornerX = right ? this.windowX + this.windowW : this.windowX;
			float cornerY = bottom ? this.windowY + this.windowH : this.windowY;
			this.pinned = new float[] {right ? this.windowX : this.windowX + this.windowW, bottom ? this.windowY : this.windowY + this.windowH, cornerX - mouseX, cornerY - mouseY,
				(right ? 0 : 1) + (bottom ? 0 : 2)};
		}
		float toX = Math.max(EDGE, Math.min(Ui.width() - EDGE, mouseX + this.pinned[2]));
		float toY = Math.max(EDGE, Math.min(Ui.height() - EDGE, mouseY + this.pinned[3]));
		float w = Math.max(Math.min(SMALLEST_W, Ui.width() - 2 * EDGE), Math.min(BIGGEST_W, right ? toX - this.pinned[0] : this.pinned[0] - toX));
		float h = Math.max(Math.min(SMALLEST_H, Ui.height() - 2 * EDGE), Math.min(BIGGEST_H, bottom ? toY - this.pinned[1] : this.pinned[1] - toY));
		float x = right ? this.pinned[0] : this.pinned[0] - w;
		float y = bottom ? this.pinned[1] : this.pinned[1] - h;
		ClientSettings.windowW = w;
		ClientSettings.windowH = h;
		ClientSettings.windowX = x + w / 2 - Ui.width() / 2;
		ClientSettings.windowY = y + h / 2 - Ui.height() / 2;
	}

	/** Puts the window back in the middle, as big as it was at first. */
	public static void resetWindow() {
		ClientSettings.windowX = 0;
		ClientSettings.windowY = 0;
		ClientSettings.windowW = 900;
		ClientSettings.windowH = 590;
		ClientSettings.save();
	}

	// --- sidebar ---

	private void drawSidebar(float x, float y, float h, Colors c, long now) {
		float bob = (float) Math.sin(now / 700.0) * 1.6F;
		Ui.logo(x + 14, y + 14 + bob, 42, 1F);
		Ui.text(Ui.Type.STRONG, this.title, x + 64, y + 28, c.text);
		Component version = BananaOs.text("client.version", BananaOs.version());
		Ui.text(Ui.Type.CAPTION, version, x + 64, y + 46, c.accent);

		float first = y + HEADER + 6;
		// All of them fit, also in a small window.
		int tabs = Module.Tab.values().length;
		float row = Math.min(46, (h - HEADER - 6 - FOOTER - 60) / tabs);
		if (row < 30) {
			// Your own picture is less important.
			row = Math.min(30, (h - HEADER - 6 - FOOTER) / tabs);
		}
		float high = row - Math.min(6, row * 0.12F);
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
			int news = tab == Module.Tab.FRIENDS ? Online.requests().size() : tab == Module.Tab.CHAT ? LiveChat.unread() : 0;
			int on = news;
			for (Module module : Modules.ALL) {
				on += module.tab == tab && module.isOn() ? 1 : 0;
			}
			if (on > 0) {
				Component count = Component.literal(on > 99 ? "99+" : "" + on);
				float countW = Ui.textWidth(Ui.Type.CAPTION, count) + 12;
				Ui.round(x + SIDEBAR - 24 - countW, rowY + high / 2 - 9, countW, 18, 9, news > 0 ? 0xFFE5484D : Ui.over(c.tile, Ui.alpha(DARK_TEXT, under)));
				Ui.centered(Ui.Type.CAPTION, count, x + SIDEBAR - 24 - countW / 2, rowY + high / 2, news > 0 ? Ui.WHITE : Ui.over(c.accent, Ui.alpha(HudRenderer.YELLOW, under)));
			}
		}

		float bottom = y + h - FOOTER - 52;
		if (bottom < first + tabs * row) {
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
			if (module == Settings.MODULE || module.isHidden()) {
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
		return Modules.ALL.stream().filter(module -> module.isIn(tab) && !module.isHidden()).toList();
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
		// Those of one kind stand under a heading, but not among what was found.
		boolean headings = !this.finding();
		Module.Tab tab = ClientSettings.tab;
		float[] tops = new float[modules.size()];
		int[] sides = new int[modules.size()];
		float at = 12;
		int column = 0;
		String section = "";
		for (int i = 0; i < tops.length; i++) {
			Module module = modules.get(i);
			if (headings && !module.heading(tab).equals(section)) {
				section = module.heading(tab);
				at += (column > 0 ? CARD + GAP : 0) + HEADING;
				column = 0;
			} else if (column == columns) {
				at += CARD + GAP;
				column = 0;
			}
			tops[i] = at;
			sides[i] = column++;
		}
		this.startScroll(x, y, w, h, at + CARD + 12);
		section = "";
		for (int i = 0; i < tops.length; i++) {
			Module module = modules.get(i);
			float cardY = y + tops[i] - this.scroll;
			boolean first = headings && !module.heading(tab).equals(section);
			section = module.heading(tab);
			if (cardY + CARD > y - 20 && cardY < y + h + 20 + HEADING) {
				float appeared = this.appeared(now, Math.min(i + 1, 12));
				if (first) {
					Ui.opacity(this.opacity * appeared);
					Ui.text(Ui.Type.STRONG, Component.literal(section), x + 16, cardY - 15, c.accent);
					float from = x + 26 + Ui.textWidth(Ui.Type.STRONG, Component.literal(section));
					Ui.rect(from, cardY - 15, x + w - 16 - from, 1, c.line);
				}
				this.drawCard(module, x + 12 + sides[i] * (cardW + GAP), cardY, cardW, CARD, appeared, c, now);
			}
		}
		this.endScroll(x, y, w, h, c);
	}

	/** Whether the next part that scrolls stays at its end when more comes. */
	void keepEnd() {
		this.keepsEnd = true;
	}

	void scrollToEnd() {
		this.scrollTarget = Float.MAX_VALUE;
	}

	/** Starts a part of the page that scrolls; everything in it goes up by {@link #scroll}. */
	void startScroll(float x, float y, float w, float h, float contentHeight) {
		float most = Math.max(0, contentHeight - h);
		if (this.keepsEnd && this.scrollTarget >= this.maxScroll - 2) {
			this.scrollTarget = most;
		}
		this.keepsEnd = false;
		this.maxScroll = most;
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
		this.startScroll(x, y, w, h, 12 + modules.size() * (CARD + GAP) + KEY_ROW + GAP + 44);
		for (int i = 0; i < modules.size(); i++) {
			float cardY = y + 12 + i * (CARD + GAP) - this.scroll;
			if (cardY + CARD > y - 20 && cardY < y + h + 20) {
				this.drawCard(modules.get(i), x + 12, cardY, cardW, CARD, this.appeared(now, i + 1), c, now);
			}
		}
		float keyY = y + 12 + modules.size() * (CARD + GAP) - this.scroll;
		this.drawCatKey(x + 12, keyY, cardW, this.appeared(now, modules.size() + 1), c);
		float appeared = this.appeared(now, 3);
		Ui.opacity(this.opacity * appeared);
		float noteY = keyY + KEY_ROW + GAP + 6;
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text("client.cosmetics.cat"), cardW - 8), x + 16, noteY, c.muted);
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, BananaOs.text(Online.connected() ? "client.cosmetics.all" : "client.cosmetics.you"), cardW - 8), x + 16, noteY + 18, c.muted);
		this.endScroll(x, y, wide ? w - previewW - GAP - 2 : w, h, c);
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
		if (this.minecraft.player != null && this.opacity > 0.98F && now - this.openedAt > (this.greets ? 160 + GREETING_TIME : OPEN_TIME) && appeared > 0.6F) {
			Ui.player(left + 2, top + 2, previewW - 4, high - 4, this.mouseX, this.mouseY, this.minecraft.player);
		}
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

	/** How many colors fit next to each other. */
	private static int perRow(float w) {
		return Math.max(1, (int) (w / SWATCH));
	}

	static float optionHeight(Option option, float w) {
		return option.isKey ? KEY_ROW + 8 : option.colors != null ? 26 + (option.choices.length + perRow(w) - 1) / perRow(w) * SWATCH + 6 : option.choices.length == 0 ? 50 : oneLine(option, w) ? 42 : 62;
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

	/** A choice between colors, as dots to click. */
	private void drawSwatches(Option option, float x, float y, float w, Colors c) {
		int row = perRow(w);
		int shown = option.chosen();
		for (int i = 0; i < option.choices.length; i++) {
			int choice = i;
			float left = x + i % row * SWATCH;
			float top = y + 26 + i / row * SWATCH;
			String id = "client.option." + option.id + "." + i;
			boolean locked = option.isLocked(i);
			float glow = this.button(id, option.choices[i], left, top, SWATCH - 6, SWATCH - 6, () -> {
				if (option.isLocked(choice)) {
					Rank needed = option.needs[choice];
					Toasts.show("shield", "Only for a " + needed.title, "Link your Discord on the Friends page to use it", Toasts.Sound.NONE);
					return;
				}
				option.set(choice);
				ClientSettings.save();
			});
			if (this.isHovered(id)) {
				shown = i;
			}
			float picked = Math.max(0F, Math.min(1F, this.spring("swatch." + option.id + i, option.chosen() == i ? 1F : 0F)));
			float r = 12 + 1.5F * glow;
			float middleX = left + SWATCH / 2 - 3;
			float middleY = top + SWATCH / 2 - 3;
			if (picked > 0.02F) {
				Ui.round(middleX - r - 3, middleY - r - 3, 2 * r + 6, 2 * r + 6, r + 3, Ui.alpha(c.text, picked));
				Ui.round(middleX - r - 1, middleY - r - 1, 2 * r + 2, 2 * r + 2, r + 1, Ui.alpha(c.card, picked));
			}
			Ui.gradient(middleX - r, middleY - r, 2 * r, 2 * r, r, option.colors[i][0], option.colors[i][1]);
			if (locked) {
				Ui.round(middleX - r, middleY - r, 2 * r, 2 * r, r, 0x70000000);
				Ui.symbol("lock", middleX - 6, middleY - 6, 12, Ui.WHITE);
			}
		}
		Ui.text(Ui.Type.STRONG, option.name, x, y + 10, c.text);
		Ui.right(Ui.Type.CAPTION, option.isLocked(shown) ? Component.literal(option.choices[shown].getString() + " (only for that role)") : option.choices[shown], x + w, y + 10, c.accent);
	}

	void drawChoices(Option option, float x, float y, float w, Colors c) {
		if (option.colors != null) {
			this.drawSwatches(option, x, y, w, c);
			return;
		}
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
		if (this.pinned != null) {
			return;
		}
		if (!Float.isNaN(this.grabX)) {
			ClientSettings.windowX += mouseX - this.grabX;
			ClientSettings.windowY += mouseY - this.grabY;
		}
		this.grabX = mouseX;
		this.grabY = mouseY;
	}

	@Override
	protected void dragFinished() {
		if (this.pinned != null) {
			this.pinned = null;
			ClientSettings.save();
		}
		if (!Float.isNaN(this.grabX)) {
			this.grabX = Float.NaN;
			ClientSettings.save();
		}
	}

	/** A click anywhere else ends the typing, but the search stays. */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (Util.getMillis() < this.openedAt) {
			// No time for the banana.
			this.openedAt = Util.getMillis();
			this.pageAt = this.openedAt + 60;
			return true;
		}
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

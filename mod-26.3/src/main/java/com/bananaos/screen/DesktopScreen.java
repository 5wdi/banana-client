package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.ModMenuCompat;
import com.bananaos.RecentWorlds;
import com.bananaos.SodiumCompat;
import com.bananaos.Ui;
import com.mojang.authlib.minecraft.BanDetails;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.realmsclient.RealmsMainScreen;
import java.io.File;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelSummary;
import org.jspecify.annotations.Nullable;

/** The main menu: a Windows 11 desktop with a taskbar, start menu, flyouts and a settings window. */
public class DesktopScreen extends PcScreen {
	enum Flyout {
		NONE, START, QUICK, CALENDAR, MENU
	}

	static final float TASKBAR = 48;
	private static final float TASK_BUTTON = 44;
	private static final float SEARCH_WIDTH = 210;
	private static final float ICON_WIDTH = 84;
	private static final float ICON_HEIGHT = 92;
	private static final List<String> TASKBAR_APPS = List.of("explorer", "singleplayer", "multiplayer", "settings", "discord", "credits", "mods");
	private static final List<String> DESKTOP_APPS = List.of("singleplayer", "multiplayer", "settings", "discord", "credits", "explorer", "photos", "mods");

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT);
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT);

	private final Map<String, App> apps = new LinkedHashMap<>();
	final RecentWorlds recent = new RecentWorlds();
	private final StartMenu startMenu = new StartMenu(this);
	private final QuickSettings quickSettings = new QuickSettings(this);
	private final CalendarFlyout calendar = new CalendarFlyout(this);
	final SettingsWindow settings = new SettingsWindow(this);

	private Flyout flyout = Flyout.NONE;
	private long flyoutAt;
	private float flyoutX;
	private float flyoutY;
	private float flyoutWidth;
	private float flyoutHeight;
	private float menuX;
	private float menuY;
	private final long unlockedAt;
	@Nullable
	private Component tooltip;
	private float tooltipX;

	public DesktopScreen() {
		this(false);
	}

	/** @param unlocking whether to clear up from the frosted sign-in screen */
	public DesktopScreen(boolean unlocking) {
		this.unlockedAt = unlocking ? Util.getMillis() : 0;
	}

	// --- apps ---

	@Override
	protected void init() {
		Options options = this.minecraft.options;
		Component offline = this.multiplayerDisabledReason();
		this.apps.clear();
		this.app("singleplayer", Component.translatable("menu.singleplayer"), null, () -> new SelectWorldScreen(this));
		this.app("multiplayer", Component.translatable("menu.multiplayer"), offline, () -> options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this));
		this.action("settings", this.settings::open);
		this.action("discord", () -> Blaze3D.openUri(URI.create(BananaOs.DISCORD_URL)));
		this.app("credits", () -> new CreditsAndAttributionScreen(this));
		this.app("realms", BananaOs.text("app.realms"), offline, () -> new RealmsMainScreen(this));
		this.action("explorer", () -> Blaze3D.openPath(this.minecraft.gameDirectory.toPath()));
		this.action("photos", this::openScreenshots);
		this.action("video", this::openVideoSettings);
		this.app("sound", () -> new SoundOptionsScreen(this, options));
		this.app("controls", () -> new ControlsScreen(this, options));
		this.app("packs", () -> new PackSelectionScreen(this.minecraft.getResourcePackRepository(), packs -> {
			options.updateResourcePacks(packs);
			this.minecraft.gui.setScreen(this);
		}, this.minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
		this.app("skin", () -> new SkinCustomizationScreen(this, options));
		this.app("language", () -> new LanguageSelectScreen(this, options, this.minecraft.getLanguageManager()));
		this.app("accessibility", () -> new AccessibilityOptionsScreen(this, options));
		if (ModMenuCompat.isAvailable()) {
			this.app("mods", () -> ModMenuCompat.createScreen(this));
		}
		this.app("chat", () -> new ChatOptionsScreen(this, options));
		this.app("mouse", () -> new MouseSettingsScreen(this, options));
	}

	private void app(String id, Supplier<Screen> screen) {
		this.app(id, BananaOs.text("app." + id), null, screen);
	}

	private void app(String id, Component name, @Nullable Component disabledReason, Supplier<Screen> screen) {
		this.apps.put(id, new App(id, name, disabledReason, () -> this.minecraft.gui.setScreen(screen.get())));
	}

	private void action(String id, Runnable action) {
		this.apps.put(id, new App(id, BananaOs.text("app." + id), null, action));
	}

	@Nullable
	App app(String id) {
		return this.apps.get(id);
	}

	Stream<App> allApps() {
		return this.apps.values().stream();
	}

	/** Click action for an app, or null when it can't be used. */
	@Nullable
	Runnable opener(App app) {
		return app.enabled() ? () -> {
			this.closeFlyout();
			app.open().run();
		} : null;
	}

	void show(Screen screen) {
		this.closeFlyout();
		this.minecraft.gui.setScreen(screen);
	}

	void openWorld(LevelSummary world) {
		this.closeFlyout();
		this.minecraft.createWorldOpenFlows().openWorld(world.getLevelId(), () -> this.minecraft.gui.setScreen(this));
	}

	Options options() {
		return this.minecraft.options;
	}

	OptionInstance<Double> volume() {
		return this.minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER);
	}

	/** The friends list from the vanilla title screen, which first asks to turn friends on. */
	void openFriends() {
		this.closeFlyout();
		OnlineOptionsScreen.confirmFriendsListEnabled(this.minecraft, () -> this.minecraft.gui.setScreen(new FriendsOverlayScreen(this)), this);
	}

	private void openScreenshots() {
		File folder = new File(this.minecraft.gameDirectory, "screenshots");
		folder.mkdirs();
		Blaze3D.openPath(folder.toPath());
	}

	private void openVideoSettings() {
		Screen sodium = SodiumCompat.createVideoSettings(this);
		this.minecraft.gui.setScreen(sodium != null ? sodium : new VideoSettingsScreen(this, this.minecraft, this.minecraft.options));
	}

	/** Same rules as the vanilla title screen. */
	@Nullable
	private Component multiplayerDisabledReason() {
		if (this.minecraft.allowsMultiplayer()) {
			return null;
		}
		if (this.minecraft.isNameBanned()) {
			return Component.translatable("title.multiplayer.disabled.banned.name");
		}
		BanDetails ban = this.minecraft.multiplayerBan();
		if (ban == null) {
			return Component.translatable("title.multiplayer.disabled");
		}
		return Component.translatable(ban.expires() != null ? "title.multiplayer.disabled.banned.temporary" : "title.multiplayer.disabled.banned.permanent");
	}

	// --- flyouts ---

	void toggle(Flyout wanted) {
		boolean open = this.flyout != wanted;
		this.closeFlyout();
		if (open) {
			this.flyout = wanted;
			this.flyoutAt = Util.getMillis();
			if (wanted == Flyout.START) {
				this.startMenu.opened();
				// Since 26.x the game only passes on typed letters while something asks for them.
				this.minecraft.textInputManager().startTextInput(this);
				this.recent.load(this.minecraft);
			} else if (wanted == Flyout.CALENDAR) {
				this.calendar.opened();
			}
		}
	}

	void closeFlyout() {
		if (this.flyout == Flyout.START) {
			this.minecraft.textInputManager().stopTextInput(this);
		}
		this.flyout = Flyout.NONE;
		this.clearFocus();
	}

	void lock() {
		this.closeFlyout();
		this.minecraft.gui.setScreen(new LockScreen());
	}

	void shutDown() {
		this.minecraft.stop();
	}

	@Override
	public void tick() {
		this.recent.poll();
	}

	@Override
	public void removed() {
		// Coming back from another screen should show the plain desktop.
		this.closeFlyout();
	}

	// --- drawing ---

	@Override
	protected void draw() {
		Ui.wallpaper(1F - Ui.easeOut((Util.getMillis() - this.unlockedAt) / 500F));
		this.drawDesktopIcons();
		this.settings.draw();
		float slide = 1F - Ui.easeOut((Util.getMillis() - this.flyoutAt) / 260F);
		if (this.flyout == Flyout.MENU) {
			this.drawContextMenu();
		} else if (this.flyout != Flyout.NONE) {
			// Panels rise from behind the taskbar, which is drawn after them.
			Ui.push(0, slide * 260);
			switch (this.flyout) {
				case START -> this.startMenu.draw();
				case QUICK -> this.quickSettings.draw();
				case CALENDAR -> this.calendar.draw();
				default -> {
				}
			}
			Ui.pop();
		}
		this.drawTaskbar();
	}

	private void drawDesktopIcons() {
		int perColumn = Math.max(1, (int) ((Ui.height() - TASKBAR - 16) / ICON_HEIGHT));
		int shown = 0;
		for (String id : DESKTOP_APPS) {
			App app = this.apps.get(id);
			if (app == null) {
				continue;
			}
			float x = 6 + shown / perColumn * ICON_WIDTH;
			float y = 8 + shown % perColumn * ICON_HEIGHT;
			shown++;
			float glow = this.button("desktop." + id, app.name(), x, y, ICON_WIDTH - 4, ICON_HEIGHT - 6, this.opener(app));
			if (glow > 0.02F) {
				Ui.round(x, y, ICON_WIDTH - 4, ICON_HEIGHT - 6, 4, Ui.alpha(0xFFFFFF, 0.14F * glow));
				Ui.stroke(x, y, ICON_WIDTH - 4, ICON_HEIGHT - 6, 4, Ui.alpha(0xFFFFFF, 0.22F * glow));
			}
			float center = x + (ICON_WIDTH - 4) / 2;
			Ui.icon(id, center - 24, y + 8, 48, app.alpha());
			Ui.centered(Ui.Type.CAPTION, app.name(), center + 1, y + 71, 0x90000000);
			Ui.centered(Ui.Type.CAPTION, app.name(), center, y + 70, Ui.fade(Ui.WHITE, app.alpha()));
		}
	}

	private void drawTaskbar() {
		float w = Ui.width();
		float top = Ui.height() - TASKBAR;
		Ui.taskbar(TASKBAR);
		this.solid(0, top, w, TASKBAR);

		float trayLeft = this.drawTray(top);
		List<App> pinned = TASKBAR_APPS.stream().map(this.apps::get).filter(app -> app != null).toList();
		boolean wideSearch = trayLeft > 760;
		float searchWidth = wideSearch ? SEARCH_WIDTH + 8 : TASK_BUTTON;
		float total = TASK_BUTTON + searchWidth + pinned.size() * TASK_BUTTON;
		// Centred, but moved left when a narrow window would push the icons into the clock.
		float x = Math.max(4, Math.min((w - total) / 2, trayLeft - total - 8));

		this.taskButton("start", BananaOs.text("start"), "start", x, top, this.flyout == Flyout.START, false, 1F, () -> this.toggle(Flyout.START));
		x += TASK_BUTTON;
		if (wideSearch) {
			float glow = this.button("search", BananaOs.text("search"), x + 4, top + 8, SEARCH_WIDTH, 32, () -> this.toggle(Flyout.START));
			Ui.round(x + 4, top + 8, SEARCH_WIDTH, 32, 16, Ui.alpha(0xFFFFFF, 0.07F + 0.05F * glow));
			Ui.stroke(x + 4, top + 8, SEARCH_WIDTH, 32, 16, 0x22FFFFFF);
			Ui.symbol("find", x + 17, top + 16, 16, Ui.WHITE);
			Ui.text(Ui.Type.BODY, BananaOs.text("search"), x + 42, top + 24, 0xFFCFCFCF);
		} else {
			this.symbolButton("search", BananaOs.text("search"), "find", x + 2, top + 4, TASK_BUTTON - 4, 40, 20, () -> this.toggle(Flyout.START));
		}
		x += searchWidth;
		for (App app : pinned) {
			boolean settingsApp = app.id().equals("settings");
			Runnable open = settingsApp ? this.settings::taskbarClicked : app.open();
			this.taskButton(app.id(), app.enabled() ? app.name() : app.disabledReason(), app.id(), x, top, settingsApp && this.settings.isShowing(), settingsApp && this.settings.isRunning(),
				app.alpha(), app.enabled() ? () -> {
					this.closeFlyout();
					open.run();
				} : null);
			x += TASK_BUTTON;
		}
		this.drawTooltip(top);
	}

	private void taskButton(String id, Component name, String icon, float x, float top, boolean selected, boolean running, float alpha, @Nullable Runnable click) {
		this.subtle("task." + id, name, x + 2, top + 4, TASK_BUTTON - 4, 40, selected, click);
		Ui.icon(icon, x + 10, top + 12, 24, alpha);
		if (running) {
			float marker = selected ? 16 : 6;
			Ui.round(x + (TASK_BUTTON - marker) / 2, top + 41, marker, 3, 1.5F, selected ? Ui.ACCENT : 0xFF9E9E9E);
		}
		if (this.isHovered("task." + id) && this.flyout == Flyout.NONE) {
			this.tooltip = name;
			this.tooltipX = x + TASK_BUTTON / 2;
		}
	}

	private void drawTooltip(float top) {
		if (this.tooltip == null) {
			return;
		}
		float width = Ui.textWidth(Ui.Type.CAPTION, this.tooltip) + 18;
		float x = Math.max(6, Math.min(Ui.width() - width - 6, this.tooltipX - width / 2));
		Ui.round(x, top - 38, width, 30, 4, 0xFF2C2C2C);
		Ui.stroke(x, top - 38, width, 30, 4, 0xFF454545);
		Ui.text(Ui.Type.CAPTION, this.tooltip, x + 9, top - 23, Ui.WHITE);
		this.tooltip = null;
	}

	/** Draws the bottom right corner and returns where it starts. */
	private float drawTray(float top) {
		LocalDateTime now = LocalDateTime.now();
		Component time = Component.literal(TIME.format(now));
		Component date = Component.literal(DATE.format(now));
		float clockWidth = Math.max(Ui.textWidth(Ui.Type.CAPTION, time), Ui.textWidth(Ui.Type.CAPTION, date)) + 46;
		float x = Ui.width() - 8 - clockWidth;
		this.subtle("clock", BananaOs.text("calendar"), x, top + 4, clockWidth, 40, this.flyout == Flyout.CALENDAR, () -> this.toggle(Flyout.CALENDAR));
		Ui.right(Ui.Type.CAPTION, time, x + clockWidth - 34, top + 16, Ui.WHITE);
		Ui.right(Ui.Type.CAPTION, date, x + clockWidth - 34, top + 32, Ui.WHITE);
		Ui.symbol("bell", x + clockWidth - 25, top + 16, 16, Ui.WHITE);

		x -= 66;
		this.subtle("quick", BananaOs.text("quick"), x, top + 4, 62, 40, this.flyout == Flyout.QUICK, () -> this.toggle(Flyout.QUICK));
		Ui.symbol("wifi", x + 11, top + 16, 16, Ui.WHITE);
		Ui.symbol(this.volume().get() > 0 ? "volume" : "mute", x + 35, top + 16, 16, Ui.WHITE);
		return x;
	}

	private void drawContextMenu() {
		record Entry(String key, String symbol, Runnable action) {
		}
		List<Entry> entries = List.of(
			new Entry("refresh", "refresh", () -> { }),
			new Entry("display", "monitor", this::openVideoSettings),
			new Entry("personalize", "brush", () -> this.settings.open(SettingsWindow.Page.PERSONAL)),
			new Entry("files", "folder", () -> Blaze3D.openPath(this.minecraft.gameDirectory.toPath())));
		float w = 230;
		float h = entries.size() * 34 + 8;
		float x = Math.min(this.menuX, Ui.width() - w - 8);
		float y = Math.min(this.menuY, Ui.height() - TASKBAR - h - 8);
		this.panel(x, y, w, h);
		for (int i = 0; i < entries.size(); i++) {
			Entry entry = entries.get(i);
			float rowY = y + 4 + i * 34;
			this.subtle("menu." + entry.key, BananaOs.text("menu." + entry.key), x + 4, rowY + 1, w - 8, 32, false, () -> {
				this.closeFlyout();
				entry.action.run();
			});
			Ui.symbol(entry.symbol, x + 14, rowY + 9, 16, Ui.WHITE);
			Ui.text(Ui.Type.BODY, BananaOs.text("menu." + entry.key), x + 42, rowY + 17, Ui.WHITE);
		}
	}

	/** Standard flyout background that also swallows clicks. */
	void panel(float x, float y, float w, float h) {
		Ui.panel(x, y, w, h, 8, 0xEB242424);
		Ui.stroke(x, y, w, h, 8, 0x30FFFFFF);
		this.solid(x, y, w, h);
		this.flyoutX = x;
		this.flyoutY = y;
		this.flyoutWidth = w;
		this.flyoutHeight = h;
	}

	// --- input ---

	@Override
	protected void clickedNothing(int button) {
		this.closeFlyout();
		if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.menuX = this.mouseX;
			this.menuY = this.mouseY;
			this.flyout = Flyout.MENU;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		// A click outside an open flyout only closes it, unless it lands on the taskbar.
		if (this.flyout != Flyout.NONE && !this.overFlyoutOrTaskbar(event)) {
			this.closeFlyout();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private boolean overFlyoutOrTaskbar(MouseButtonEvent event) {
		float factor = Math.max(1, this.minecraft.getWindow().getGuiScale()) / Ui.scale();
		float x = (float) event.x() * factor;
		float y = (float) event.y() * factor;
		return y >= Ui.height() - TASKBAR || x >= this.flyoutX && x < this.flyoutX + this.flyoutWidth && y >= this.flyoutY && y < this.flyoutY + this.flyoutHeight;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		this.settings.scroll((float) vertical);
		return true;
	}

	@Override
	protected void dragFinished() {
		this.settings.released();
		this.minecraft.options.save();
	}

	@Override
	protected boolean onKey(KeyEvent event) {
		if (event.isEscape()) {
			this.closeFlyout();
			return true;
		}
		return this.flyout == Flyout.START && this.startMenu.key(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (this.flyout == Flyout.START && event.isAllowedChatCharacter()) {
			this.clearFocus();
			this.startMenu.type(event.codepointAsString());
			return true;
		}
		return false;
	}

	String clipboard() {
		return this.minecraft.keyboardHandler.getClipboard();
	}
}

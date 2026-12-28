package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.RecentWorlds;
import com.bananaos.Ui;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelSummary;

/** The Windows 11 start menu: search, pinned apps, recent worlds, app groups and the account bar. */
final class StartMenu {
	private record Group(String name, List<String> apps) {
	}

	private static final float WIDTH = 832;
	private static final float HEADER = 65;
	private static final float FOOTER = 65;
	private static final float CELL = 96;
	private static final float ROW = 84;
	private static final float PINNED_TOP = 124;
	private static final float RECENT_HEIGHT = 166;
	private static final float GROUPS_HEIGHT = 246;
	private static final float CARD = 154;
	private static final int BAR = 0xFF1C1C1C;

	private static final List<String> PINNED = List.of("singleplayer", "multiplayer", "settings", "discord", "credits", "realms", "explorer", "photos",
		"video", "sound", "controls", "packs", "skin", "language", "accessibility", "mods");
	private static final List<Group> GROUPS = List.of(
		new Group("play", List.of("singleplayer", "multiplayer", "realms", "mods")),
		new Group("settings", List.of("settings", "video", "sound", "controls")),
		new Group("personal", List.of("packs", "skin", "language", "accessibility")),
		new Group("other", List.of("discord", "explorer", "photos", "credits")));

	private final DesktopScreen desktop;
	private String query = "";
	private boolean powerMenu;

	StartMenu(DesktopScreen desktop) {
		this.desktop = desktop;
	}

	void opened() {
		this.query = "";
		this.powerMenu = false;
	}

	// --- searching ---

	void type(String text) {
		if (this.query.length() < 40) {
			this.query += text;
		}
	}

	boolean key(KeyEvent event) {
		if (event.key() == InputConstants.KEY_BACKSPACE) {
			if (event.hasControlDown()) {
				this.query = "";
			} else if (!this.query.isEmpty()) {
				this.query = this.query.substring(0, this.query.offsetByCodePoints(this.query.length(), -1));
			}
			return true;
		}
		if (event.isPaste()) {
			this.desktop.clipboard().codePoints().filter(c -> c >= ' ' && c != 127).forEach(c -> this.type(Character.toString(c)));
			return true;
		}
		if (event.isConfirmation() && this.searching()) {
			Runnable first = this.foundApps().stream().map(this.desktop::opener).filter(Objects::nonNull).findFirst()
				.orElseGet(() -> this.foundWorlds().stream().findFirst().<Runnable>map(world -> () -> this.desktop.openWorld(world)).orElse(null));
			if (first != null) {
				first.run();
			}
			return true;
		}
		return false;
	}

	private boolean searching() {
		return !this.query.isBlank();
	}

	private boolean matches(String name) {
		return name.toLowerCase(Locale.ROOT).contains(this.query.trim().toLowerCase(Locale.ROOT));
	}

	private List<App> foundApps() {
		return this.desktop.allApps().filter(app -> this.matches(app.name().getString())).toList();
	}

	private List<LevelSummary> foundWorlds() {
		return this.desktop.recent.worlds().stream().filter(world -> this.matches(world.getLevelName())).toList();
	}

	// --- drawing ---

	void draw() {
		float w = Math.min(WIDTH, Ui.width() - 24);
		float free = Ui.height() - DesktopScreen.TASKBAR - 24;
		int columns = Math.max(1, (int) ((w - 32) / CELL));
		columns = Math.min(8, columns);
		int rows = free >= PINNED_TOP + 2 * ROW + FOOTER ? 2 : 1;
		float h = PINNED_TOP + rows * ROW + 8 + FOOTER;
		boolean showRecent = h + RECENT_HEIGHT <= free;
		if (showRecent) {
			h += RECENT_HEIGHT;
		}
		boolean showGroups = showRecent && w >= 4 * CARD + 120 && h + GROUPS_HEIGHT <= free;
		if (showGroups) {
			h += GROUPS_HEIGHT;
		}
		float x = (Ui.width() - w) / 2;
		float y = Ui.height() - DesktopScreen.TASKBAR - 12 - h;
		float gridX = x + (w - columns * CELL) / 2;
		float textX = gridX + 31;

		this.desktop.panel(x, y, w, h);
		Ui.roundTop(x + 1, y + 1, w - 2, HEADER, 7, BAR);
		Ui.roundBottom(x + 1, y + h - FOOTER, w - 2, FOOTER - 1, 7, BAR);
		this.drawSearch(x + 32, y + 17, w - 64);

		if (this.searching()) {
			this.drawResults(gridX, textX, y, columns, rows, showRecent);
		} else {
			Ui.text(Ui.Type.STRONG, BananaOs.text("pinned"), textX, y + 104, Ui.WHITE);
			this.drawGrid("pinned", PINNED.stream().map(this.desktop::app).filter(Objects::nonNull), gridX, y + PINNED_TOP, columns, rows);
			float next = y + PINNED_TOP + rows * ROW;
			if (showRecent) {
				this.drawRecent(textX, next, x + w - (textX - x), this.desktop.recent.worlds());
				next += RECENT_HEIGHT;
			}
			if (showGroups) {
				this.drawGroups(x, textX, next, w);
			}
		}
		this.drawFooter(x, y + h - FOOTER, w, textX);
	}

	private void drawSearch(float x, float y, float w) {
		Ui.round(x, y, w, 32, 16, 0xFF1F1F1F);
		Ui.stroke(x, y, w, 32, 16, 0xFF454545);
		Ui.symbol("find", x + 16, y + 8, 16, Ui.ACCENT);
		float textX = x + 44;
		Component typed = Component.literal(this.query);
		if (this.query.isEmpty()) {
			Ui.text(Ui.Type.BODY, BananaOs.text("search.hint"), textX, y + 16, 0xFFA8A8A8);
		} else {
			Ui.text(Ui.Type.BODY, typed, textX, y + 16, Ui.WHITE);
		}
		if (Util.getMillis() / 500 % 2 == 0) {
			Ui.rect(textX + (this.query.isEmpty() ? -1 : Ui.textWidth(Ui.Type.BODY, typed) + 1), y + 8, 1, 16, Ui.WHITE);
		}
	}

	private void drawResults(float gridX, float textX, float y, int columns, int rows, boolean showWorlds) {
		List<App> apps = this.foundApps();
		Ui.text(Ui.Type.STRONG, BananaOs.text("best_match"), textX, y + 104, Ui.WHITE);
		this.drawGrid("found", apps.stream(), gridX, y + PINNED_TOP, columns, rows);
		if (apps.isEmpty()) {
			Ui.text(Ui.Type.CAPTION, BananaOs.text("search.none"), textX, y + PINNED_TOP + 16, Ui.MUTED);
		}
		if (showWorlds) {
			float top = y + PINNED_TOP + rows * ROW;
			List<LevelSummary> worlds = this.foundWorlds();
			Ui.text(Ui.Type.STRONG, BananaOs.text("worlds"), textX, top + 36, Ui.WHITE);
			this.drawWorlds(textX, top + 56, gridX + columns * CELL - 31, worlds);
			if (worlds.isEmpty()) {
				Ui.text(Ui.Type.CAPTION, BananaOs.text("search.none"), textX, top + 72, Ui.MUTED);
			}
		}
	}

	private void drawGrid(String id, Stream<App> apps, float x, float y, int columns, int rows) {
		List<App> shown = apps.limit((long) columns * rows).toList();
		for (int i = 0; i < shown.size(); i++) {
			App app = shown.get(i);
			float cellX = x + i % columns * CELL;
			float cellY = y + i / columns * ROW;
			this.desktop.subtle(id + "." + app.id(), app.name(), cellX + 2, cellY + 2, CELL - 4, ROW - 4, false, this.desktop.opener(app));
			Ui.icon(app.id(), cellX + CELL / 2 - 16, cellY + 14, 32, app.alpha());
			Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, app.name(), CELL + 6), cellX + CELL / 2, cellY + 62, Ui.fade(Ui.WHITE, app.alpha()));
		}
	}

	private void drawRecent(float x, float y, float right, List<LevelSummary> worlds) {
		Ui.text(Ui.Type.STRONG, BananaOs.text("recent"), x, y + 36, Ui.WHITE);
		float linkWidth = Ui.textWidth(Ui.Type.CAPTION, BananaOs.text("show_all")) + 34;
		this.desktop.subtle("recent.all", BananaOs.text("show_all"), right - linkWidth, y + 23, linkWidth, 26, false, () -> this.desktop.show(new SelectWorldScreen(this.desktop)));
		Ui.text(Ui.Type.CAPTION, BananaOs.text("show_all"), right - linkWidth + 9, y + 36, Ui.WHITE);
		Ui.symbol("right", right - 21, y + 30, 12, Ui.WHITE);
		if (worlds.isEmpty()) {
			Ui.text(Ui.Type.CAPTION, BananaOs.text("recent.none"), x, y + 72, Ui.MUTED);
		}
		this.drawWorlds(x, y + 56, right, worlds);
	}

	private void drawWorlds(float x, float y, float right, List<LevelSummary> worlds) {
		int columns = Math.max(1, (int) ((right - x + 40) / 240));
		float width = (right - x + 12) / columns;
		for (int i = 0; i < Math.min(worlds.size(), columns * 2); i++) {
			LevelSummary world = worlds.get(i);
			float rowX = x + i % columns * width;
			float rowY = y + i / columns * 54;
			Component name = Component.literal(world.getLevelName());
			this.desktop.subtle("world." + i, name, rowX - 8, rowY, width - 4, 50, false, () -> this.desktop.openWorld(world));
			Ui.icon("singleplayer", rowX, rowY + 9, 32, 1F);
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, name, width - 64), rowX + 44, rowY + 17, Ui.WHITE);
			Ui.text(Ui.Type.CAPTION, RecentWorlds.ago(world.getLastPlayed()), rowX + 44, rowY + 34, Ui.MUTED);
		}
	}

	private void drawGroups(float x, float textX, float y, float w) {
		Ui.text(Ui.Type.STRONG, BananaOs.text("all"), textX, y + 26, Ui.WHITE);
		float pitch = (x + w - (textX - x) - textX - CARD) / (GROUPS.size() - 1);
		for (int i = 0; i < GROUPS.size(); i++) {
			Group group = GROUPS.get(i);
			float cardX = textX + i * pitch;
			float cardY = y + 48;
			Ui.round(cardX, cardY, CARD, CARD, 8, 0xFF2D2D2D);
			Ui.stroke(cardX, cardY, CARD, CARD, 8, 0x12FFFFFF);
			List<App> apps = group.apps.stream().map(this.desktop::app).filter(Objects::nonNull).toList();
			for (int j = 0; j < apps.size(); j++) {
				App app = apps.get(j);
				float iconX = cardX + 14 + j % 2 * 66;
				float iconY = cardY + 14 + j / 2 * 66;
				this.desktop.subtle("group." + group.name + "." + app.id(), app.name(), iconX, iconY, 60, 60, false, this.desktop.opener(app));
				Ui.icon(app.id(), iconX + 14, iconY + 14, 32, app.alpha());
			}
			Ui.centered(Ui.Type.CAPTION, BananaOs.text("group." + group.name), cardX + CARD / 2, cardY + CARD + 20, Ui.WHITE);
		}
	}

	private void drawFooter(float x, float y, float w, float textX) {
		float nameWidth = Ui.textWidth(Ui.Type.CAPTION, Ui.username());
		this.desktop.subtle("account", Ui.username(), textX - 8, y + 10, nameWidth + 62, 45, false, () -> this.desktop.show(new SkinCustomizationScreen(this.desktop, this.desktop.options())));
		Ui.avatar(textX, y + 16, 32);
		Ui.text(Ui.Type.CAPTION, Ui.username(), textX + 44, y + 32, Ui.WHITE);
		float powerX = x + w - (textX - x) - 34;
		this.desktop.symbolButton("power", BananaOs.text("power"), "power", powerX, y + 13, 40, 40, 18, () -> this.powerMenu = !this.powerMenu);
		if (this.powerMenu) {
			float menuX = Math.min(powerX - 60, x + w - 168);
			float menuY = y - 74;
			Ui.round(menuX - 1, menuY - 1, 162, 78, 8, 0xFF454545);
			Ui.round(menuX, menuY, 160, 76, 8, 0xFF2C2C2C);
			this.desktop.solid(menuX, menuY, 160, 76);
			this.powerEntry("lock", "lock", menuX, menuY + 4, this.desktop::lock);
			this.powerEntry("shut_down", "power", menuX, menuY + 38, this.desktop::shutDown);
		}
	}

	private void powerEntry(String key, String symbol, float x, float y, Runnable action) {
		this.desktop.subtle("power." + key, BananaOs.text(key), x + 4, y + 1, 152, 32, false, action);
		Ui.symbol(symbol, x + 14, y + 9, 16, Ui.WHITE);
		Ui.text(Ui.Type.BODY, BananaOs.text(key), x + 42, y + 17, Ui.WHITE);
	}
}

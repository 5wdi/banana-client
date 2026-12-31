package com.bananaos.screen;

import com.bananaos.client.ClientSettings;
import com.bananaos.client.Modules;
import com.bananaos.client.Online;
import com.bananaos.client.Option;
import com.bananaos.client.Settings;
import java.util.List;

/** Everything that can be changed about the whole mod, in one place. */
final class SettingsPage extends Page {
	private static final List<Option> ELSEWHERE = List.of(Modules.LOGO_WHERE, Modules.TAB_SIZE, Modules.TAB_MOTION, Modules.TAB_SPEED, Modules.CAT_MOVES);
	private final Rows rows;

	SettingsPage(BananaClientScreen screen) {
		super(screen);
		this.rows = new Rows(screen)
			.heading("sparkle", "Look")
			.options(Settings.THEME, Settings.ACCENT, Settings.SCALE, Settings.WELCOME, Settings.LIGHTS, Settings.BLUR, Settings.FONT)
			.button("client.settings.window", () -> "Size and place of this menu", () -> "Drag a corner to make it bigger or smaller", "Put it back", BananaClientScreen::resetWindow)
			.heading("volume", "Sound")
			.options(Settings.CLICKS, Settings.CLICK_SOUND, Settings.CLICK_VOLUME, Settings.MESSAGES)
			.heading("people", "Other players")
			.button("client.settings.online", () -> Online.connected() ? "You are online" : "You are offline",
				() -> Online.connected() ? "You see others with the mod, and they see you" : "Go online to see the banana, cats and pets of others", "Change", OnlineAsk::open)
			.options(Settings.CHAT_SHOW, Modules.LOGO_WHERE, Settings.OTHER_CATS, Settings.OTHER_PETS, Settings.OTHER_CAPES, Settings.NAMES)
			.heading("list", "Player list (Tab)")
			.module(Modules.SMOOTH_TAB)
			.options(Modules.TAB_SIZE, Modules.TAB_MOTION, Modules.TAB_SPEED)
			.heading("cat", "Cats")
			.options(Modules.CAT_MOVES)
			.button("client.settings.all", () -> "Start over", () -> "Puts everything on this page back to how it was", "Reset", SettingsPage::reset);
	}

	private static void reset() {
		Settings.MODULE.options.forEach(Option::reset);
		ELSEWHERE.forEach(Option::reset);
		ClientSettings.save();
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		this.rows.draw(x, y, w, h, c, now);
	}
}

package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;

/** The panel behind the volume icon: six quick buttons, brightness and volume. */
final class QuickSettings {
	private static final float WIDTH = 360;
	private static final float HEIGHT = 366;

	private final DesktopScreen desktop;

	QuickSettings(DesktopScreen desktop) {
		this.desktop = desktop;
	}

	void draw() {
		Options options = this.desktop.options();
		float x = Ui.width() - WIDTH - 12;
		float y = Ui.height() - DesktopScreen.TASKBAR - 12 - HEIGHT;
		this.desktop.panel(x, y, WIDTH, HEIGHT);
		this.toggle("fullscreen", "fullscreen", 0, x, y, options.fullscreen());
		this.toggle("vsync", "refresh", 1, x, y, options.enableVsync());
		this.toggle("subtitles", "subtitles", 2, x, y, options.showSubtitles());
		this.toggle("bobbing", "walk", 3, x, y, options.bobView());
		this.tile("accessibility", "access", 4, x, y, false, this.desktop.opener(this.desktop.app("accessibility")));
		this.tile("display", "monitor", 5, x, y, false, this.desktop.opener(this.desktop.app("video")));

		this.sliderRow("brightness", "sun", x, y + 222, options.gamma());
		OptionInstance<Double> volume = this.desktop.volume();
		this.sliderRow("volume", volume.get() > 0 ? "volume" : "mute", x, y + 276, volume);

		Ui.roundBottom(x + 1, y + HEIGHT - 48, WIDTH - 2, 47, 7, 0xFF1C1C1C);
		Component percent = Component.literal(Math.round(volume.get() * 100) + "%");
		Ui.symbol("volume", x + 22, y + HEIGHT - 32, 16, Ui.WHITE);
		Ui.text(Ui.Type.CAPTION, percent, x + 44, y + HEIGHT - 24, Ui.WHITE);
		this.desktop.symbolButton("quick.settings", BananaOs.text("app.settings"), "gear", x + WIDTH - 52, y + HEIGHT - 42, 36, 36, 18, this.desktop.opener(this.desktop.app("settings")));
	}

	private void toggle(String key, String symbol, int index, float x, float y, OptionInstance<Boolean> option) {
		this.tile(key, symbol, index, x, y, option.get(), () -> {
			option.set(!option.get());
			this.desktop.options().save();
		});
	}

	private void tile(String key, String symbol, int index, float x, float y, boolean on, Runnable click) {
		Component name = BananaOs.text("quick." + key);
		float tileX = x + 24 + index % 3 * 108;
		float tileY = y + 24 + index / 3 * 94;
		float glow = this.desktop.button("quick." + key, name, tileX, tileY, 96, 48, click);
		if (on) {
			Ui.round(tileX, tileY, 96, 48, 4, Ui.ACCENT);
			Ui.round(tileX, tileY, 96, 48, 4, Ui.alpha(0x000000, 0.1F * glow));
		} else {
			Ui.round(tileX, tileY, 96, 48, 4, Ui.alpha(0xFFFFFF, 0.06F + 0.04F * glow));
			Ui.stroke(tileX, tileY, 96, 48, 4, 0x18FFFFFF);
		}
		Ui.symbol(symbol, tileX + 40, tileY + 16, 16, on ? Ui.ON_ACCENT : Ui.WHITE);
		Ui.centered(Ui.Type.CAPTION, name, tileX + 48, tileY + 64, Ui.WHITE);
	}

	private void sliderRow(String key, String symbol, float x, float centerY, OptionInstance<Double> option) {
		Ui.symbol(symbol, x + 26, centerY - 9, 18, Ui.WHITE);
		this.desktop.slider("quick." + key, BananaOs.text("quick." + key), x + 68, centerY, WIDTH - 104, option.get().floatValue(), option::set);
	}
}

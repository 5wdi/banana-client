package com.bananaos.client;

import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

/** Sun, rain or a thunderstorm that only you see. */
final class MyWeather {
	@Nullable
	private static ClientLevel world;
	/** What the world itself wants. */
	private static float rain;
	private static float thunder;
	/** What it was set to here, or -1. */
	private static float rainSet = -1;
	private static float thunderSet = -1;

	private MyWeather() {
	}

	static void left() {
		world = null;
		rainSet = -1;
		thunderSet = -1;
	}

	static void tick(ClientLevel now) {
		if (world != now) {
			left();
			world = now;
		}
		float rains = now.getRainLevel(1F);
		float thunders = now.getThunderLevel(1F);
		if (rains != rainSet) {
			rain = rains;
		}
		if (thunders != thunderSet) {
			thunder = thunders;
		}
		if (Modules.WEATHER.isOn()) {
			now.setRainLevel(Modules.WEATHER_KIND.chosen() > 0 ? 1F : 0F);
			now.setThunderLevel(Modules.WEATHER_KIND.chosen() == 2 ? 1F : 0F);
			rainSet = now.getRainLevel(1F);
			thunderSet = now.getThunderLevel(1F);
		} else if (rainSet >= 0) {
			now.setRainLevel(rain);
			now.setThunderLevel(thunder);
			rainSet = -1;
			thunderSet = -1;
		}
	}
}

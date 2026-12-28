package com.bananaos;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/** Opens Sodium's video settings instead of the vanilla ones when Sodium is installed. */
public final class SodiumCompat {
	private SodiumCompat() {
	}

	/** Returns null when Sodium is missing or its screen can't be opened this way. */
	@Nullable
	public static Screen createVideoSettings(Screen parent) {
		if (!FabricLoader.getInstance().isModLoaded("sodium")) {
			return null;
		}
		try {
			for (Method method : Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen").getMethods()) {
				if (method.getName().equals("createScreen") && method.getParameterCount() == 1) {
					return (Screen) method.invoke(null, parent);
				}
			}
		} catch (ReflectiveOperationException | LinkageError e) {
			// A different Sodium version; the vanilla screen still works.
		}
		return null;
	}
}

package com.bananaos;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/** Mod Menu normally lives on the title screen we replace, so it gets its own icon when installed. */
public final class ModMenuCompat {
	private ModMenuCompat() {
	}

	public static boolean isAvailable() {
		return FabricLoader.getInstance().isModLoaded("modmenu");
	}

	public static Screen createScreen(Screen parent) {
		try {
			// Looked up by name so Banana OS also works without Mod Menu.
			return (Screen) Class.forName("com.terraformersmc.modmenu.api.ModMenuApi").getMethod("createModsScreen", Screen.class).invoke(null, parent);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Could not open Mod Menu", e);
		}
	}
}

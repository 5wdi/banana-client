package com.bananaos.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/** The few things that work differently between Minecraft versions; the rest of this package is the same in all of them. */
public final class Compat {
	private Compat() {
	}

	@Nullable
	public static Screen screen() {
		return Minecraft.getInstance().gui.screen();
	}

	public static void open(Screen screen) {
		Minecraft.getInstance().gui.setScreen(screen);
	}

	/** Whether F1 is hiding the HUD. */
	static boolean hudHidden() {
		return Minecraft.getInstance().gui.hud.isHidden();
	}
}

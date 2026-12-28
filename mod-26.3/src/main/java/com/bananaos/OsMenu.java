package com.bananaos;

import com.bananaos.screen.BootScreen;
import com.bananaos.screen.DesktopScreen;
import net.minecraft.client.gui.screens.Screen;

/** What replaces Minecraft's title screen. Not part of the menu-only file. */
public final class OsMenu {
	/** The boot animation only plays once per launch; later trips to the menu go straight to the desktop. */
	private static boolean booted;

	private OsMenu() {
	}

	public static void markBooted() {
		booted = true;
	}

	/** The screen shown instead of the vanilla title screen. */
	public static Screen create() {
		return booted ? new DesktopScreen() : new BootScreen();
	}
}

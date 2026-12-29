package com.bananaos.client;

import com.bananaos.mixin.BossHealthOverlayAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The few things that work differently between Minecraft versions; the rest of this package is the same in all of them. */
public final class Compat {
	private Compat() {
	}

	@Nullable
	public static Screen screen() {
		return Minecraft.getInstance().screen;
	}

	public static void open(Screen screen) {
		Minecraft.getInstance().setScreen(screen);
	}

	/** How far the player is in swinging an arm, from 0 to 1. */
	static float swing(AvatarRenderState state) {
		return state.attackTime;
	}

	public static InputConstants.Key key(int number) {
		return InputConstants.Type.KEYSYM.getOrCreate(number);
	}

	/** A short message above the hotbar. */
	public static void hint(Component text) {
		if (Minecraft.getInstance().player != null) {
			Minecraft.getInstance().player.displayClientMessage(text, true);
		}
	}

	/** Only newer versions of the game have to be asked for typed letters. */
	public static void typing(Screen screen, boolean on) {
	}

	static int bossBars() {
		return ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.getBossOverlay()).bananaos$events().size();
	}

	/** Whether F1 is hiding the HUD. */
	static boolean hudHidden() {
		return Minecraft.getInstance().options.hideGui;
	}
}

package com.bananaos.client;

import com.bananaos.mixin.BossHealthOverlayAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.jspecify.annotations.Nullable;

/** The few things that work differently between Minecraft versions; the rest of this package is the same in all of them. */
public final class Compat {
	private static final Identifier CLICK = Identifier.withDefaultNamespace("ui.button.click");

	private Compat() {
	}

	/** What the land somewhere is called. */
	public record Biome(String id, Component name) {
	}

	static Biome biome(net.minecraft.world.level.Level level, BlockPos pos) {
		return level.getBiome(pos).unwrapKey().map(key -> new Biome(key.identifier().toString(), Component.translatable(key.identifier().toLanguageKey("biome")))).orElseGet(() -> new Biome("", Component.literal("Unknown")));
	}

	/** Takes away what a player who is about to be drawn holds. */
	static void emptyHands(AvatarRenderState state) {
		state.rightHandItemState.clear();
		state.leftHandItemState.clear();
	}

	/** The time since the world began, in ticks, with nights that were slept through. */
	static long dayTime(ClientLevel level) {
		return level.getOverworldClockTime();
	}

	@Nullable
	public static Screen screen() {
		return Minecraft.getInstance().gui.screen();
	}

	public static void open(Screen screen) {
		Minecraft.getInstance().gui.setScreen(screen);
	}

	/** How far the player is in swinging an arm, from 0 to 1. */
	static float swing(AvatarRenderState state) {
		return state.swingAnimation;
	}

	public static InputConstants.Key key(int number) {
		return InputConstants.Type.KEYBOARD.getOrCreate(number);
	}

	/** A short message above the hotbar. */
	public static void hint(Component text) {
		if (Minecraft.getInstance().player != null) {
			Minecraft.getInstance().player.sendOverlayMessage(text);
		}
	}

	/** A line in the game's chat that only you see. */
	static void chat(Component text) {
		if (Minecraft.getInstance().player != null) {
			Minecraft.getInstance().player.sendSystemMessage(text);
		}
	}

	/** The game only passes on typed letters while something asks for them. */
	public static void typing(Screen screen, boolean on) {
		if (on) {
			Minecraft.getInstance().textInputManager().startTextInput(screen);
		} else {
			Minecraft.getInstance().textInputManager().stopTextInput(screen);
		}
	}

	/** How bright it is somewhere, the way the game wants it for drawing. */
	static int light(ClientLevel level, BlockPos pos) {
		return LightCoordsUtil.getLightCoords(level, pos);
	}

	/** A picture on the graphics card, without depth. */
	static RenderTarget picture(int width, int height) {
		return new TextureTarget("Banana Blur", width, height, GpuFormat.RGBA8_UNORM, null);
	}

	/** Whether a sound is the click of the game's own buttons. */
	static boolean isClick(SoundInstance sound) {
		return CLICK.equals(sound.getIdentifier());
	}

	static int bossBars() {
		return ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.hud.getBossOverlay()).bananaos$events().size();
	}

	/** Whether F1 is hiding the HUD. */
	static boolean hudHidden() {
		return Minecraft.getInstance().gui.hud.isHidden();
	}
}

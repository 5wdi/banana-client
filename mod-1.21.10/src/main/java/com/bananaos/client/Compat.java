package com.bananaos.client;

import com.bananaos.mixin.BossHealthOverlayAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** The few things that work differently between Minecraft versions; the rest of this package is the same in all of them. */
public final class Compat {
	private static final ResourceLocation CLICK = ResourceLocation.withDefaultNamespace("ui.button.click");

	private Compat() {
	}

	/** What the land somewhere is called. */
	public record Biome(String id, Component name) {
	}

	static Biome biome(net.minecraft.world.level.Level level, BlockPos pos) {
		return level.getBiome(pos).unwrapKey().map(key -> new Biome(key.location().toString(), Component.translatable(key.location().toLanguageKey("biome")))).orElseGet(() -> new Biome("", Component.literal("Unknown")));
	}

	/** Takes away what a player who is about to be drawn holds. */
	static void emptyHands(AvatarRenderState state) {
		state.rightHandItem.clear();
		state.leftHandItem.clear();
	}

	/** The time since the world began, in ticks, with nights that were slept through. */
	static long dayTime(ClientLevel level) {
		return level.getDayTime();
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

	/** A line in the game's chat that only you see. */
	static void chat(Component text) {
		if (Minecraft.getInstance().player != null) {
			Minecraft.getInstance().player.displayClientMessage(text, false);
		}
	}

	/** Only newer versions of the game have to be asked for typed letters. */
	public static void typing(Screen screen, boolean on) {
	}

	/** How bright it is somewhere, the way the game wants it for drawing. */
	static int light(ClientLevel level, BlockPos pos) {
		return LevelRenderer.getLightColor(level, pos);
	}

	/** A picture on the graphics card, without depth. */
	static RenderTarget picture(int width, int height) {
		return new TextureTarget("Banana Blur", width, height, false);
	}

	/** Whether a sound is the click of the game's own buttons. */
	static boolean isClick(SoundInstance sound) {
		return CLICK.equals(sound.getLocation());
	}

	static int bossBars() {
		return ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.getBossOverlay()).bananaos$events().size();
	}

	/** Whether F1 is hiding the HUD. */
	static boolean hudHidden() {
		return Minecraft.getInstance().options.hideGui;
	}
}

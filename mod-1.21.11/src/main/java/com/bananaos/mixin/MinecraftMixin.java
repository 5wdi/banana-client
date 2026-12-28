package com.bananaos.mixin;

import com.bananaos.OsMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Shadow
	@Nullable
	public ClientLevel level;

	@Shadow
	private boolean clientLevelTeardownInProgress;

	/** Swaps the title screen for ours, including when vanilla would create one because no screen was given. */
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen bananaos$replaceTitleScreen(Screen screen) {
		if (this.level != null) {
			// Already in a world (e.g. launched with quick play), so don't boot up when leaving it.
			OsMenu.markBooted();
		}
		boolean opensTitle = screen == null && this.level == null && !this.clientLevelTeardownInProgress;
		return opensTitle || screen instanceof TitleScreen ? OsMenu.create() : screen;
	}
}

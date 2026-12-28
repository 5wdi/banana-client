package com.bananaos.mixin;

import com.bananaos.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Runs before other mods that replace the same background, so the menus always match the desktop.
@Mixin(value = Screen.class, priority = 900)
abstract class ScreenMixin {
	/** Gives the settings, world and server screens the dark, lightly tinted background of a Windows 11 app. */
	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
	private void bananaos$background(GuiGraphicsExtractor graphics, float partialTick, CallbackInfo ci) {
		Ui.begin(graphics);
		Ui.wallpaper(1F);
		Ui.rect(0, 0, Ui.width(), Ui.height(), 0xCC202020);
		Ui.end();
		ci.cancel();
	}
}

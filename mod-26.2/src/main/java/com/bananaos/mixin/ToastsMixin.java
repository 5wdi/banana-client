package com.bananaos.mixin;

import com.bananaos.Ui;
import com.bananaos.client.Toasts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws Banana Client's small messages over the game and every screen. */
@Mixin(ToastManager.class)
abstract class ToastsMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void bananaos$toasts(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (Toasts.showing()) {
			graphics.nextStratum();
			Ui.begin(graphics);
			Toasts.draw();
			Ui.end();
		}
	}
}

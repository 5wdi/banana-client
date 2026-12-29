package com.bananaos.mixin;

import com.bananaos.Ui;
import com.bananaos.client.HudRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the modules of the UI tab. */
@Mixin(Hud.class)
abstract class HudMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void bananaos$modules(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
		graphics.nextStratum();
		Ui.begin(graphics);
		HudRenderer.draw();
		Ui.end();
	}
}

package com.bananaos.mixin;

import com.bananaos.client.Compat;
import com.bananaos.client.Live;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts clicks while playing. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Inject(method = "onButton", at = @At("HEAD"))
	private void bananaos$clicked(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
		if (action != InputConstants.PRESS || Compat.screen() != null) {
			return;
		}
		if (info.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			Live.clicked(true);
		} else if (info.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			Live.clicked(false);
		}
	}
}

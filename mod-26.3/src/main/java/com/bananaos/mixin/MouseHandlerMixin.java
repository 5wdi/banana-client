package com.bananaos.mixin;

import com.bananaos.client.Compat;
import com.bananaos.client.FreeLook;
import com.bananaos.client.Live;
import com.bananaos.client.Zoom;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts clicks while playing, and changes the zoom. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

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

	/** While zooming, scrolling changes the zoom instead of the slot. */
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void bananaos$zoom(long window, double x, double y, CallbackInfo ci) {
		if (window == this.minecraft.getWindow().handle() && Compat.screen() == null && Zoom.scroll(y)) {
			ci.cancel();
		}
	}

	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void bananaos$turn(LocalPlayer player, double x, double y, Operation<Void> original) {
		if (!FreeLook.turn(Zoom.turn(x), Zoom.turn(y))) {
			original.call(player, Zoom.turn(x), Zoom.turn(y));
		}
	}
}

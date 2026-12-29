package com.bananaos.mixin;

import com.bananaos.client.Zoom;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Looks closer while zooming. */
@Mixin(Camera.class)
abstract class ZoomMixin {
	@Shadow
	private boolean isPanoramicMode;

	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float bananaos$zoom(float fov) {
		return this.isPanoramicMode ? fov : Zoom.fov(fov);
	}
}

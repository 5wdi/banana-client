package com.bananaos.mixin;

import com.bananaos.client.Zoom;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Looks closer while zooming. */
@Mixin(GameRenderer.class)
abstract class ZoomMixin {
	@Shadow
	public abstract boolean isPanoramicMode();

	/** @param world whether it is for the world, and not for your hands */
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float bananaos$zoom(float fov, Camera camera, float partial, boolean world) {
		return !world || this.isPanoramicMode() ? fov : Zoom.fov(fov);
	}
}

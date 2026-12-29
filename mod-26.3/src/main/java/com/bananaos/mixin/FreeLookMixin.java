package com.bananaos.mixin;

import com.bananaos.client.FreeLook;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Turns only the view during a free look, and not the player. */
@Mixin(Camera.class)
abstract class FreeLookMixin {
	@ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float bananaos$yaw(float yaw) {
		return FreeLook.yaw(yaw);
	}

	@ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float bananaos$pitch(float pitch) {
		return FreeLook.pitch(pitch);
	}
}

package com.bananaos.mixin;

import com.bananaos.client.Live;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the modules up to date. */
@Mixin(Minecraft.class)
abstract class ClientTickMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void bananaos$tick(CallbackInfo ci) {
		Live.tick();
	}
}

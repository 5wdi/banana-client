package com.bananaos.mixin;

import com.bananaos.client.CatLife;
import com.bananaos.client.Live;
import com.bananaos.client.Pets;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the modules up to date, and lets you pet a cat or a pet you look at. */
@Mixin(Minecraft.class)
abstract class ClientTickMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void bananaos$tick(CallbackInfo ci) {
		Live.tick();
	}

	/** A right click on the cat is for the cat, and the same goes for a pet. */
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void bananaos$pet(CallbackInfo ci) {
		if (CatLife.petLookedAt() || Pets.petLookedAt()) {
			ci.cancel();
		}
	}
}

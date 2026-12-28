package com.bananaos.mixin;

import com.bananaos.client.Live;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts hits for the combo. */
@Mixin(MultiPlayerGameMode.class)
abstract class GameModeMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void bananaos$attacked(Player player, Entity target, CallbackInfo ci) {
		Live.attacked(target);
	}
}

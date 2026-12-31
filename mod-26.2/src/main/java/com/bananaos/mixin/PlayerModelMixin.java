package com.bananaos.mixin;

import com.bananaos.client.Cosmetics;
import com.bananaos.client.Emotes;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts your arms around the cat while you hold it, and moves you in an emote. */
@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void bananaos$holdCat(AvatarRenderState state, CallbackInfo ci) {
		Cosmetics.bendArms((PlayerModel) (Object) this, state);
		Emotes.pose((PlayerModel) (Object) this, state);
	}
}

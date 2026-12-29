package com.bananaos.mixin;

import com.bananaos.client.Cosmetics;
import com.bananaos.client.EmoteHand;
import com.bananaos.client.Emotes;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the cosmetics to players who use Banana Client. */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin<T extends Avatar & ClientAvatarEntity> extends LivingEntityRenderer<T, AvatarRenderState, PlayerModel> {
	private AvatarRendererMixin(EntityRendererProvider.Context context, PlayerModel model, float shadow) {
		super(context, model, shadow);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void bananaos$cosmetics(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		this.addLayer(new Cosmetics(this));
		this.addLayer(new EmoteHand(this, slim));
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void bananaos$looks(T player, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		Emotes.extracted(state);
	}
}

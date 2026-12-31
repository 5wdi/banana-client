package com.bananaos.mixin;

import com.bananaos.client.Capes;
import com.bananaos.client.Cosmetics;
import com.bananaos.client.Emotes;
import com.bananaos.client.NameLogo;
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
	}

	/** The banana next to the name above their head, their cape and what the owners dance. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void bananaos$logo(Avatar player, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		NameLogo.tag(player, state);
		Capes.wear(player, state);
		Emotes.extracted(state);
	}
}

package com.bananaos.mixin;

import com.bananaos.client.Cosmetics;
import com.bananaos.client.EffectShow;
import com.bananaos.client.LyricsSky;
import com.bananaos.client.NameTags;
import com.bananaos.client.Pets;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the cat where it was sat down, together with everything else that lives in the world. */
@Mixin(LevelRenderer.class)
abstract class WorldCatMixin {
	@Inject(method = "submitEntities", at = @At("TAIL"))
	private void bananaos$cat(PoseStack pose, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo ci) {
		Cosmetics.inWorld(pose, collector, state.cameraRenderState.pos);
		Pets.inWorld(pose, collector, state.cameraRenderState.pos);
		EffectShow.inWorld(pose, collector, state.cameraRenderState.pos);
		LyricsSky.inWorld(pose, collector, state.cameraRenderState.pos, state.cameraRenderState.orientation);
		NameTags.inWorld(pose, collector, state.cameraRenderState.pos, state.cameraRenderState.orientation);
	}
}

package com.bananaos.mixin;

import com.bananaos.client.TexturePack;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;

/** Moves the flames down while you burn, so you see more. */
@Mixin(ScreenEffectRenderer.class)
abstract class FireMixin {
	@WrapMethod(method = "submitFire")
	private static void bananaos$lower(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, Operation<Void> original) {
		pose.pushPose();
		pose.translate(0F, -TexturePack.fireDown(), 0F);
		original.call(pose, collector, sprite);
		pose.popPose();
	}
}

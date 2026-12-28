package com.bananaos.mixin;

import com.bananaos.client.Cosmetics;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The cat in your arms, as you see it yourself. */
@Mixin(ItemInHandRenderer.class)
abstract class HandsMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "renderHandsWithItems", at = @At("HEAD"))
	private void bananaos$cat(float partial, PoseStack pose, SubmitNodeCollector collector, LocalPlayer player, int light, CallbackInfo ci) {
		if (!Cosmetics.handsFull() || player.isInvisible() || player.isScoping()) {
			return;
		}
		ItemStack item = player.getMainHandItem();
		if (item.getItem() instanceof MapItem || player.getOffhandItem().getItem() instanceof MapItem) {
			// A map needs the room.
			return;
		}
		AvatarRenderer<?> renderer = this.minecraft.getEntityRenderDispatcher().getPlayerRenderer(player);
		Identifier skin = player.getSkin().body().texturePath();
		Cosmetics.firstPerson(pose, collector, light, player.getMainArm(), item.isEmpty(), player.getAttackAnim(partial), (at, arm) -> {
			if (arm == HumanoidArm.RIGHT) {
				renderer.renderRightHand(at, collector, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
			} else {
				renderer.renderLeftHand(at, collector, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
			}
		});
	}

	/** The empty hand is already around the cat. */
	@Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
	private void bananaos$handsFull(PoseStack pose, SubmitNodeCollector collector, int light, float height, float swing, HumanoidArm arm, CallbackInfo ci) {
		if (Cosmetics.handsFull()) {
			ci.cancel();
		}
	}
}

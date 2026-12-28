package com.bananaos.mixin;

import com.bananaos.client.Cosmetics;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The cat in your arms, as you see it yourself. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandsMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "submitHandsWithItems", at = @At("HEAD"))
	private void bananaos$cat(float partial, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState hands, CallbackInfo ci) {
		AvatarRenderState state = playerState.avatarRenderState;
		if (!Cosmetics.handsFull() || state == null || state.isInvisible || this.minecraft.player == null || this.minecraft.player.isScoping()) {
			return;
		}
		ItemStack item = this.minecraft.player.getMainHandItem();
		if (item.getItem() instanceof MapItem || this.minecraft.player.getOffhandItem().getItem() instanceof MapItem) {
			// A map needs the room.
			return;
		}
		AvatarRenderer<?> renderer = this.minecraft.getEntityRenderDispatcher().getRenderer(state);
		Identifier skin = state.skin.body().texturePath();
		Cosmetics.firstPerson(pose, collector, state.lightCoords, state.mainArm, item.isEmpty(), state.swingAnimation, (at, arm) -> {
			if (arm == HumanoidArm.RIGHT) {
				renderer.renderRightHand(at, collector, state.lightCoords, skin, state.showRightSleeve);
			} else {
				renderer.renderLeftHand(at, collector, state.lightCoords, skin, state.showLeftSleeve);
			}
		});
	}

	/** The empty hand is already around the cat. */
	@Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
	private void bananaos$handsFull(PoseStack pose, SubmitNodeCollector collector, int light, float height, float swing, HumanoidArm arm, PlayerRenderState state, CallbackInfo ci) {
		if (Cosmetics.handsFull()) {
			ci.cancel();
		}
	}
}

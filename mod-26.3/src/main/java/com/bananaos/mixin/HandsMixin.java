package com.bananaos.mixin;

import com.bananaos.client.Cosmetics;
import com.bananaos.client.HandView;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your hands as you see them yourself, and the cat in your arms. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandsMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	/** The cat makes room for a map. */
	@Unique
	private boolean bananaos$holdsMap() {
		return this.minecraft.player != null && (this.minecraft.player.getMainHandItem().getItem() instanceof MapItem || this.minecraft.player.getOffhandItem().getItem() instanceof MapItem);
	}

	@Inject(method = "submitHandsWithItems", at = @At("HEAD"))
	private void bananaos$cat(float partial, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState hands, CallbackInfo ci) {
		AvatarRenderState state = playerState.avatarRenderState;
		if (!Cosmetics.handsFull() || state == null || state.isInvisible || this.minecraft.player == null || this.minecraft.player.isScoping()) {
			return;
		}
		if (this.bananaos$holdsMap()) {
			// A map needs the room.
			return;
		}
		AvatarRenderer<?> renderer = this.minecraft.getEntityRenderDispatcher().getRenderer(state);
		Identifier skin = state.skin.body().texturePath();
		Cosmetics.firstPerson(pose, collector, state.lightCoords, state.mainArm, state.swingAnimation, (at, arm) -> {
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
		if (Cosmetics.handsFull() && !this.bananaos$holdsMap()) {
			ci.cancel();
		}
	}

	/** What you hold goes down while the cat comes into your arms. */
	@WrapMethod(method = "submitArmWithItem")
	private void bananaos$hand(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState hands, float partial, float xRot, InteractionHand hand, float swing, ItemStack item, float height, PoseStack pose, SubmitNodeCollector collector, int light, Operation<Void> original) {
		AvatarRenderState state = playerState.avatarRenderState;
		// An invisible player has no cat to make room for.
		float away = state == null || state.isInvisible || this.bananaos$holdsMap() ? 0F : Cosmetics.inYourArms();
		if (away >= 1F) {
			return;
		}
		pose.pushPose();
		if (!(item.getItem() instanceof MapItem)) {
			boolean mainRight = state == null || state.mainArm == HumanoidArm.RIGHT;
			HandView.apply(pose, mainRight == (hand == InteractionHand.MAIN_HAND) ? 1 : -1, away);
			if (hand == InteractionHand.MAIN_HAND) {
				Cosmetics.petWithHand(pose, mainRight ? 1 : -1);
			}
		}
		original.call(playerState, hands, partial, xRot, hand, swing, item, height, pose, collector, light);
		pose.popPose();
	}
}

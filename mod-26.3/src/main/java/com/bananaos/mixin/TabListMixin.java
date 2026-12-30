package com.bananaos.mixin;

import com.bananaos.client.NameLogo;
import com.bananaos.client.SmoothTab;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The banana in the player list. Only where it is drawn, so the narrator doesn't read it out. */
@Mixin(PlayerTabOverlay.class)
abstract class TabListMixin {
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getNameForDisplay(Lnet/minecraft/client/multiplayer/PlayerInfo;)Lnet/minecraft/network/chat/Component;"))
	private Component bananaos$logo(PlayerTabOverlay list, PlayerInfo player, Operation<Component> original) {
		return NameLogo.inTab(player.getProfile().id(), original.call(list, player));
	}

	/** Tells {@link SmoothTab} how far down the list reaches. */
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), index = 3)
	private int bananaos$bottom(int y) {
		return SmoothTab.measure(y);
	}

	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), index = 0)
	private int bananaos$left(int x) {
		return SmoothTab.measureLeft(x);
	}

	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), index = 2)
	private int bananaos$right(int x) {
		return SmoothTab.measureRight(x);
	}
}

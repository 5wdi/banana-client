package com.bananaos.mixin;

import com.bananaos.client.SmoothTab;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the player list a moment longer, so {@link SmoothTab} can slide it out. */
@Mixin(Gui.class)
abstract class SmoothTabMixin {
	@WrapOperation(method = "renderTabList", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
	private boolean bananaos$held(KeyMapping key, Operation<Boolean> original) {
		return SmoothTab.shown(original.call(key));
	}

	@WrapOperation(method = "renderTabList", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V"))
	private void bananaos$slide(PlayerTabOverlay list, GuiGraphics graphics, int width, Scoreboard scoreboard, Objective objective, Operation<Void> original) {
		SmoothTab.draw(graphics, () -> original.call(list, graphics, width, scoreboard, objective));
	}
}

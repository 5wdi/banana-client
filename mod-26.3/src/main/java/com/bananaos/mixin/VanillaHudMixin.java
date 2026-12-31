package com.bananaos.mixin;

import com.bananaos.client.Modules;
import com.bananaos.client.Overlay;
import com.bananaos.client.VanillaHud;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.contextualbar.ContextualBar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets {@link VanillaHud} move and resize every part of the game's own HUD. */
@Mixin(Hud.class)
abstract class VanillaHudMixin {
	@WrapMethod(method = "extractItemHotbar")
	private void bananaos$hotbar(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		if (!Modules.BANANA_HOTBAR.replaces()) {
			VanillaHud.HOTBAR.draw(graphics.pose(), () -> original.call(graphics, delta));
		}
	}

	/** Your own crosshair takes its place. */
	@WrapMethod(method = "extractCrosshair")
	private void bananaos$crosshair(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		if (!Overlay.crosshair()) {
			original.call(graphics, delta);
		}
	}

	@WrapMethod(method = "extractHearts")
	private void bananaos$hearts(GuiGraphicsExtractor graphics, Player player, int left, int base, int rowHeight, int offset, float most, int health, int before, int absorption, boolean blink, Operation<Void> original) {
		VanillaHud.HEARTS.draw(graphics.pose(), () -> original.call(graphics, player, left, base, rowHeight, offset, most, health, before, absorption, blink));
	}

	@WrapMethod(method = "extractArmor")
	private static void bananaos$armor(GuiGraphicsExtractor graphics, Player player, int base, int rows, int rowHeight, int left, Operation<Void> original) {
		VanillaHud.ARMOR.draw(graphics.pose(), () -> original.call(graphics, player, base, rows, rowHeight, left));
	}

	@WrapMethod(method = "extractFood")
	private void bananaos$food(GuiGraphicsExtractor graphics, Player player, int base, int right, Operation<Void> original) {
		VanillaHud.FOOD.draw(graphics.pose(), () -> original.call(graphics, player, base, right));
	}

	/** Takes the place of the food while riding. */
	@WrapMethod(method = "extractVehicleHealth")
	private void bananaos$mount(GuiGraphicsExtractor graphics, Operation<Void> original) {
		VanillaHud.FOOD.draw(graphics.pose(), () -> original.call(graphics));
	}

	@WrapMethod(method = "extractAirBubbles")
	private void bananaos$air(GuiGraphicsExtractor graphics, Player player, int mountHearts, int line, int right, Operation<Void> original) {
		VanillaHud.AIR.draw(graphics.pose(), () -> original.call(graphics, player, mountHearts, line, right));
	}

	@WrapMethod(method = "extractSelectedItemName")
	private void bananaos$itemName(GuiGraphicsExtractor graphics, Operation<Void> original) {
		VanillaHud.ITEM_NAME.draw(graphics.pose(), () -> original.call(graphics));
	}

	@WrapMethod(method = "extractOverlayMessage")
	private void bananaos$message(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.MESSAGE.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "extractTitle")
	private void bananaos$title(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.TITLE.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "extractChat")
	private void bananaos$chat(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.CHAT.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "extractTabList")
	private void bananaos$tabList(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.TAB_LIST.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "extractEffects")
	private void bananaos$effects(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.EFFECTS.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "extractBossOverlay")
	private void bananaos$boss(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.BOSS.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "displayScoreboardSidebar")
	private void bananaos$sidebar(GuiGraphicsExtractor graphics, Objective objective, Operation<Void> original) {
		VanillaHud.sidebar(objective);
		VanillaHud.SIDEBAR.draw(graphics.pose(), () -> original.call(graphics, objective));
	}

	// The XP bar is drawn in three steps; the same goes for the locator bar and a horse's jump bar.

	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void bananaos$barBack(ContextualBar bar, GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.EXPERIENCE.draw(graphics.pose(), () -> original.call(bar, graphics, delta));
	}

	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractExperienceLevel(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"))
	private void bananaos$barLevel(GuiGraphicsExtractor graphics, Font font, int level, Operation<Void> original) {
		VanillaHud.EXPERIENCE.draw(graphics.pose(), () -> original.call(graphics, font, level));
	}

	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
	private void bananaos$barFront(ContextualBar bar, GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.EXPERIENCE.draw(graphics.pose(), () -> original.call(bar, graphics, delta));
	}
}

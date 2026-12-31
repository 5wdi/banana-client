package com.bananaos.mixin;

import com.bananaos.client.Modules;
import com.bananaos.client.Overlay;
import com.bananaos.client.VanillaHud;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.contextualbar.ContextualBarRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets {@link VanillaHud} move and resize every part of the game's own HUD. */
@Mixin(Gui.class)
abstract class VanillaHudMixin {
	@WrapMethod(method = "renderItemHotbar")
	private void bananaos$hotbar(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		if (!Modules.BANANA_HOTBAR.replaces()) {
			VanillaHud.HOTBAR.draw(graphics.pose(), () -> original.call(graphics, delta));
		}
	}

	/** Your own crosshair takes its place. */
	@WrapMethod(method = "renderCrosshair")
	private void bananaos$crosshair(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		if (!Overlay.crosshair()) {
			original.call(graphics, delta);
		}
	}

	@WrapMethod(method = "renderHearts")
	private void bananaos$hearts(GuiGraphics graphics, Player player, int left, int base, int rowHeight, int offset, float most, int health, int before, int absorption, boolean blink, Operation<Void> original) {
		VanillaHud.HEARTS.draw(graphics.pose(), () -> original.call(graphics, player, left, base, rowHeight, offset, most, health, before, absorption, blink));
	}

	@WrapMethod(method = "renderArmor")
	private static void bananaos$armor(GuiGraphics graphics, Player player, int base, int rows, int rowHeight, int left, Operation<Void> original) {
		VanillaHud.ARMOR.draw(graphics.pose(), () -> original.call(graphics, player, base, rows, rowHeight, left));
	}

	@WrapMethod(method = "renderFood")
	private void bananaos$food(GuiGraphics graphics, Player player, int base, int right, Operation<Void> original) {
		VanillaHud.FOOD.draw(graphics.pose(), () -> original.call(graphics, player, base, right));
	}

	/** Takes the place of the food while riding. */
	@WrapMethod(method = "renderVehicleHealth")
	private void bananaos$mount(GuiGraphics graphics, Operation<Void> original) {
		VanillaHud.FOOD.draw(graphics.pose(), () -> original.call(graphics));
	}

	@WrapMethod(method = "renderAirBubbles")
	private void bananaos$air(GuiGraphics graphics, Player player, int mountHearts, int line, int right, Operation<Void> original) {
		VanillaHud.AIR.draw(graphics.pose(), () -> original.call(graphics, player, mountHearts, line, right));
	}

	@WrapMethod(method = "renderSelectedItemName")
	private void bananaos$itemName(GuiGraphics graphics, Operation<Void> original) {
		VanillaHud.ITEM_NAME.draw(graphics.pose(), () -> original.call(graphics));
	}

	@WrapMethod(method = "renderOverlayMessage")
	private void bananaos$message(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.MESSAGE.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "renderTitle")
	private void bananaos$title(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.TITLE.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "renderChat")
	private void bananaos$chat(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.CHAT.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "renderTabList")
	private void bananaos$tabList(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.TAB_LIST.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "renderEffects")
	private void bananaos$effects(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.EFFECTS.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "renderBossOverlay")
	private void bananaos$boss(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.BOSS.draw(graphics.pose(), () -> original.call(graphics, delta));
	}

	@WrapMethod(method = "displayScoreboardSidebar")
	private void bananaos$sidebar(GuiGraphics graphics, Objective objective, Operation<Void> original) {
		VanillaHud.sidebar(objective);
		VanillaHud.SIDEBAR.draw(graphics.pose(), () -> original.call(graphics, objective));
	}

	// The XP bar is drawn in three steps; the same goes for the locator bar and a horse's jump bar.

	@WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
	private void bananaos$barBack(ContextualBarRenderer bar, GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.EXPERIENCE.draw(graphics.pose(), () -> original.call(bar, graphics, delta));
	}

	@WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;renderExperienceLevel(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;I)V"))
	private void bananaos$barLevel(GuiGraphics graphics, Font font, int level, Operation<Void> original) {
		VanillaHud.EXPERIENCE.draw(graphics.pose(), () -> original.call(graphics, font, level));
	}

	@WrapOperation(method = "renderHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
	private void bananaos$barFront(ContextualBarRenderer bar, GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
		VanillaHud.EXPERIENCE.draw(graphics.pose(), () -> original.call(bar, graphics, delta));
	}
}

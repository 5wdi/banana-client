package com.bananaos.mixin;

import com.bananaos.client.Capes;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lets the page with the capes show your back; the game's own inventory is left alone. */
@Mixin(InventoryScreen.class)
abstract class PreviewTurnMixin {
	@ModifyArg(method = "extractEntityInInventoryFollowsMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;entity(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FLorg/joml/Vector3fc;Lorg/joml/Quaternionfc;Lorg/joml/Quaternionfc;IIII)V"), index = 0)
	private static EntityRenderState bananaos$turn(EntityRenderState state) {
		return Capes.turn(state);
	}
}

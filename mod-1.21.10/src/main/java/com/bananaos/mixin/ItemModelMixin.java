package com.bananaos.mixin;

import com.bananaos.client.TexturePack;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Banana swords and totems: the game asks an item which model it has, and gets another answer. */
@Mixin(ItemModelResolver.class)
abstract class ItemModelMixin {
	@WrapOperation(method = "appendItemLayers", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;", ordinal = 0))
	private Object bananaos$look(ItemStack item, DataComponentType<?> type, Operation<Object> original) {
		ResourceLocation look = TexturePack.look(item);
		return look == null ? original.call(item, type) : look;
	}
}

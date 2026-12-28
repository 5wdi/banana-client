package com.bananaos.mixin;

import com.bananaos.BananaOs;
import com.bananaos.client.CatLife;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.screen.BananaClientScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	/** Right shift opens and closes the Banana Client menu while playing, and U or another key picks up the cat. Holding one down counts once. */
	@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
	private void bananaos$clientMenu(long window, int action, KeyEvent event, CallbackInfo ci) {
		if (action == InputConstants.PRESS && event.key() == ClientSettings.catKey && window == this.minecraft.getWindow().handle()
			&& this.minecraft.level != null && this.minecraft.player != null && (this.minecraft.gui.screen() == null || this.minecraft.gui.screen() instanceof BananaClientScreen menu && !menu.isAskingKey()) && this.minecraft.gui.overlay() == null) {
			// It works in the menu too, so you can see it on the player there.
			if (!CatLife.pickUp()) {
				Compat.hint(BananaOs.text("client.cat.none"));
			}
			return;
		}
		if (action != InputConstants.PRESS || event.key() != InputConstants.KEY_RSHIFT || window != this.minecraft.getWindow().handle()
			|| this.minecraft.level == null || this.minecraft.player == null || this.minecraft.gui.overlay() != null) {
			return;
		}
		if (this.minecraft.gui.screen() == null) {
			this.minecraft.gui.setScreen(new BananaClientScreen());
			ci.cancel();
		} else if (this.minecraft.gui.screen() instanceof BananaClientScreen menu) {
			menu.onClose();
			ci.cancel();
		}
	}
}

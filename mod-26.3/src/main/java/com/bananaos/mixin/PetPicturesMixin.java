package com.bananaos.mixin;

import com.bananaos.screen.PetPictures;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the game how to draw the page with the pets. */
@Mixin(GuiRenderer.class)
abstract class PetPicturesMixin {
	@Shadow
	@Final
	@Mutable
	private Map<Class<? extends PictureInPictureRenderState>, PictureInPictureRenderer<?>> pictureInPictureRenderers;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void bananaos$pets(CallbackInfo ci) {
		Map<Class<? extends PictureInPictureRenderState>, PictureInPictureRenderer<?>> all = new HashMap<>(this.pictureInPictureRenderers);
		all.put(PetPictures.Picture.class, new PetPictures());
		this.pictureInPictureRenderers = all;
	}
}

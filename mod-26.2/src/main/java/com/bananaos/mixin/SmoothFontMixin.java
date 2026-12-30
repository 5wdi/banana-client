package com.bananaos.mixin;

import com.bananaos.client.SmoothFont;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Smooth letters in the whole game, see {@link SmoothFont}. Measuring and drawing a text both come through here. */
@Mixin(targets = "net.minecraft.client.gui.font.FontManager$CachedFontProvider")
abstract class SmoothFontMixin {
	@ModifyVariable(method = "glyphs", at = @At("HEAD"), argsOnly = true)
	private FontDescription bananaos$smooth(FontDescription font) {
		return SmoothFont.swap(font);
	}
}

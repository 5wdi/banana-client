package com.bananaos.mixin;

import com.bananaos.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Font.class)
abstract class FontMixin {
	/** Uses the smooth Windows-like font for Minecraft's own menus, but leaves the normal one alone inside worlds. */
	@ModifyVariable(method = "getGlyphSource", at = @At("HEAD"), argsOnly = true)
	private FontDescription bananaos$smoothMenus(FontDescription font) {
		return Minecraft.getInstance().level == null && FontDescription.DEFAULT.equals(font) ? Ui.MENU_FONT : font;
	}
}

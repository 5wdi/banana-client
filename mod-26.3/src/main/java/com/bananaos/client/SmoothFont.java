package com.bananaos.client;

import com.bananaos.BananaOs;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.FontDescription;

/** Smooth letters instead of the ones made of pixels, everywhere in the game. Letters it doesn't have stay the game's own. */
public final class SmoothFont {
	/** One for each size of the GUI, so the letters are always drawn as sharp as the screen is. */
	private static final FontDescription[] FONTS = new FontDescription[6];

	static {
		for (int i = 0; i < FONTS.length; i++) {
			FONTS[i] = new FontDescription.Resource(BananaOs.id("smooth_" + (i + 1)));
		}
	}

	private SmoothFont() {
	}

	/** The font to use for a text. Only the normal one is changed, so the enchanting table and resource packs keep theirs. */
	public static FontDescription swap(FontDescription font) {
		if (font != FontDescription.DEFAULT && !FontDescription.DEFAULT.equals(font) || Settings.FONT.chosen() == 0) {
			return font;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.getWindow() == null) {
			return font;
		}
		return FONTS[Math.max(1, Math.min(FONTS.length, minecraft.getWindow().getGuiScale())) - 1];
	}
}

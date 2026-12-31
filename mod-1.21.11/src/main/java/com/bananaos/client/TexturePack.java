package com.bananaos.client;

import com.bananaos.BananaOs;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The small texture packs of the menu: other looks for some items, only for you. */
public final class TexturePack {
	private static final Identifier[] SWORDS = looks("banana_sword_");
	private static final Identifier[] TOTEMS = looks("banana_totem_");

	private TexturePack() {
	}

	private static Identifier[] looks(String name) {
		return new Identifier[] {BananaOs.id(name + "ripe"), BananaOs.id(name + "green"), BananaOs.id(name + "purple"), BananaOs.id(name + "gold")};
	}

	/** The look an item gets instead of its own, or null. */
	@Nullable
	public static Identifier look(ItemStack item) {
		if (Modules.BANANA_TOTEM.isOn() && item.is(Items.TOTEM_OF_UNDYING)) {
			return TOTEMS[Modules.TOTEM_LOOK.chosen()];
		}
		return Modules.BANANA_SWORD.isOn() && item.is(ItemTags.SWORDS) ? SWORDS[Modules.SWORD_LOOK.chosen()] : null;
	}

	/** How far the flames go down while you burn, as a part of the screen. */
	public static float fireDown() {
		return Modules.LOW_FIRE.isOn() ? Modules.FIRE_DOWN.get() / 100F : 0F;
	}
}

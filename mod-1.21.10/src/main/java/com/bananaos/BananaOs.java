package com.bananaos;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Still called BananaOs and bananaos inside, so everyone keeps their settings and texture packs. */
public final class BananaOs {
	public static final String ID = "bananaos";

	private static final String VERSION = FabricLoader.getInstance().getModContainer("bananaclient").map(found -> found.getMetadata().getVersion().getFriendlyString()).orElse("");

	private BananaOs() {
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(ID, path);
	}

	public static ResourceLocation gui(String name) {
		return id("textures/gui/" + name + ".png");
	}

	public static Component text(String key, Object... args) {
		return Component.translatable("bananaos." + key, args);
	}

	public static String version() {
		return VERSION;
	}
}

package com.bananaos;

import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class BananaOs {
	public static final String ID = "bananaos";
	public static final String DISCORD_URL = "https://discord.gg/bananaclient";

	private static final String VERSION = version(ID).or(() -> version("bananaclient")).orElse("");

	private BananaOs() {
	}

	/** The menu alone is a mod of its own with the same files. */
	private static Optional<String> version(String mod) {
		return FabricLoader.getInstance().getModContainer(mod).map(found -> found.getMetadata().getVersion().getFriendlyString());
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	public static Identifier gui(String name) {
		return id("textures/gui/" + name + ".png");
	}

	public static Component text(String key, Object... args) {
		return Component.translatable("bananaos." + key, args);
	}

	public static String version() {
		return VERSION;
	}
}

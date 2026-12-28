package com.bananaos.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Everything Banana Client remembers, kept in config/bananaos-client.json. */
public final class ClientSettings {
	static final Logger LOGGER = LoggerFactory.getLogger("bananaos");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** HUD parts that were moved: how far across and down the free space, from 0 to 1. */
	public static final Map<String, float[]> PLACES = new HashMap<>();
	public static boolean light;
	/** Whether parts jump into line while editing the UI, instead of gliding freely. */
	public static boolean snap = true;
	public static float windowX;
	public static float windowY;
	public static Module.Tab tab = Module.Tab.UI;
	/** The key that picks up the cat. */
	public static int catKey = InputConstants.KEY_U;
	private static boolean loaded;
	private static boolean changed;
	private static int writes;
	private static int written;

	private ClientSettings() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("bananaos-client.json");
	}

	public static void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		Path file = file();
		if (!Files.exists(file)) {
			return;
		}
		try {
			read(GSON.fromJson(Files.readString(file), JsonObject.class));
		} catch (IOException | RuntimeException e) {
			LOGGER.warn("Banana Client: couldn't read {}, starting fresh where it is damaged", file, e);
		}
	}

	static void read(JsonObject json) {
		Set<String> on = new HashSet<>();
		json.getAsJsonArray("on").forEach(id -> on.add(id.getAsString()));
		JsonObject places = json.getAsJsonObject("places");
		for (Module module : Modules.ALL) {
			module.on = on.contains(module.id);
			if (places.has(module.id)) {
				JsonArray place = places.getAsJsonArray(module.id);
				PLACES.put(module.id, new float[] {place.get(0).getAsFloat(), place.get(1).getAsFloat()});
			}
		}
		light = json.get("light").getAsBoolean();
		windowX = json.get("windowX").getAsFloat();
		windowY = json.get("windowY").getAsFloat();
		String saved = json.get("tab").getAsString();
		for (Module.Tab each : Module.Tab.values()) {
			if (each.name().equals(saved)) {
				tab = each;
			}
		}
		if (json.has("snap")) {
			snap = json.get("snap").getAsBoolean();
		}
		if (json.has("catKey")) {
			try {
				catKey = InputConstants.getKey(json.get("catKey").getAsString()).getValue();
			} catch (IllegalArgumentException e) {
				catKey = InputConstants.KEY_U;
			}
		}
		if (json.has("before")) {
			// From before 1.5; left out the next time this is written.
			if (OldOptions.restore(json.getAsJsonObject("before"))) {
				Minecraft.getInstance().options.save();
			}
			save();
			flush();
		}
	}

	static JsonObject write() {
		JsonObject json = new JsonObject();
		JsonArray on = new JsonArray();
		for (Module module : Modules.ALL) {
			if (module.on) {
				on.add(module.id);
			}
		}
		json.add("on", on);
		JsonObject places = new JsonObject();
		PLACES.forEach((id, place) -> {
			JsonArray pair = new JsonArray();
			pair.add(place[0]);
			pair.add(place[1]);
			places.add(id, pair);
		});
		json.add("places", places);
		json.addProperty("light", light);
		json.addProperty("windowX", windowX);
		json.addProperty("windowY", windowY);
		json.addProperty("tab", tab.name());
		json.addProperty("snap", snap);
		// By name, as the numbers of the keys are different in newer versions of the game.
		json.addProperty("catKey", Compat.key(catKey).getName());
		return json;
	}

	/** Remembers that there is something to save. It is written by {@link #flush} when the menu closes, as the disk can be slow. */
	public static void save() {
		changed = true;
	}

	public static void flush() {
		if (changed) {
			changed = false;
			String text = GSON.toJson(write());
			int number = ++writes;
			Util.ioPool().execute(() -> writeFile(text, number));
		}
	}

	private static synchronized void writeFile(String text, int number) {
		if (number < written) {
			// A newer one was quicker.
			return;
		}
		written = number;
		Path file = file();
		Path part = file.resolveSibling(file.getFileName() + ".new");
		try {
			// Written next to the real file first, so a crash can't leave half a file.
			Files.writeString(part, text);
			Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Banana Client: couldn't save {}", file, e);
		}
	}
}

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
	/** HUD parts that were made bigger or smaller; 1 is their normal size. */
	public static final Map<String, Float> SIZES = new HashMap<>();
	/** What was picked from a list, like the pet, by what it is for. */
	private static final Map<String, String> PICKS = new HashMap<>();
	public static final float SMALLEST = 0.5F;
	public static final float BIGGEST = 3F;
	public static boolean light;
	/** Whether parts jump into line while editing the UI, instead of gliding freely. */
	public static boolean snap = true;
	public static float windowX;
	public static float windowY;
	/** How big the menu was made. */
	public static float windowW = 900;
	public static float windowH = 590;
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

	/** How big a HUD part is; 1 is normal. */
	public static float size(String id) {
		return SIZES.getOrDefault(id, 1F);
	}

	/** What was picked for something, or empty for nothing. */
	public static String pick(String what) {
		return PICKS.getOrDefault(what, "");
	}

	public static void pick(String what, String id) {
		if (id.isEmpty()) {
			PICKS.remove(what);
		} else {
			PICKS.put(what, id);
		}
		save();
	}

	private static int key(String name, int otherwise) {
		try {
			return Math.max(0, InputConstants.getKey(name).getValue());
		} catch (IllegalArgumentException e) {
			return otherwise;
		}
	}

	/** Places and sizes of the HUD, the keys of the modules and what was set about them. */
	private static void readParts(JsonObject json) {
		for (VanillaHud part : VanillaHud.values()) {
			readPlace(json.getAsJsonObject("places"), part.id);
		}
		if (json.has("sizes")) {
			json.getAsJsonObject("sizes").entrySet().forEach(entry -> SIZES.put(entry.getKey(), Math.max(SMALLEST, Math.min(BIGGEST, entry.getValue().getAsFloat()))));
		}
		for (Module module : Modules.ALL) {
			if (json.has("keys") && json.getAsJsonObject("keys").has(module.id)) {
				String name = json.getAsJsonObject("keys").get(module.id).getAsString();
				module.key = name.isEmpty() ? 0 : key(name, module.key);
			}
			for (Option option : module.options) {
				String id = module.id + "." + option.id;
				if (json.has("options") && json.getAsJsonObject("options").has(id)) {
					if (option.isKey) {
						String name = json.getAsJsonObject("options").get(id).getAsString();
						option.setKey(name.isEmpty() ? 0 : key(name, option.key()));
					} else {
						option.set(json.getAsJsonObject("options").get(id).getAsFloat());
					}
				}
			}
		}
	}

	private static void readPlace(JsonObject places, String id) {
		if (places.has(id)) {
			JsonArray place = places.getAsJsonArray(id);
			PLACES.put(id, new float[] {place.get(0).getAsFloat(), place.get(1).getAsFloat()});
		}
	}

	private static void writeParts(JsonObject json) {
		JsonObject sizes = new JsonObject();
		SIZES.forEach(sizes::addProperty);
		json.add("sizes", sizes);
		JsonObject keys = new JsonObject();
		JsonObject options = new JsonObject();
		for (Module module : Modules.ALL) {
			// Also when it has none, as some start out with one.
			keys.addProperty(module.id, module.key == 0 ? "" : Compat.key(module.key).getName());
			for (Option option : module.options) {
				if (option.isKey && !option.isNormal()) {
					options.addProperty(module.id + "." + option.id, option.key() == 0 ? "" : Compat.key(option.key()).getName());
				} else if (!option.isNormal()) {
					options.addProperty(module.id + "." + option.id, option.get());
				}
			}
		}
		json.add("keys", keys);
		json.add("options", options);
	}

	static void read(JsonObject json) {
		Set<String> on = new HashSet<>();
		json.getAsJsonArray("on").forEach(id -> on.add(id.getAsString()));
		Set<String> known = new HashSet<>();
		if (json.has("keys")) {
			known.addAll(json.getAsJsonObject("keys").keySet());
		}
		if (json.has("picks")) {
			json.getAsJsonObject("picks").entrySet().forEach(entry -> PICKS.put(entry.getKey(), entry.getValue().getAsString()));
		}
		JsonObject places = json.getAsJsonObject("places");
		for (Module module : Modules.ALL) {
			// One that is new since the file was written keeps how it starts out.
			module.on = on.contains(module.id) || module.startsOn && !known.contains(module.id);
			readPlace(places, module.id);
		}
		light = json.get("light").getAsBoolean();
		windowX = json.get("windowX").getAsFloat();
		windowY = json.get("windowY").getAsFloat();
		if (json.has("windowW") && json.has("windowH")) {
			windowW = json.get("windowW").getAsFloat();
			windowH = json.get("windowH").getAsFloat();
		}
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
			catKey = key(json.get("catKey").getAsString(), InputConstants.KEY_U);
		}
		readParts(json);
		if (light && Settings.THEME.isNormal()) {
			// From before the themes, when there was only a switch for white.
			Settings.THEME.set(Settings.WHITE);
		}
		light = Settings.THEME.chosen() == Settings.WHITE;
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
		json.addProperty("windowW", windowW);
		json.addProperty("windowH", windowH);
		json.addProperty("tab", tab.name());
		json.addProperty("snap", snap);
		// By name, as the numbers of the keys are different in newer versions of the game.
		json.addProperty("catKey", Compat.key(catKey).getName());
		JsonObject picks = new JsonObject();
		PICKS.forEach(picks::addProperty);
		json.add("picks", picks);
		writeParts(json);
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

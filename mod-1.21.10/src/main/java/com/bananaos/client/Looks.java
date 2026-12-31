package com.bananaos.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Everything about a player that others with Banana Client can see. Ids are empty for none, and an id this version
 * doesn't know counts as none, as it may come from a newer one.
 *
 * @param cat id of the cat's module, like "jakes_cat"
 * @param place where the cat is: HEAD, SHOULDER, ARMS or GROUND
 * @param spot x, y, z and the way it faces while the cat is on the ground, or null
 * @param petPlace where the pet is: empty while it follows, ARMS or GROUND
 * @param petSpot the same as spot, for a pet that was set down
 * @param cape MEMBER, BOOSTER or GOLD, or empty for none
 * @param emote what they are doing right now, only for the owners
 * @param emoteNumber goes up with every emote that starts
 * @param rank what they are in our Discord. The server says so, nobody can send it themselves
 */
public record Looks(String cat, int lights, int twinkle, boolean ears, String place, double @Nullable [] spot, String pet, float petSize, String petPlace, double @Nullable [] petSpot, String totem, String kill, String cape, String emote, int emoteNumber, Rank rank) {
	/** What you are wearing yourself, right now. */
	public static Looks mine() {
		String cat = "";
		for (Module module : new Module[] {Modules.BANANAS, Modules.JAKES_CAT, Modules.FIVES_CAT}) {
			cat = module.isOn() ? module.id : cat;
		}
		return new Looks(cat, Modules.CAT_LIGHTS.chosen(), Modules.CAT_TWINKLE.chosen(), Modules.CAT_EARS.isOn(), CatLife.placeName(), CatLife.shownSpot(),
			ClientSettings.pick("pet"), Pets.size(), Pets.placeName(), Pets.shownSpot(),
			Modules.TOTEM_POPS.isOn() ? Modules.TOTEM_EFFECT.shown().getString() : "", Modules.KILL_EFFECTS.isOn() ? Modules.KILL_EFFECT.shown().getString() : "",
			Capes.mine(), Emotes.current(), Emotes.number(), Rank.yours());
	}

	/** What a player wears, or null when they don't use Banana Client or aren't online with it. */
	@Nullable
	public static Looks of(UUID player) {
		return isYou(player) ? mine() : Online.looks(player);
	}

	public static boolean isYou(UUID player) {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player != null && minecraft.player.getUUID().equals(player);
	}

	/** The same by the number an entity has in this world, which is all the game keeps for drawing. */
	@Nullable
	public static Looks of(int entity) {
		Minecraft minecraft = Minecraft.getInstance();
		Entity found = minecraft.level == null ? null : minecraft.level.getEntity(entity);
		return found instanceof net.minecraft.world.entity.player.Player ? of(found.getUUID()) : null;
	}

	public JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("cat", this.cat);
		json.addProperty("lights", this.lights);
		json.addProperty("twinkle", this.twinkle);
		json.addProperty("ears", this.ears);
		json.addProperty("place", this.place);
		spot(json, "spot", this.spot);
		json.addProperty("pet", this.pet);
		json.addProperty("petSize", this.petSize);
		json.addProperty("petPlace", this.petPlace);
		spot(json, "petSpot", this.petSpot);
		json.addProperty("totem", this.totem);
		json.addProperty("kill", this.kill);
		json.addProperty("cape", this.cape);
		json.addProperty("emote", this.emote);
		json.addProperty("emoteNumber", this.emoteNumber);
		return json;
	}

	/** Reads what somebody else sent. Never trust it: everything is cut to size, and anything missing is nothing. */
	public static Looks fromJson(JsonObject json) {
		return new Looks(text(json, "cat"), Math.max(0, Math.min(3, whole(json, "lights"))), Math.max(0, Math.min(2, whole(json, "twinkle"))), json.has("ears") && json.get("ears").getAsBoolean(), text(json, "place"), spot(json, "spot"),
			text(json, "pet"), json.has("petSize") && Float.isFinite(json.get("petSize").getAsFloat()) ? json.get("petSize").getAsFloat() : 1F, text(json, "petPlace"), spot(json, "petSpot"), text(json, "totem"), text(json, "kill"),
			text(json, "cape"), text(json, "emote"), whole(json, "emoteNumber"), Rank.byName(text(json, "rank")));
	}

	private static void spot(JsonObject json, String name, double @Nullable [] spot) {
		if (spot != null) {
			com.google.gson.JsonArray numbers = new com.google.gson.JsonArray();
			for (double each : spot) {
				numbers.add(Math.round(each * 100) / 100.0);
			}
			json.add(name, numbers);
		}
	}

	private static double @Nullable [] spot(JsonObject json, String name) {
		if (!json.has(name) || !json.get(name).isJsonArray() || json.getAsJsonArray(name).size() != 4) {
			return null;
		}
		double[] spot = new double[4];
		for (int i = 0; i < 4; i++) {
			spot[i] = json.getAsJsonArray(name).get(i).getAsDouble();
			if (!Double.isFinite(spot[i]) || Math.abs(spot[i]) > 40_000_000) {
				throw new JsonParseException("No such place");
			}
		}
		return spot;
	}

	private static String text(JsonObject json, String name) {
		String text = json.has(name) ? json.get(name).getAsString() : "";
		return text.length() > 32 ? "" : text;
	}

	private static int whole(JsonObject json, String name) {
		return json.has(name) ? json.get(name).getAsInt() : 0;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Looks looks && this.toJson().equals(looks.toJson());
	}

	@Override
	public int hashCode() {
		return this.toJson().hashCode();
	}
}

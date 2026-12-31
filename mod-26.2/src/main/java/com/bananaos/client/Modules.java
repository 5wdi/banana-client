package com.bananaos.client;

import com.bananaos.BananaOs;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;

/** Every module of Banana Client. None of them give an unfair advantage. */
public final class Modules {
	public static final List<Module> ALL = new ArrayList<>();
	public static final List<Module.Hud> HUDS = new ArrayList<>();

	/** The heading the next modules stand under. */
	private static String section = "";

	public static final BananaHotbar BANANA_HOTBAR = new BananaHotbar();
	public static final HudMore.Stopwatch STOPWATCH = new HudMore.Stopwatch();
	public static final Module.Hud FIGHT_STATS = HudMore.stats();

	static {
		section = "Hotbar and fights";
		hud(BANANA_HOTBAR);
		hud(new HudWidgets.Keystrokes());
		hud(new HudWidgets.Clicks());
		hud(new HudWidgets.Combo());
		hud(new HudWidgets.Armor());
		hud(new HudWidgets.Potions());
		section = "You";
		hud(new HudMore.Held());
		hud(new HudMore.Backpack());
		hud(HudMore.slots());
		hud(HudMore.food());
		hud(HudMore.experience());
		hud(new HudWidgets.Speed());
		hud(HudMore.moving());
		hud(HudMore.walked());
		hud(HudMore.jumps());
		hud(HudMore.fall());
		section = "The world";
		hud(new HudWidgets.Coordinates());
		hud(new HudWidgets.Compass());
		hud(HudMore.facing());
		hud(HudMore.biome());
		hud(HudMore.day());
		hud(HudMore.weather());
		hud(HudMore.light());
		hud(HudMore.lookingAt());
		hud(HudMore.chunk());
		hud(HudMore.portal());
		section = "Game and server";
		hud(new HudWidgets.Fps());
		hud(new HudWidgets.Ping());
		hud(new HudWidgets.Memory());
		hud(HudMore.server());
		hud(HudMore.players());
		section = "Time";
		hud(new HudWidgets.Clock());
		hud(HudMore.date());
		hud(new HudWidgets.PlayTime());
		hud(STOPWATCH);
		hud(new HudMore.Break());
		section = "Music";
		hud(Music.CARD);
		hud(Music.BAR);
		section = "Fun";
		hud(new HudMore.Dancer());
		hud(new HudMore.NameCard());
		section = "On your screen";
		hud(HudMore.cooldown());
		hud(new HudMore.Supplies());
		hud(HudMore.totems());
		hud(HudMore.arrows());
		hud(HudMore.shield());
		hud(HudMore.reach());
		hud(FIGHT_STATS);
		section = "";
		ALL.add(Music.LYRICS);
		ALL.add(Settings.MODULE);
	}

	public static final Module CAT_EARS = cosmetic("cat_ears", "ears", "Cat Ears", "Fluffy ears that twitch");
	/** Still called head_cat in the settings file, so it stays on for everyone who had it on before 1.6. */
	public static final Module BANANAS = cat("head_cat", "Bananas", "The orange cat, on your head");
	public static final Module JAKES_CAT = cat("jakes_cat", "Jakes Cat", "The gray tabby, on your head");
	public static final Module FIVES_CAT = cat("5wdis_cat", "5wdis Cat", "The brown tabby, on your head");

	public static final Module CAPE = cosmetic("banana_cape", "shield", "Banana Cape", "Yellow, purple for boosters, gold for staff");
	public static final Option CAPE_LOOK = Option.choice("cape", "Which cape", 0, "My best one", "Yellow", "Purple", "Gold");
	public static final Module TAKE_THE_L = cosmetic("take_the_l", "walk", "Take the L", "Press the key while you play");
	public static final Option EMOTE_CAMERA = Option.choice("camera", "Look at yourself", 1, "Off", "On");

	/** All cats share these. */
	public static final Option CAT_PET = Option.key("pet", "Pet your cat or pet", InputConstants.KEY_H);
	public static final Option CAT_SIT = Option.key("sit", "Set it down, or call it back", InputConstants.KEY_J);
	public static final Option CAT_LIGHTS = Option.choice("lights", "Christmas lights", 0, "Off", "Colorful", "Warm", "Banana");
	public static final Option CAT_TWINKLE = Option.choice("twinkle", "Blinking", 1, "Off", "Slow", "Fast");
	public static final Option CAT_MOVES = Option.choice("cat_moves", "How playful it is", 1, "Calm", "Normal", "Playful");

	/** Holding its key zooms in, once it is on. */
	public static final Module ZOOM = first("Camera and hands", "zoom", "find", "Zoom", "Hold the key to look closer");
	public static final Option ZOOM_TIMES = Option.number("times", "Zoom", 1.5F, 15, 0.5F, 4, "x");
	public static final Option ZOOM_SMOOTH = Option.choice("smooth", "Smooth", 1, "Off", "On");

	public static final Module HAND_VIEW = visual("hand_view", "eye", "Hand FOV", "Make your hands smaller");
	public static final Option HAND_FOV = Option.number("fov", "Hand FOV", 40, 140, 1, 125, "");
	public static final Option HAND_UP = Option.number("up", "Height", -50, 100, 5, 40, "%");
	public static final Option HAND_IN = Option.number("in", "Closer together", -50, 100, 5, 0, "%");

	public static final Module FREE_LOOK = visual("free_look", "eye", "Free Look", "Look around while you walk on");
	public static final Option FREE_LOOK_KEY = Option.choice("mode", "The key", 0, "Hold it", "Press once");

	public static final Module BANANA_BLUR = visual("banana_blur", "sparkle", "Banana Blur", "Motion blur when you move");
	public static final Option BLUR_STRENGTH = Option.number("strength", "Strength", 10, 90, 5, 55, "%");

	public static final Module HAND_SWAY = visual("hand_sway", "mouse", "Hand Sway", "Your hands follow the camera softly");
	public static final Option SWAY_MUCH = Option.number("much", "How much", 20, 200, 10, 100, "%");
	public static final Module HAND_FLOAT = visual("hand_float", "up", "Floating Hands", "Your hands float up and down");
	public static final Option FLOAT_FAST = Option.choice("fast", "How fast", 1, "Slow", "Normal", "Fast");
	public static final Module MOVIE_BARS = visual("movie_bars", "monitor", "Movie Bars", "Black bars like at the cinema");
	public static final Option BARS_SIZE = Option.number("size", "How big", 4, 20, 1, 10, "%");
	public static final Module COLOR_FILTER = visual("color_filter", "brush", "Color Filter", "A color over everything you see");
	public static final Option FILTER_COLOR = Option.choice("color", "Color", 0, "Warm", "Cold", "Pink", "Purple", "Old", "Green", "Menu color");
	public static final Option FILTER_STRENGTH = Option.number("strength", "Strength", 5, 100, 5, 35, "%");
	public static final Module SOFT_EDGES = visual("soft_edges", "fullscreen", "Soft Edges", "The edges of the screen get darker");
	public static final Option EDGES_COLOR = Option.choice("color", "Color", 0, "Dark", "Menu color");
	public static final Option EDGES_STRENGTH = Option.number("strength", "Strength", 10, 100, 5, 60, "%");

	public static final Module WEATHER = first("In the world", "my_weather", "sun", "My Weather", "Sun or rain, just for you");
	public static final Option WEATHER_KIND = Option.choice("kind", "Weather", 0, "Sunny", "Rain", "Thunderstorm");
	public static final Module BIOME_TITLES = visual("biome_titles", "compass", "Biome Titles", "The name of every new place");

	public static final Module CHAT_TWEAKS = first("Chat, names and Discord", "chat_tweaks", "subtitles", "Chat Tweaks", "Time, repeats and your name");
	public static final Option CHAT_TIME = Option.choice("time", "Show the time", 1, "Off", "24 h", "12 h");
	public static final Option CHAT_STACK = Option.choice("stack", "Stack repeats (x3)", 1, "Off", "On");
	public static final Option CHAT_NAME = Option.choice("name", "Light up my name", 1, "Off", "On");
	public static final Option CHAT_SMOOTH = Option.choice("smooth", "Smooth messages", 1, "Off", "On");
	public static final Option CHAT_HISTORY = Option.choice("history", "Longer history", 1, "Off", "On");

	public static final Module SMOOTH_TAB = visual("smooth_tab", "down", "Smooth Tab", "The player list rolls down");
	public static final Option TAB_SIZE = Option.number("tab_size", "Size of the player list", 40, 130, 5, 100, "%");
	public static final Option TAB_MOTION = Option.choice("tab_motion", "The player list", 0, "Rolls in", "Slides in");
	public static final Option TAB_SPEED = Option.choice("tab_speed", "How fast", 1, "Slow", "Normal", "Fast");
	public static final Module NAME_LOGO = visual("name_logo", "access", "Banana Logo", "A banana next to players who use this");
	public static final Option LOGO_WHERE = Option.choice("logo_where", "The banana next to names", 0, "Everywhere", "Only in Tab", "Only over heads");

	public static final Module TOTEM_POPS = first("Effects", "totem_pops", "sparkle", "Totem Pops", "Your own effect when a totem pops");
	public static final Option TOTEM_EFFECT = Option.choice("effect", "Effect", 0, "Leaves", "Explosion", "Bananas", "Hearts", "Fireworks", "Snow", "Lightning", "Black Hole");
	public static final Option TOTEM_SIZE = Option.choice("size", "Size", 0, "Normal", "Big");
	public static final Module KILL_EFFECTS = visual("kill_effects", "swords", "Kill Effects", "Something nice when you win a fight");
	public static final Option KILL_EFFECT = Option.choice("effect", "Effect", 1, "Leaves", "Explosion", "Bananas", "Hearts", "Fireworks", "Snow", "Lightning", "Black Hole");
	public static final Option KILL_SIZE = Option.choice("size", "Size", 0, "Normal", "Big");

	/** Fights. All of it only shows what you could see or know anyway. */
	public static final Module CROSSHAIR = pvp("Looks", "crosshair", "find", "Crosshair", "Make your own");
	public static final Option CROSS_KIND = Option.choice("kind", "Shape", 0, "Cross", "T", "Dot", "Circle", "Banana");
	public static final Option CROSS_COLOR = Option.choice("color", "Color", 0, "White", "Menu color", "Green", "Red", "Blue", "Pink");
	public static final Option CROSS_SIZE = Option.number("size", "Length", 1, 20, 1, 7, "");
	public static final Option CROSS_GAP = Option.number("gap", "Gap", 0, 14, 1, 3, "");
	public static final Option CROSS_THICK = Option.number("thick", "Thickness", 1, 6, 0.5F, 2, "");
	public static final Option CROSS_DOT = Option.choice("dot", "Dot in the middle", 0, "Off", "On");
	public static final Option CROSS_BORDER = Option.choice("border", "Dark border", 1, "Off", "On");
	public static final Option CROSS_MOVES = Option.choice("moves", "Opens when you move", 0, "Off", "On");
	public static final Option CROSS_HIT = Option.choice("hit", "Turns red when you hit", 1, "Off", "On");
	public static final Module LOW_FIRE = pvp("Looks", "low_fire", "down", "Low Fire", "See more while you burn");
	public static final Option FIRE_DOWN = Option.number("down", "How far down", 10, 60, 5, 30, "%");
	public static final Module LOW_HEALTH = pvp("Warnings", "low_health", "bell", "Low Health", "Red edges when you are in danger");
	public static final Option LOW_HEALTH_AT = Option.number("at", "From how many hearts", 1, 8, 0.5F, 3, "");
	public static final Option LOW_HEALTH_SOUND = Option.choice("sound", "Heartbeat", 1, "Off", "On");
	public static final Module ARMOR_WARNING = pvp("Warnings", "armor_warning", "shield", "Armor Warning", "Tells you before your armor breaks");
	public static final Option ARMOR_WARNING_AT = Option.number("at", "When this much is left", 5, 40, 5, 10, "%");

	public static final Module BANANA_SWORD = texture("banana_sword", "swords", "Banana Sword", "All your swords are bananas");
	public static final Option SWORD_LOOK = Option.choice("look", "Which banana", 0, "Ripe", "Green", "Purple", "Gold");
	public static final Module BANANA_TOTEM = texture("banana_totem", "shield", "Banana Totem", "Your totem is a small banana");
	public static final Option TOTEM_LOOK = Option.choice("look", "Which banana", 0, "Ripe", "Green", "Purple", "Gold");

	public static final Option BREAK_AFTER = Option.number("after", "Remind me every", 10, 180, 5, 45, " min");
	public static final Option STOPWATCH_KEY = Option.key("start", "Start and stop", 0);
	public static final Option STOPWATCH_CLEAR = Option.key("clear", "Back to zero", 0);

	public static final Module DISCORD_STATUS = visual("discord_status", "chat", "Discord Status", "Shows Banana Client on your profile");
	public static final Option DISCORD_SERVER = Option.choice("server", "Show the server", 1, "Off", "On");

	static {
		for (Module module : List.of(SMOOTH_TAB, NAME_LOGO, DISCORD_STATUS, CAPE, TAKE_THE_L)) {
			module.startsOn = true;
			module.on = true;
		}
		SMOOTH_TAB.options.addAll(List.of(TAB_SIZE, TAB_MOTION, TAB_SPEED));
		NAME_LOGO.options.add(LOGO_WHERE);
		TOTEM_POPS.options.add(TOTEM_EFFECT);
		TOTEM_POPS.options.add(TOTEM_SIZE);
		KILL_EFFECTS.options.add(KILL_EFFECT);
		KILL_EFFECTS.options.add(KILL_SIZE);
		DISCORD_STATUS.options.add(DISCORD_SERVER);
		for (Module cat : List.of(BANANAS, JAKES_CAT, FIVES_CAT)) {
			cat.options.addAll(List.of(CAT_PET, CAT_SIT, CAT_MOVES, CAT_LIGHTS, CAT_TWINKLE));
		}
		HAND_SWAY.options.add(SWAY_MUCH);
		HAND_FLOAT.options.add(FLOAT_FAST);
		MOVIE_BARS.options.add(BARS_SIZE);
		COLOR_FILTER.options.addAll(List.of(FILTER_COLOR, FILTER_STRENGTH));
		SOFT_EDGES.options.addAll(List.of(EDGES_COLOR, EDGES_STRENGTH));
		WEATHER.options.add(WEATHER_KIND);
		CROSSHAIR.options.addAll(List.of(CROSS_KIND, CROSS_COLOR, CROSS_SIZE, CROSS_GAP, CROSS_THICK, CROSS_DOT, CROSS_BORDER, CROSS_MOVES, CROSS_HIT));
		LOW_FIRE.options.add(FIRE_DOWN);
		LOW_HEALTH.options.addAll(List.of(LOW_HEALTH_AT, LOW_HEALTH_SOUND));
		ARMOR_WARNING.options.addAll(List.of(ARMOR_WARNING_AT));
		BANANA_SWORD.options.add(SWORD_LOOK);
		BANANA_TOTEM.options.add(TOTEM_LOOK);
		// Which banana it may be goes with the rank, like the bananas next to names.
		SWORD_LOOK.needs = new Rank[] {null, null, Rank.BOOSTER, Rank.STAFF};
		TOTEM_LOOK.needs = SWORD_LOOK.needs;
		CAPE_LOOK.needs = SWORD_LOOK.needs;
		CAPE.options.add(CAPE_LOOK);
		TAKE_THE_L.options.add(EMOTE_CAMERA);
		TAKE_THE_L.needs = Rank.OWNER;
		TAKE_THE_L.key = InputConstants.KEY_B;
		STOPWATCH.options.addAll(List.of(STOPWATCH_KEY, STOPWATCH_CLEAR));
		HUDS.stream().filter(hud -> hud.id.equals("break_reminder")).forEach(hud -> hud.options.add(BREAK_AFTER));
		FREE_LOOK.holdsKey = true;
		FREE_LOOK.key = InputConstants.KEY_LALT;
		FREE_LOOK.options.add(FREE_LOOK_KEY);
		BANANA_BLUR.options.add(BLUR_STRENGTH);
		CHAT_TWEAKS.options.addAll(List.of(CHAT_TIME, CHAT_STACK, CHAT_NAME, CHAT_SMOOTH, CHAT_HISTORY));
		ZOOM.holdsKey = true;
		ZOOM.key = InputConstants.KEY_C;
		ZOOM.options.add(ZOOM_TIMES);
		ZOOM.options.add(ZOOM_SMOOTH);
		HAND_VIEW.options.add(HAND_FOV);
		HAND_VIEW.options.add(HAND_UP);
		HAND_VIEW.options.add(HAND_IN);
	}

	private Modules() {
	}

	private static Module first(String heading, String id, String symbol, String name, String description) {
		section = heading;
		return visual(id, symbol, name, description);
	}

	private static Module pvp(String heading, String id, String symbol, String name, String description) {
		Module module = new Module(Module.Tab.PVP, id, symbol, name, description);
		module.section = heading;
		ALL.add(module);
		return module;
	}

	private static Module texture(String id, String symbol, String name, String description) {
		Module module = new Module(Module.Tab.TEXTURES, id, symbol, name, description);
		ALL.add(module);
		return module;
	}

	private static Module visual(String id, String symbol, String name, String description) {
		Module module = new Module(Module.Tab.VISUALS, id, symbol, name, description);
		module.section = section;
		ALL.add(module);
		return module;
	}

	/** Turns modules on and off with their own keys while playing, and looks after the cat and the pet. */
	public static void pressed(int key) {
		if (key == CAT_PET.key()) {
			if (!Pets.pet() && CatLife.hasCat()) {
				CatLife.pet();
			}
		} else if (key == CAT_SIT.key() && !Pets.setDown() && CatLife.hasCat()) {
			CatLife.sitDown();
		}
		if (STOPWATCH.isOn() && key == STOPWATCH_KEY.key()) {
			STOPWATCH.press();
		} else if (STOPWATCH.isOn() && key == STOPWATCH_CLEAR.key()) {
			STOPWATCH.clear();
		}
		for (Module module : ALL) {
			if (module.key == key && !module.isHidden()) {
				if (module == FREE_LOOK) {
					FreeLook.key(true);
				} else if (module == TAKE_THE_L) {
					if (module.isOn()) {
						Emotes.pressed();
					}
				} else if (module.holdsKey) {
					Zoom.hold(true);
				} else {
					module.set(!module.isOn());
					ClientSettings.flush();
					Compat.hint(BananaOs.text(module.isOn() ? "client.key.on" : "client.key.off", module.name));
				}
			}
		}
	}

	public static void released(int key) {
		if (FREE_LOOK.key == key) {
			FreeLook.key(false);
		}
		if (ZOOM.key == key) {
			Zoom.hold(false);
		}
	}

	private static void hud(Module.Hud hud) {
		hud.section = section;
		ALL.add(hud);
		HUDS.add(hud);
	}

	/** There is room for one cat, so turning one on takes the others off. */
	private static Module cat(String id, String name, String description) {
		Module module = new Module(Module.Tab.COSMETICS, id, "cat", name, description) {
			@Override
			public void set(boolean on) {
				if (on) {
					BANANAS.on = false;
					JAKES_CAT.on = false;
					FIVES_CAT.on = false;
				}
				super.set(on);
			}
		};
		ALL.add(module);
		return module;
	}

	private static Module cosmetic(String id, String symbol, String name, String description) {
		Module module = new Module(Module.Tab.COSMETICS, id, symbol, name, description);
		ALL.add(module);
		return module;
	}
}

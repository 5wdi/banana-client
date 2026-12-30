package com.bananaos.client;

import com.bananaos.BananaOs;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;

/** Every module of Banana Client. None of them give an unfair advantage. */
public final class Modules {
	public static final List<Module> ALL = new ArrayList<>();
	public static final List<Module.Hud> HUDS = new ArrayList<>();

	public static final BananaHotbar BANANA_HOTBAR = new BananaHotbar();

	static {
		hud(BANANA_HOTBAR);
		hud(new HudWidgets.Keystrokes());
		hud(new HudWidgets.Fps());
		hud(new HudWidgets.Ping());
		hud(new HudWidgets.Clicks());
		hud(new HudWidgets.Coordinates());
		hud(new HudWidgets.Compass());
		hud(new HudWidgets.Clock());
		hud(new HudWidgets.Armor());
		hud(new HudWidgets.Potions());
		hud(new HudWidgets.Speed());
		hud(new HudWidgets.Combo());
		hud(new HudWidgets.Memory());
		hud(new HudWidgets.PlayTime());
		hud(Music.CARD);
		hud(Music.BAR);
		ALL.add(Music.LYRICS);
		ALL.add(Settings.MODULE);
	}

	public static final Module CAT_EARS = cosmetic("cat_ears", "ears", "Cat Ears", "Fluffy ears that twitch");
	/** Still called head_cat in the settings file, so it stays on for everyone who had it on before 1.6. */
	public static final Module BANANAS = cat("head_cat", "Bananas", "The orange cat, on your head");
	public static final Module JAKES_CAT = cat("jakes_cat", "Jakes Cat", "The gray tabby, on your head");
	public static final Module FIVES_CAT = cat("5wdis_cat", "5wdis Cat", "The brown tabby, on your head");

	/** All cats share these. */
	public static final Option CAT_PET = Option.key("pet", "Pet your cat or pet", InputConstants.KEY_H);
	public static final Option CAT_SIT = Option.key("sit", "Set it down, or call it back", InputConstants.KEY_J);
	public static final Option CAT_LIGHTS = Option.choice("lights", "Christmas lights", 0, "Off", "Colorful", "Warm", "Banana");
	public static final Option CAT_TWINKLE = Option.choice("twinkle", "Blinking", 1, "Off", "Slow", "Fast");
	public static final Option CAT_MOVES = Option.choice("cat_moves", "How playful it is", 1, "Calm", "Normal", "Playful");

	/** Holding its key zooms in, once it is on. */
	public static final Module ZOOM = visual("zoom", "find", "Zoom", "Hold the key to look closer");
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

	public static final Module CHAT_TWEAKS = visual("chat_tweaks", "subtitles", "Chat Tweaks", "Time, repeats and your name");
	public static final Option CHAT_TIME = Option.choice("time", "Show the time", 1, "Off", "24 h", "12 h");
	public static final Option CHAT_STACK = Option.choice("stack", "Stack repeats (x3)", 1, "Off", "On");
	public static final Option CHAT_NAME = Option.choice("name", "Light up my name", 1, "Off", "On");
	public static final Option CHAT_SMOOTH = Option.choice("smooth", "Smooth messages", 1, "Off", "On");
	public static final Option CHAT_HISTORY = Option.choice("history", "Longer history", 1, "Off", "On");

	public static final Module SMOOTH_TAB = visual("smooth_tab", "down", "Smooth Tab", "The player list rolls down");
	public static final Option TAB_MOTION = Option.choice("tab_motion", "The player list", 0, "Rolls in", "Slides in");
	public static final Option TAB_SPEED = Option.choice("tab_speed", "How fast", 1, "Slow", "Normal", "Fast");
	public static final Module NAME_LOGO = visual("name_logo", "access", "Banana Logo", "A banana next to players who use this");
	public static final Option LOGO_WHERE = Option.choice("logo_where", "The banana next to names", 0, "Everywhere", "Only in Tab", "Only over heads");

	public static final Module TOTEM_POPS = visual("totem_pops", "sparkle", "Totem Pops", "Your own effect when a totem pops");
	public static final Option TOTEM_EFFECT = Option.choice("effect", "Effect", 0, "Leaves", "Explosion", "Bananas", "Hearts", "Fireworks", "Snow", "Lightning", "Black Hole");
	public static final Option TOTEM_SIZE = Option.choice("size", "Size", 0, "Normal", "Big");
	public static final Module KILL_EFFECTS = visual("kill_effects", "swords", "Kill Effects", "Something nice when you win a fight");
	public static final Option KILL_EFFECT = Option.choice("effect", "Effect", 1, "Leaves", "Explosion", "Bananas", "Hearts", "Fireworks", "Snow", "Lightning", "Black Hole");
	public static final Option KILL_SIZE = Option.choice("size", "Size", 0, "Normal", "Big");

	public static final Module DISCORD_STATUS = visual("discord_status", "chat", "Discord Status", "Shows Banana Client on your profile");
	public static final Option DISCORD_SERVER = Option.choice("server", "Show the server", 1, "Off", "On");

	static {
		for (Module module : List.of(SMOOTH_TAB, NAME_LOGO, DISCORD_STATUS)) {
			module.startsOn = true;
			module.on = true;
		}
		SMOOTH_TAB.options.addAll(List.of(TAB_MOTION, TAB_SPEED));
		NAME_LOGO.options.add(LOGO_WHERE);
		TOTEM_POPS.options.add(TOTEM_EFFECT);
		TOTEM_POPS.options.add(TOTEM_SIZE);
		KILL_EFFECTS.options.add(KILL_EFFECT);
		KILL_EFFECTS.options.add(KILL_SIZE);
		DISCORD_STATUS.options.add(DISCORD_SERVER);
		for (Module cat : List.of(BANANAS, JAKES_CAT, FIVES_CAT)) {
			cat.options.addAll(List.of(CAT_PET, CAT_SIT, CAT_MOVES, CAT_LIGHTS, CAT_TWINKLE));
		}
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

	private static Module visual(String id, String symbol, String name, String description) {
		Module module = new Module(Module.Tab.VISUALS, id, symbol, name, description);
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
		for (Module module : ALL) {
			if (module.key == key) {
				if (module == FREE_LOOK) {
					FreeLook.key(true);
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

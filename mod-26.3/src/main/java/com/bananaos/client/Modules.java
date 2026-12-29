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
	}

	public static final Module CAT_EARS = cosmetic("cat_ears", "ears", "Cat Ears", "Fluffy ears that twitch");
	/** Still called head_cat in the settings file, so it stays on for everyone who had it on before 1.6. */
	public static final Module BANANAS = cat("head_cat", "Bananas", "The orange cat, on your head");
	public static final Module JAKES_CAT = cat("jakes_cat", "Jakes Cat", "The gray tabby, on your head");

	/** Holding its key zooms in, once it is on. */
	public static final Module ZOOM = visual("zoom", "find", "Zoom", "Hold the key to look closer");
	public static final Option ZOOM_TIMES = Option.number("times", "Zoom", 1.5F, 15, 0.5F, 4, "x");
	public static final Option ZOOM_SMOOTH = Option.choice("smooth", "Smooth", 1, "Off", "On");

	public static final Module HAND_VIEW = visual("hand_view", "eye", "Hand FOV", "Make your hands smaller");
	public static final Option HAND_FOV = Option.number("fov", "Hand FOV", 40, 140, 1, 125, "");
	public static final Option HAND_UP = Option.number("up", "Height", -50, 100, 5, 40, "%");
	public static final Option HAND_IN = Option.number("in", "Closer together", -50, 100, 5, 0, "%");

	static {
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

	/** Turns modules on and off with their own keys while playing. */
	public static void pressed(int key) {
		for (Module module : ALL) {
			if (module.key == key) {
				if (module.holdsKey) {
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
		if (ZOOM.key == key) {
			Zoom.hold(false);
		}
	}

	private static void hud(Module.Hud hud) {
		ALL.add(hud);
		HUDS.add(hud);
	}

	/** There is room for one cat, so turning one on takes the other one off. */
	private static Module cat(String id, String name, String description) {
		Module module = new Module(Module.Tab.COSMETICS, id, "cat", name, description) {
			@Override
			public void set(boolean on) {
				if (on) {
					BANANAS.on = false;
					JAKES_CAT.on = false;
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

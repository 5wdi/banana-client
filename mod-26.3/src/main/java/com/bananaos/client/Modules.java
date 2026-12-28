package com.bananaos.client;

import java.util.ArrayList;
import java.util.List;

/** Every module of Banana Client. None of them give an unfair advantage. */
public final class Modules {
	public static final List<Module> ALL = new ArrayList<>();
	public static final List<Module.Hud> HUDS = new ArrayList<>();

	static {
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
	public static final Module HEAD_CAT = cosmetic("head_cat", "cat", "Head Cat", "A cat on your head that rolls onto its back");

	private Modules() {
	}

	private static void hud(Module.Hud hud) {
		ALL.add(hud);
		HUDS.add(hud);
	}

	private static Module cosmetic(String id, String symbol, String name, String description) {
		Module module = new Module(Module.Tab.COSMETICS, id, symbol, name, description);
		ALL.add(module);
		return module;
	}
}

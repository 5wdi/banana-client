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
	/** Still called head_cat in the settings file, so it stays on for everyone who had it on before 1.6. */
	public static final Module BANANAS = cat("head_cat", "Bananas", "The orange cat, on your head");
	public static final Module JAKES_CAT = cat("jakes_cat", "Jakes Cat", "The gray tabby, on your head");

	private Modules() {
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

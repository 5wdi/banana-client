package com.bananaos.client;

import java.util.List;

/** What can be set in the Settings tab. It is kept like the options of any other module, only that this one has no card. */
public final class Settings {
	public static final Module MODULE = new Module(Module.Tab.SETTINGS, "settings", "gear", "Settings", "Everything you can change");

	public static final int DARK = 0;
	public static final int WHITE = 1;
	public static final int NEW_YEAR = 2;

	public static final Option THEME = Option.choice("theme", "Theme", DARK, "Dark", "White", "New Year");
	public static final Option ACCENT = Option.choice("accent", "Color", 0, "Banana", "Pink", "Blue", "Green", "Purple", "Red");
	public static final Option FONT = Option.choice("font", "Smooth letters in all of Minecraft", 1, "Off", "On");
	public static final Option SCALE = Option.choice("scale", "Size of the menu and the HUD", 1, "Small", "Normal", "Big");
	public static final Option LIGHTS = Option.choice("lights_moving", "Moving lights behind the menu", 1, "Off", "On");
	public static final Option BLUR = Option.choice("blur", "Blur the game behind the menu", 1, "Off", "On");

	public static final Option CLICKS = Option.choice("clicks", "Soft click sounds", 2, "Off", "This menu", "Everywhere");
	public static final Option CLICK_SOUND = Option.choice("click_sound", "Which click", 0, "Soft", "Bubble", "Key");
	public static final Option CLICK_VOLUME = Option.number("click_volume", "How loud clicks are", 5, 100, 5, 60, "%");
	public static final Option MESSAGES = Option.choice("messages", "Small messages at the top right", 2, "Off", "Silent", "With sound");

	public static final Option OTHER_CATS = Option.choice("other_cats", "Cats and ears of other players", 1, "Hide", "Show");
	public static final Option OTHER_PETS = Option.choice("other_pets", "Pets of other players", 1, "Hide", "Show");
	public static final Option NAMES = Option.choice("names", "Names next to cats and pets", 2, "Off", "Only mine", "Everyone");

	private static final int[][] ACCENTS = {{0xFFFFD23F, 0xFFFF9F1C}, {0xFFFF9AD0, 0xFFFF5FA8}, {0xFF6FD0FF, 0xFF3D9BFF}, {0xFF8BE978, 0xFF3FC46B}, {0xFFC7A4FF, 0xFF9A6BFF}, {0xFFFF9C8A, 0xFFFF5D55}};
	private static final float[] SCALES = {0.85F, 1F, 1.15F};

	static {
		MODULE.options.addAll(List.of(THEME, ACCENT, FONT, SCALE, LIGHTS, BLUR, CLICKS, CLICK_SOUND, CLICK_VOLUME, MESSAGES, OTHER_CATS, OTHER_PETS, NAMES));
		THEME.changed = () -> ClientSettings.light = THEME.chosen() == WHITE;
		ACCENT.changed = () -> {
			HudRenderer.YELLOW = ACCENTS[ACCENT.chosen()][0];
			HudRenderer.ORANGE = ACCENTS[ACCENT.chosen()][1];
		};
	}

	private Settings() {
	}

	/** How big everything of ours is, compared to normal. */
	public static float scale() {
		return SCALES[SCALE.chosen()];
	}

	public static boolean newYear() {
		return THEME.chosen() == NEW_YEAR;
	}

	/** Whether to show the name next to a cat or a pet. */
	static boolean shownName(boolean yours) {
		return NAMES.chosen() == 2 || yours && NAMES.chosen() == 1;
	}
}

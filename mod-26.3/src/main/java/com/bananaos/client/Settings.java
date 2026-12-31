package com.bananaos.client;

import java.util.List;

/** What can be set in the Settings tab. It is kept like the options of any other module, only that this one has no card. */
public final class Settings {
	public static final Module MODULE = new Module(Module.Tab.SETTINGS, "settings", "gear", "Settings", "Everything you can change");

	public static final int DARK = 0;
	public static final int WHITE = 1;
	public static final int NEW_YEAR = 2;
	public static final int SUNSET = 3;

	public static final Option THEME = Option.choice("theme", "Theme", DARK, "Dark", "White", "New Year", "Sunset");
	public static final Option ACCENT = Option.choice("accent", "Color", 0, "Banana", "Pink", "Blue", "Green", "Purple", "Red", "Mint", "Teal", "Sky", "Indigo", "Lavender", "Rose", "Coral", "Peach", "Lime", "Silver",
		"Tester", "Booster", "Staff", "Owner");
	public static final Option FONT = Option.choice("letters", "Smooth letters in all of Minecraft", 0, "Off", "On");
	public static final Option SCALE = Option.choice("scale", "Size of the menu and the HUD", 1, "Small", "Normal", "Big");
	public static final Option LIGHTS = Option.choice("lights_moving", "Moving lights behind the menu", 0, "Off", "On");
	public static final Option WELCOME = Option.choice("welcome", "Say hello when the menu opens", 2, "Off", "Only once", "Every start", "Always");
	public static final Option BLUR = Option.choice("blur", "Blur the game behind the menu", 1, "Off", "On");

	public static final Option CLICKS = Option.choice("clicks", "Soft click sounds", 2, "Off", "This menu", "Everywhere");
	public static final Option CLICK_SOUND = Option.choice("click_sound", "Which click", 0, "Soft", "Bubble", "Key");
	public static final Option CLICK_VOLUME = Option.number("click_volume", "How loud clicks are", 5, 100, 5, 60, "%");
	public static final Option MESSAGES = Option.choice("messages", "Small messages at the top right", 2, "Off", "Silent", "With sound");

	public static final Option CHAT_SHOW = Option.choice("chat_show", "New messages from Live Chat", 0, "Only in its tab", "Small messages", "In Minecraft's chat");
	public static final Option OTHER_CATS = Option.choice("other_cats", "Cats and ears of other players", 1, "Hide", "Show");
	public static final Option OTHER_PETS = Option.choice("other_pets", "Pets of other players", 1, "Hide", "Show");
	public static final Option OTHER_CAPES = Option.choice("other_capes", "Banana capes of other players", 1, "Hide", "Show");
	public static final Option NAMES = Option.choice("names", "Names next to cats and pets", 2, "Off", "Only mine", "Everyone");

	private static final int[][] ACCENTS = {{0xFFFFD23F, 0xFFFF9F1C}, {0xFFFF9AD0, 0xFFFF5FA8}, {0xFF6FD0FF, 0xFF3D9BFF}, {0xFF8BE978, 0xFF3FC46B}, {0xFFC7A4FF, 0xFF9A6BFF}, {0xFFFF9C8A, 0xFFFF5D55},
		{0xFF9BF5D2, 0xFF3FD6A2}, {0xFF6FE3DE, 0xFF1FA7B0}, {0xFFA8E2FF, 0xFF58B6F5}, {0xFF9DA8FF, 0xFF5A62F0}, {0xFFE2CCFF, 0xFFB58CF2}, {0xFFFFA9BE, 0xFFE8436E}, {0xFFFFA98F, 0xFFFF7350}, {0xFFFFD3AC, 0xFFFFA66B}, {0xFFDDF76B, 0xFF9AD12B}, {0xFFEDEFF4, 0xFFA9B0BE},
		{0xFF9CFF9A, 0xFF16C784}, {0xFFFF8AF0, 0xFF8E5BFF}, {0xFFA6F6FF, 0xFF2F8CFF}, {0xFFFFF0A0, 0xFFD99A00}};
	/** The colors from here on move, and are for the ranks in our Discord. */
	private static final int SPECIAL = 16;
	private static final float[] SCALES = {0.85F, 1F, 1.15F};

	static {
		MODULE.options.addAll(List.of(THEME, ACCENT, FONT, SCALE, WELCOME, LIGHTS, BLUR, CLICKS, CLICK_SOUND, CLICK_VOLUME, MESSAGES, CHAT_SHOW, OTHER_CATS, OTHER_PETS, OTHER_CAPES, NAMES));
		THEME.changed = () -> ClientSettings.light = THEME.chosen() == WHITE;
		ACCENT.colors = ACCENTS;
		ACCENT.needs = new Rank[ACCENTS.length];
		ACCENT.needs[SPECIAL] = Rank.TESTER;
		ACCENT.needs[SPECIAL + 1] = Rank.BOOSTER;
		ACCENT.needs[SPECIAL + 2] = Rank.STAFF;
		ACCENT.needs[SPECIAL + 3] = Rank.OWNER;
		ACCENT.changed = Settings::color;
	}

	private Settings() {
	}

	/** Sets the two colors everything of ours has. Called for every frame, as some of them move. */
	public static void color() {
		int chosen = ACCENT.chosen();
		int[] pair = ACCENTS[chosen];
		float t = chosen < SPECIAL ? 0F : 0.5F - 0.5F * (float) Math.cos(net.minecraft.util.Util.getMillis() % 3600 / 3600.0 * 2 * Math.PI);
		HudRenderer.YELLOW = t == 0F ? pair[0] : com.bananaos.Ui.mix(pair[0], pair[1], 0.75F * t);
		HudRenderer.ORANGE = t == 0F ? pair[1] : com.bananaos.Ui.mix(pair[1], pair[0], 0.75F * t);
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

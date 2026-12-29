package com.bananaos.client;

import com.bananaos.Ui;
import com.bananaos.screen.HudEditorScreen;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;

/**
 * Minecraft's own HUD, which can be moved and resized too. The game still draws all of it: a part that was changed is
 * drawn somewhere else, and one that wasn't is left alone completely.
 */
public enum VanillaHud {
	CHAT("mc_chat", "Chat"),
	TITLE("mc_title", "Titles"),
	TAB_LIST("mc_tab_list", "Player list"),
	BOSS("mc_boss", "Boss bars"),
	EFFECTS("mc_effects", "Effects"),
	SIDEBAR("mc_sidebar", "Scoreboard"),
	MESSAGE("mc_message", "Messages"),
	ITEM_NAME("mc_item_name", "Item name"),
	AIR("mc_air", "Air"),
	ARMOR("mc_armor", "Armor"),
	FOOD("mc_food", "Food"),
	HEARTS("mc_hearts", "Hearts"),
	EXPERIENCE("mc_experience", "XP bar"),
	HOTBAR("mc_hotbar", "Hotbar");

	/** In the pixels of Minecraft's own interface. */
	private record Box(float x, float y, float w, float h, boolean empty) {
	}

	private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value).reversed().thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

	@Nullable
	private static Objective objective;
	private static long sidebarSeen;
	private static long sidebarMeasured;
	private static int sidebarWidth;
	private static int sidebarLines;

	public final String id;
	public final Component title;
	private final Anim x = new Anim();
	private final Anim y = new Anim();
	private final Anim size = new Anim();

	VanillaHud(String id, String title) {
		this.id = id;
		this.title = Component.literal(title);
	}

	/** Draws a part the way the game does, where the player wants it. */
	public void draw(Matrix3x2fStack pose, Runnable game) {
		float slide = this == CHAT ? ChatTweaks.slide() : 0F;
		if (slide > 0.01F) {
			pose.pushMatrix();
			pose.translate(0F, slide);
			try {
				this.place(pose, game);
			} finally {
				pose.popMatrix();
			}
		} else {
			this.place(pose, game);
		}
	}

	private void place(Matrix3x2fStack pose, Runnable game) {
		if (!ClientSettings.PLACES.containsKey(this.id) && !ClientSettings.SIZES.containsKey(this.id) && !editing()) {
			game.run();
			return;
		}
		Box box = this.arrange(70F);
		float size = this.size.get();
		pose.pushMatrix();
		try {
			pose.translate(this.x.get() - box.x * size, this.y.get() - box.y * size);
			pose.scale(size, size);
			game.run();
		} finally {
			pose.popMatrix();
		}
	}

	private static boolean editing() {
		return Compat.screen() instanceof HudEditorScreen;
	}

	/** Works out where it belongs. It only glides there while editing. */
	private Box arrange(float glide) {
		Box box = this.box();
		float width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		float height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		float size = ClientSettings.size(this.id);
		float[] place = ClientSettings.PLACES.get(this.id);
		// Bigger or smaller, but still at the same edge of the screen.
		float shareX = place != null ? place[0] : share(box.x, width - box.w);
		float shareY = place != null ? place[1] : share(box.y, height - box.h);
		float wantedX = shareX * (width - box.w * size);
		float wantedY = shareY * (height - box.h * size);
		if (this == HOTBAR) {
			wantedX = roomForOffhand(wantedX, size, width);
		}
		if (editing()) {
			this.x.to(wantedX, glide);
			this.y.to(wantedY, glide);
			this.size.to(size, glide);
		} else {
			this.x.jump(wantedX);
			this.y.jump(wantedY);
			this.size.jump(size);
		}
		return box;
	}

	/**
	 * The offhand slot sticks out at the side of a hotbar, so at the edge of the screen the hotbar leaves room for it.
	 *
	 * @param pixel how big one pixel of the hotbar is
	 */
	static float roomForOffhand(float x, float pixel, float space) {
		var player = Minecraft.getInstance().player;
		if (player == null || player.getOffhandItem().isEmpty()) {
			return x;
		}
		return player.getMainArm() == HumanoidArm.RIGHT ? Math.max(x, 29 * pixel) : Math.min(x, space - (182 + 29) * pixel);
	}

	static float share(float position, float space) {
		return space <= 0 ? 0 : Math.max(0, Math.min(1, position / space));
	}

	/** Where it is while editing, in the units of {@link Ui}. */
	HudRenderer.Placed placed(float glide) {
		Box box = this.arrange(glide);
		float unit = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()) / Ui.scale();
		float size = this.size.get();
		return new HudRenderer.Placed(this.id, this.title, true, box.empty, this.x.get() * unit, this.y.get() * unit, box.w * size * unit, box.h * size * unit, box.w * unit, box.h * unit);
	}

	/** Whether the game shows it at all right now. */
	boolean used() {
		return this != HOTBAR || !Modules.BANANA_HOTBAR.replaces();
	}

	/** Called when the game draws the scoreboard at the side. */
	public static void sidebar(Objective shown) {
		objective = shown;
		sidebarSeen = Util.getMillis();
	}

	/** The room it takes up when it isn't moved. */
	private Box box() {
		Minecraft minecraft = Minecraft.getInstance();
		int w = minecraft.getWindow().getGuiScaledWidth();
		int h = minecraft.getWindow().getGuiScaledHeight();
		int middle = w / 2;
		var player = minecraft.player;
		boolean survival = player != null && minecraft.gameMode != null && minecraft.gameMode.canHurtPlayer();
		return switch (this) {
			case HOTBAR -> new Box(middle - 91, h - 22, 182, 22, false);
			case EXPERIENCE -> new Box(middle - 91, h - 29, 182, 5, !survival);
			case HEARTS -> new Box(middle - 91, h - 39, 81, 9, !survival);
			case FOOD -> new Box(middle + 10, h - 39, 81, 9, !survival);
			case ARMOR -> new Box(middle - 91, h - 49, 81, 9, !survival || player.getArmorValue() <= 0);
			case AIR -> new Box(middle + 10, h - 49, 81, 9, !survival || player.getAirSupply() >= player.getMaxAirSupply());
			case ITEM_NAME -> new Box(middle - 50, h - 60, 100, 10, true);
			case MESSAGE -> new Box(middle - 60, h - 73, 120, 10, true);
			case BOSS -> new Box(middle - 91, 2, 182, 15, Compat.bossBars() == 0);
			case TAB_LIST -> new Box(middle - 60, 10, 120, 10, true);
			case TITLE -> new Box(middle - 60, h / 2 - 40, 120, 36, true);
			case CHAT -> {
				// The same sums the game does with these options.
				float wide = Mth.floor(minecraft.options.chatWidth().get() * 280 + 40) + 8;
				float high = Mth.floor(minecraft.options.chatHeightUnfocused().get() * 160 + 20);
				yield new Box(0, h - 40 - high, wide, high, true);
			}
			case EFFECTS -> effects(w, player == null ? List.of() : List.copyOf(player.getActiveEffects()));
			case SIDEBAR -> sidebarBox(w, h);
		};
	}

	private static Box effects(int w, List<MobEffectInstance> effects) {
		int good = 0;
		int bad = 0;
		for (MobEffectInstance effect : effects) {
			if (effect.showIcon()) {
				if (effect.getEffect().value().isBeneficial()) {
					good++;
				} else {
					bad++;
				}
			}
		}
		int most = Math.max(good, bad);
		return most == 0 ? new Box(w - 50, 1, 49, 24, true) : new Box(w - 25 * most, 1, 25 * most - 1, bad > 0 ? 50 : 24, false);
	}

	private static Box sidebarBox(int w, int h) {
		long now = Util.getMillis();
		if (objective == null || now - sidebarSeen > 1000) {
			// Don't hold on to a world that was left.
			objective = null;
			return new Box(w - 91, h / 2 - 40, 90, 60, true);
		}
		if (now - sidebarMeasured >= 50) {
			sidebarMeasured = now;
			measureSidebar(objective);
		}
		int lines = sidebarLines * 9;
		int bottom = h / 2 + lines / 3;
		return new Box(w - sidebarWidth - 5, bottom - lines - 10, sidebarWidth + 4, lines + 10, false);
	}

	/** The game measures it the same way before it draws it. */
	private static void measureSidebar(Objective shown) {
		Font font = Minecraft.getInstance().font;
		var scoreboard = shown.getScoreboard();
		NumberFormat format = shown.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
		int widest = font.width(shown.getDisplayName());
		int between = font.width(": ");
		List<PlayerScoreEntry> entries = scoreboard.listPlayerScores(shown).stream().filter(entry -> !entry.isHidden()).sorted(ORDER).limit(15).toList();
		for (PlayerScoreEntry entry : entries) {
			int score = font.width(entry.formatValue(format));
			int name = font.width(PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName()));
			widest = Math.max(widest, name + (score > 0 ? between + score : 0));
		}
		sidebarWidth = widest;
		sidebarLines = entries.size();
	}
}

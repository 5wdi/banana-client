package com.bananaos.client;

import com.bananaos.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** What lies over the whole screen, below the modules of the UI tab: colors, soft edges, bars and your own crosshair. */
public final class Overlay {
	private static final int[] FILTERS = {0xFFFF9A3C, 0xFF3C8CFF, 0xFFFF5CA8, 0xFF9C5CFF, 0xFF7A5A30, 0xFF35D07F};
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

	private static final Anim BARS = new Anim(0);
	private static final Anim DANGER = new Anim(0);
	private static final Anim SPREAD = new Anim(0);
	private static final Anim HIT = new Anim(0);

	private static Component biome = Component.empty();
	private static String biomeId = "";
	private static long biomeSince;
	private static final boolean[] WARNED = new boolean[4];
	private static int beat;

	private Overlay() {
	}

	static void left() {
		biomeId = "";
		biomeSince = 0;
		java.util.Arrays.fill(WARNED, false);
	}

	/** A hit, for the crosshair. */
	static void hit() {
		HIT.jump(1F);
	}

	private static boolean inDanger(LocalPlayer player) {
		return Modules.LOW_HEALTH.isOn() && player.isAlive() && !player.isCreative() && !player.isSpectator() && player.getHealth() <= Modules.LOW_HEALTH_AT.get() * 2;
	}

	static void tick(LocalPlayer player) {
		if (Modules.BIOME_TITLES.isOn()) {
			Compat.Biome now = Compat.biome(player.level(), player.blockPosition());
			if (!now.id().equals(biomeId)) {
				// Not for the one you start in.
				biomeSince = biomeId.isEmpty() ? 0 : Util.getMillis();
				biomeId = now.id();
				biome = now.name();
			}
		} else {
			biomeId = "";
		}
		if (inDanger(player) && Modules.LOW_HEALTH_SOUND.chosen() == 1 && ++beat % 22 == 0) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT, 1F, 0.8F));
		}
		for (int i = 0; i < 4 && Modules.ARMOR_WARNING.isOn(); i++) {
			ItemStack piece = player.getItemBySlot(ARMOR[i]);
			boolean low = piece.isDamageableItem() && (piece.getMaxDamage() - piece.getDamageValue()) * 100F < piece.getMaxDamage() * Modules.ARMOR_WARNING_AT.get();
			if (low && !WARNED[i]) {
				Toasts.show("shield", "Your " + PIECES[i] + (i > 1 ? " are" : " is") + " almost broken", piece.getMaxDamage() - piece.getDamageValue() + " more hits", Toasts.Sound.SOFT);
			}
			WARNED[i] = low;
		}
	}

	/** Call between {@link Ui#begin} and {@link Ui#end}. */
	static void draw(LocalPlayer player) {
		float w = Ui.width();
		float h = Ui.height();
		if (Modules.COLOR_FILTER.isOn()) {
			int kind = Modules.FILTER_COLOR.chosen();
			Ui.rect(0, 0, w, h, Ui.alpha(kind < FILTERS.length ? FILTERS[kind] : HudRenderer.YELLOW, Modules.FILTER_STRENGTH.get() / 100F * 0.4F));
		}
		if (Modules.SOFT_EDGES.isOn()) {
			edges(w, h, Modules.EDGES_COLOR.chosen() == 0 ? 0x000000 : HudRenderer.ORANGE, Modules.EDGES_STRENGTH.get() / 100F * 0.75F, 0.34F);
		}
		float danger = DANGER.to(inDanger(player) ? 1F : 0F, 160F);
		if (danger > 0.02F) {
			edges(w, h, 0xE01020, danger * (0.42F + 0.22F * Mth.sin(Util.getMillis() % 100000 / 180F)), 0.3F);
		}
		float bars = BARS.to(Modules.MOVIE_BARS.isOn() ? 1F : 0F, 190F) * Modules.BARS_SIZE.get() / 100F * h;
		if (bars > 0.5F) {
			Ui.rect(0, 0, w, bars, 0xFF000000);
			Ui.rect(0, h - bars, w, bars, 0xFF000000);
		}
		if (Modules.BIOME_TITLES.isOn() && biomeSince > 0) {
			title(w, h, Util.getMillis() - biomeSince);
		}
		if (crosshair()) {
			cross(player, w / 2, h / 2);
		}
	}

	/** Darker or colored towards the edges of the screen, in many thin steps so none can be seen. */
	private static void edges(float w, float h, int color, float strength, float deep) {
		int steps = 26;
		float x = w * deep / 2 / steps;
		float y = h * deep / steps;
		for (int i = 0; i < steps; i++) {
			float part = 1F - (i + 0.5F) / steps;
			int seen = Ui.alpha(color, strength * part * part);
			Ui.rect(0, i * y, w, y, seen);
			Ui.rect(0, h - (i + 1) * y, w, y, seen);
			Ui.rect(i * x, 0, x, h, seen);
			Ui.rect(w - (i + 1) * x, 0, x, h, seen);
		}
	}

	private static void title(float w, float h, long time) {
		if (time > 3600) {
			return;
		}
		float in = Cosmetics.ease(time, 0F, 550F);
		float seen = in * (1F - Cosmetics.ease(time, 2700F, 3500F));
		if (seen < 0.02F) {
			return;
		}
		float y = h * 0.2F - 10 * (1F - in);
		float half = (Ui.textWidth(Ui.Type.TITLE, biome) / 2 + 26) * in;
		Ui.centered(Ui.Type.TITLE, biome, w / 2 + 1.5F, y + 1.5F, Ui.alpha(0x000000, 0.45F * seen));
		Ui.centered(Ui.Type.TITLE, biome, w / 2, y, Ui.alpha(0xFFFFFF, seen));
		Ui.gradient(w / 2 - half, y + 22, half, 2, 1, Ui.alpha(HudRenderer.YELLOW, 0F), Ui.alpha(HudRenderer.YELLOW, seen));
		Ui.gradient(w / 2, y + 22, half, 2, 1, Ui.alpha(HudRenderer.ORANGE, seen), Ui.alpha(HudRenderer.ORANGE, 0F));
	}

	/** Whether yours takes the place of the game's own. */
	public static boolean crosshair() {
		Minecraft minecraft = Minecraft.getInstance();
		return Modules.CROSSHAIR.isOn() && minecraft.options.getCameraType().isFirstPerson() && minecraft.player != null && !minecraft.player.isSpectator();
	}

	private static int crossColor() {
		return switch (Modules.CROSS_COLOR.chosen()) {
			case 1 -> HudRenderer.YELLOW;
			case 2 -> 0xFF4DFF7C;
			case 3 -> 0xFFFF4D4D;
			case 4 -> 0xFF4DE8FF;
			case 5 -> 0xFFFF6BD6;
			default -> Ui.WHITE;
		};
	}

	private static void piece(float x, float y, float w, float h, int color, boolean border) {
		if (border) {
			Ui.rect(x - 1, y - 1, w + 2, h + 2, 0xB0000000);
		}
		Ui.rect(x, y, w, h, color);
	}

	private static void cross(LocalPlayer player, float x, float y) {
		float size = Modules.CROSS_SIZE.get();
		float thick = Modules.CROSS_THICK.get();
		float moves = Modules.CROSS_MOVES.chosen() == 1 ? (float) Math.min(1, Live.speed / 7) + (player.onGround() ? 0F : 0.6F) : 0F;
		float gap = Modules.CROSS_GAP.get() + 5F * SPREAD.to(moves, 70F);
		float hit = Modules.CROSS_HIT.chosen() == 1 ? HIT.to(0F, 130F) : 0F;
		int color = Ui.mix(crossColor(), 0xFFFF3B3B, hit);
		boolean border = Modules.CROSS_BORDER.chosen() == 1;
		int kind = Modules.CROSS_KIND.chosen();
		if (kind == 0 || kind == 1) {
			piece(x - gap - size, y - thick / 2, size, thick, color, border);
			piece(x + gap, y - thick / 2, size, thick, color, border);
			piece(x - thick / 2, y + gap, thick, size, color, border);
			if (kind == 0) {
				piece(x - thick / 2, y - gap - size, thick, size, color, border);
			}
		} else if (kind == 3) {
			float wide = (size + gap) * 2;
			if (border) {
				Ui.stroke(x - wide / 2 - 1, y - wide / 2 - 1, wide + 2, wide + 2, wide / 2 + 1, 0xB0000000);
			}
			for (float i = 0; i < thick; i++) {
				Ui.stroke(x - wide / 2 + i, y - wide / 2 + i, wide - i * 2, wide - i * 2, wide / 2 - i, color);
			}
		} else if (kind == 4) {
			Ui.logo(x - size - 4, y - size - 4, size * 2 + 8, 1F);
		}
		if (kind == 2 || Modules.CROSS_DOT.chosen() == 1 && kind != 4) {
			float dot = kind == 2 ? thick + 2 : thick;
			if (border) {
				Ui.round(x - dot / 2 - 1, y - dot / 2 - 1, dot + 2, dot + 2, dot / 2 + 1, 0xB0000000);
			}
			Ui.round(x - dot / 2, y - dot / 2, dot, dot, dot / 2, color);
		}
		// The game's own shows this too.
		float ready = player.getAttackStrengthScale(0F);
		if (ready < 1F) {
			float below = y + size + gap + 9;
			Ui.round(x - 14, below, 28, 3, 1.5F, 0x80000000);
			Ui.round(x - 14, below, Math.max(3, 28 * ready), 3, 1.5F, color);
		}
	}
}

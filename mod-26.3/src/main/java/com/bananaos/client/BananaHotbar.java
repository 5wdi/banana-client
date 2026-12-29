package com.bananaos.client;

import com.bananaos.Ui;
import java.util.Arrays;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** Takes the place of the game's hotbar. The marker glides, and items slide over when they change places. */
public final class BananaHotbar extends Module.Hud {
	private static final int SLOTS = 9;
	private static final int OFFHAND = 9;
	private static final int[][] COLORS = {{0xFFFFD23F, 0xFFFF9F1C}, {0xFF7FE3FF, 0xFF3D8BFF}, {0xFFFF8FB3, 0xFFFF4D6D}, {0xFFB6F36B, 0xFF35C46A}, {0xFFCFA0FF, 0xFF7B5CFF}};
	private static final Component[] NUMBERS = new Component[SLOTS];

	static {
		for (int i = 0; i < SLOTS; i++) {
			NUMBERS[i] = Component.literal("" + (i + 1));
		}
	}

	private final Option color = Option.choice("color", "Color", 0, "Banana", "Ice", "Cherry", "Lime", "Grape", "Rainbow");
	private final Option movement = Option.choice("movement", "Movement", 0, "Bouncy", "Smooth", "Instant");
	private final Option numbers = Option.choice("numbers", "Slot numbers", 0, "Off", "On");
	private final Option back = Option.number("back", "Background", 0, 100, 5, 70, "%");

	private final Anim marker = new Anim();
	private final Anim[] chosen = new Anim[SLOTS];
	/** How far an item still is from its slot, counted in slots. */
	private final Anim[] away = new Anim[SLOTS + 1];
	private final Anim[] pop = new Anim[SLOTS + 1];
	private final ItemStack[] before = new ItemStack[SLOTS + 1];
	private final Anim offhand = new Anim(0);
	private boolean known;

	BananaHotbar() {
		super("banana_hotbar", "layout", "Banana Hotbar", "A smooth hotbar with your colors");
		for (int i = 0; i <= SLOTS; i++) {
			this.away[i] = new Anim(0);
			this.pop[i] = new Anim(1);
			if (i < SLOTS) {
				this.chosen[i] = new Anim(0);
			}
		}
		Arrays.fill(this.before, ItemStack.EMPTY);
		this.options.add(this.color);
		this.options.add(this.movement);
		this.options.add(this.numbers);
		this.options.add(this.back);
	}

	/** Whether the game's own hotbar has to go. The F3 screen hides this one, so there it comes back. */
	public boolean replaces() {
		return this.isOn() && this.works() && !Minecraft.getInstance().getDebugOverlay().showDebugScreen();
	}

	private static ItemStack stack(LocalPlayer player, int slot) {
		return slot == OFFHAND ? player.getOffhandItem() : player.getInventory().getItem(slot);
	}

	private static boolean offhandLeft(LocalPlayer player) {
		return player.getMainArm() == HumanoidArm.RIGHT;
	}

	/** Where a slot is, counted in slots from the first one. */
	private static float position(LocalPlayer player, int slot) {
		return slot == OFFHAND ? offhandLeft(player) ? -1.4F : 9.4F : slot;
	}

	@Override
	protected void update() {
		LocalPlayer player = Minecraft.getInstance().player;
		ItemStack[] old = this.before.clone();
		boolean[] changed = new boolean[SLOTS + 1];
		for (int i = 0; i <= SLOTS; i++) {
			changed[i] = !ItemStack.isSameItem(old[i], stack(player, i));
		}
		boolean[] taken = new boolean[SLOTS + 1];
		for (int i = 0; i <= SLOTS; i++) {
			ItemStack now = stack(player, i);
			if (this.known && !now.isEmpty()) {
				if (changed[i]) {
					int from = cameFrom(now, old, changed, taken);
					if (from >= 0) {
						taken[from] = true;
						this.away[i].jump(position(player, from) - position(player, i));
					} else {
						this.pop[i].jump(0.4F);
					}
				} else if (now.getCount() > old[i].getCount()) {
					this.pop[i].jump(1.25F);
				}
			}
			if (now.getItem() != old[i].getItem() || now.getCount() != old[i].getCount()) {
				// A copy, as the game changes the one in the slot.
				this.before[i] = now.copy();
			}
		}
		this.known = true;
	}

	/** The slot that had this item a moment ago and has lost it since, or -1. */
	private static int cameFrom(ItemStack now, ItemStack[] old, boolean[] changed, boolean[] taken) {
		for (int i = 0; i <= SLOTS; i++) {
			if (changed[i] && !taken[i] && ItemStack.isSameItem(old[i], now)) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean hasContent() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && !player.isSpectator();
	}

	/** Exactly as big as the game's hotbar, so the hearts and the XP bar still fit around it. */
	private static float unit() {
		return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()) / Ui.scale();
	}

	@Override
	public float width() {
		return 182 * unit();
	}

	@Override
	public float height() {
		return 22 * unit();
	}

	@Override
	protected float[] home() {
		return new float[] {0.5F, 1F};
	}

	private float move(Anim anim, float target) {
		return switch (this.movement.chosen()) {
			case 0 -> anim.spring(target);
			case 1 -> anim.to(target, 55F);
			default -> {
				anim.jump(target);
				yield target;
			}
		};
	}

	private int color(int end, long now) {
		if (this.color.chosen() < COLORS.length) {
			return COLORS[this.color.chosen()][end];
		}
		return 0xFF000000 | Mth.hsvToRgb((now % 6000 / 6000F + end * 0.14F) % 1F, 0.62F, 1F);
	}

	@Override
	protected void draw(float w) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return;
		}
		float unit = unit();
		long now = Util.getMillis();
		int left = this.color(0, now);
		int right = this.color(1, now);
		float dark = this.back.get() / 100F;
		float high = 22 * unit;
		float round = 6 * unit;

		if (dark > 0F) {
			Ui.glow(0, 2, w, high, round, 9, Ui.alpha(0, 0.4F * dark));
		}
		Ui.card(0, 0, w, high, round, Ui.alpha(0x111114, dark), Ui.fade(left, 0.35F));

		float extra = this.offhand.to(player.getOffhandItem().isEmpty() ? 0F : 1F, 70F);
		float offhandX = (1 + position(player, OFFHAND) * 20) * unit;
		if (extra > 0.02F) {
			float size = 22 * unit;
			Ui.pushScale(offhandX + 10 * unit, high / 2, 0.7F + 0.3F * extra);
			Ui.card(offhandX - unit, 0, size, high, round, Ui.alpha(0x111114, dark * extra), Ui.fade(left, 0.35F * extra));
			Ui.pop();
		}

		float at = this.move(this.marker, player.getInventory().getSelectedSlot());
		float markerX = (1 + Math.max(-0.15F, Math.min(SLOTS - 0.85F, at)) * 20) * unit;
		Ui.glow(markerX, unit, 20 * unit, 20 * unit, 5 * unit, 6 * unit, Ui.fade(left, 0.4F));
		Ui.gradient(markerX, unit, 20 * unit, 20 * unit, 5 * unit, left, right);
		Ui.round(markerX + 1.5F * unit, 2.5F * unit, 17 * unit, 17 * unit, 3.8F * unit, 0xB0141418);

		boolean showNumbers = this.numbers.chosen() == 1;
		for (int i = 0; i <= SLOTS; i++) {
			// The one in your hand comes up a little.
			float lifted = i == OFFHAND ? 0F : this.move(this.chosen[i], player.getInventory().getSelectedSlot() == i ? 1F : 0F);
			float away = this.move(this.away[i], 0F);
			float pop = this.move(this.pop[i], 1F);
			ItemStack stack = stack(player, i);
			float x = (1 + (position(player, i) + away) * 20) * unit;
			if (!stack.isEmpty()) {
				Ui.pushScale(x + 10 * unit, high / 2, Math.max(0.05F, pop) * (1F + 0.1F * lifted));
				Ui.slotItem(player, stack, x + 2 * unit, 3 * unit - 0.6F * unit * lifted, 16 * unit, i + 1);
				Ui.pop();
			}
			if (showNumbers && i < SLOTS) {
				Ui.text(Ui.Type.CAPTION, NUMBERS[i], (1 + i * 20) * unit + 5, 10, Ui.over(0xFFB9B9BF, Ui.fade(left, Math.max(0F, Math.min(1F, lifted)))));
			}
		}

		if (Minecraft.getInstance().options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
			float ready = player.getAttackStrengthScale(0F);
			if (ready < 1F) {
				Ui.gradient(markerX + 3 * unit, high - 2.6F * unit, 14 * unit * ready, 1.4F * unit, 0.7F * unit, Ui.WHITE, left);
			}
		}
	}
}

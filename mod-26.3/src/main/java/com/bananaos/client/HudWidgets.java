package com.bananaos.client;

import com.bananaos.Ui;
import com.bananaos.client.Module.Hud;
import com.bananaos.client.Module.Label;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Everything in the UI tab. */
final class HudWidgets {
	private static final int DARK = 0xFF2B2410;
	private static final int GREEN = 0xFF5FD87A;
	private static final int RED = 0xFFFF6B5E;
	private static final int SOFT = 0xFFB9B9BF;
	private static final int TRACK = 0x33FFFFFF;

	private HudWidgets() {
	}

	private static LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	static void chip(float x, float y, float w, float h) {
		Ui.glow(x, y + 2, w, h, 9, 9, 0x48000000);
		Ui.card(x, y, w, h, 9, 0xB4111114, 0x24FFFFFF);
	}

	static void bar(float x, float y, float w, float amount, int from, int to) {
		Ui.round(x, y, w, 4, 2, TRACK);
		float filled = w * Math.max(0, Math.min(1, amount));
		if (filled >= 4) {
			Ui.gradient(x, y, filled, 4, 2, from, to);
		}
	}

	/** "1:02:03", or "2:03" below an hour. */
	static String duration(long seconds) {
		return seconds >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}

	/** Angle between -180 and 180. */
	static float wrap(float degrees) {
		float turned = (degrees % 360 + 360) % 360;
		return turned >= 180 ? turned - 360 : turned;
	}

	/** A symbol and a value. */
	abstract static class Line extends Hud {
		protected final Label value = new Label("-");

		Line(String id, String symbol, String name, String description) {
			super(id, symbol, name, description);
		}

		Line(Tab tab, String id, String symbol, String name, String description) {
			super(tab, id, symbol, name, description);
		}

		/** Space for something extra at the end. */
		protected float extra() {
			return 0;
		}

		@Override
		public float width() {
			return 42 + this.value.width(Ui.Type.STRONG) + this.extra();
		}

		@Override
		public float height() {
			return 30;
		}

		@Override
		protected void draw(float w) {
			chip(0, 0, w, 30);
			Ui.symbol(this.symbol, 9, 7, 16, HudRenderer.YELLOW);
			Ui.text(Ui.Type.STRONG, this.value.get(), 32, 15, Ui.WHITE);
		}
	}

	static final class Keystrokes extends Hud {
		private final Anim[] pressed = new Anim[7];
		private final Label[] names = new Label[4];
		private final Label left = new Label("0 CPS");
		private final Label right = new Label("0 CPS");

		Keystrokes() {
			super("keystrokes", "keyboard", "Keystrokes", "Your keys light up");
			for (int i = 0; i < this.pressed.length; i++) {
				this.pressed[i] = new Anim(0);
			}
			for (int i = 0; i < this.names.length; i++) {
				this.names[i] = new Label("WASD".substring(i, i + 1));
			}
		}

		@Override
		protected void update() {
			Options options = Minecraft.getInstance().options;
			KeyMapping[] keys = {options.keyUp, options.keyLeft, options.keyDown, options.keyRight};
			for (int i = 0; i < keys.length; i++) {
				// Shows the key it's really set to when that is a single letter.
				String set = keys[i].getTranslatedKeyMessage().getString();
				this.names[i].set(set.length() == 1 ? set.toUpperCase(Locale.ROOT) : "WASD".substring(i, i + 1));
			}
			this.left.set(Live.clicksPerSecond(true) + " CPS");
			this.right.set(Live.clicksPerSecond(false) + " CPS");
		}

		@Override
		public float width() {
			return 110;
		}

		@Override
		public float height() {
			return 136;
		}

		@Override
		protected void draw(float w) {
			Options options = Minecraft.getInstance().options;
			this.key(0, options.keyUp, this.names[0].get(), null, 38, 0, 34, 34);
			this.key(1, options.keyLeft, this.names[1].get(), null, 0, 38, 34, 34);
			this.key(2, options.keyDown, this.names[2].get(), null, 38, 38, 34, 34);
			this.key(3, options.keyRight, this.names[3].get(), null, 76, 38, 34, 34);
			this.key(4, options.keyAttack, LMB, this.left.get(), 0, 76, 53, 36);
			this.key(5, options.keyUse, RMB, this.right.get(), 57, 76, 53, 36);
			this.key(6, options.keyJump, null, null, 0, 116, 110, 20);
		}

		private static final Component LMB = Component.literal("LMB");
		private static final Component RMB = Component.literal("RMB");

		private void key(int index, KeyMapping key, Component name, Component below, float x, float y, float w, float h) {
			boolean down = key.isDown();
			// Lights up quickly and fades out slowly.
			float p = this.pressed[index].to(down ? 1F : 0F, down ? 22F : 95F);
			Ui.pushScale(x + w / 2, y + h / 2, 1F - 0.07F * p);
			Ui.glow(x, y + 1, w, h, 8, 8 + 5 * p, Ui.over(0, Ui.alpha(HudRenderer.YELLOW, p)) & 0xFFFFFF | (int) (0x40 + 0x40 * p) << 24);
			Ui.card(x, y, w, h, 8, 0xB4111114, 0x24FFFFFF);
			if (p > 0.01F) {
				Ui.gradient(x, y, w, h, 8, Ui.alpha(HudRenderer.YELLOW, p), Ui.alpha(HudRenderer.ORANGE, p));
			}
			int color = Ui.over(Ui.WHITE, Ui.alpha(DARK, p));
			if (name == null) {
				Ui.round(x + w / 2 - 18, y + h / 2 - 1.5F, 36, 3, 1.5F, color);
			} else if (below == null) {
				Ui.centered(Ui.Type.STRONG, name, x + w / 2, y + h / 2, color);
			} else {
				Ui.centered(Ui.Type.STRONG, name, x + w / 2, y + 13, color);
				Ui.centered(Ui.Type.CAPTION, below, x + w / 2, y + 27, Ui.fade(color, 0.75F));
			}
			Ui.pop();
		}
	}

	static final class Fps extends Hud {
		private final float[] history = new float[30];
		private final Label value = new Label("0");
		private static final Component UNIT = Component.literal("FPS");
		private int ticks;

		Fps() {
			super("fps", "gauge", "FPS", "Frames per second with a live graph");
		}

		@Override
		protected void update() {
			int fps = Minecraft.getInstance().getFps();
			this.value.set("" + fps);
			if (++this.ticks % 5 == 0) {
				System.arraycopy(this.history, 1, this.history, 0, this.history.length - 1);
				this.history[this.history.length - 1] = fps;
			}
		}

		@Override
		public float width() {
			return 112;
		}

		@Override
		public float height() {
			return 46;
		}

		@Override
		protected void draw(float w) {
			chip(0, 0, w, 46);
			Ui.graph(8, 22, w - 16, 18, this.history, HudRenderer.YELLOW);
			Ui.text(Ui.Type.STRONG, this.value.get(), 10, 13, Ui.WHITE);
			Ui.text(Ui.Type.CAPTION, UNIT, 14 + this.value.width(Ui.Type.STRONG), 13.5F, HudRenderer.YELLOW);
		}
	}

	static final class Ping extends Line {
		private int bars = 4;

		Ping() {
			super("ping", "wifi", "Ping", "How fast the server answers");
		}

		@Override
		protected void update() {
			var connection = Minecraft.getInstance().getConnection();
			PlayerInfo info = connection == null ? null : connection.getPlayerInfo(player().getUUID());
			int ping = info == null ? 0 : info.getLatency();
			this.value.set(info == null ? "-" : ping + " ms");
			this.bars = ping < 60 ? 4 : ping < 120 ? 3 : ping < 220 ? 2 : 1;
		}

		@Override
		protected float extra() {
			return 24;
		}

		@Override
		protected void draw(float w) {
			super.draw(w);
			int color = this.bars > 2 ? GREEN : this.bars == 2 ? HudRenderer.YELLOW : RED;
			for (int i = 0; i < 4; i++) {
				float h = 4 + i * 3;
				Ui.round(w - 27 + i * 5, 21 - h, 3, h, 1, i < this.bars ? color : TRACK);
			}
		}
	}

	static final class Clicks extends Line {
		private int last;
		private final Anim pop = new Anim(0);

		Clicks() {
			super("cps", "mouse", "CPS", "Clicks per second, left and right");
		}

		@Override
		protected void update() {
			int left = Live.clicksPerSecond(true);
			int right = Live.clicksPerSecond(false);
			if (left + right > this.last) {
				this.pop.jump(1F);
			}
			this.last = left + right;
			this.value.set(left + " | " + right);
		}

		@Override
		protected void draw(float w) {
			float p = this.pop.to(0F, 110F);
			if (p > 0.02F) {
				Ui.glow(0, 0, w, 30, 9, 12, Ui.alpha(HudRenderer.YELLOW, 0.4F * p));
			}
			super.draw(w);
		}
	}

	static final class Coordinates extends Hud {
		private static final Component[] AXES = {Component.literal("X"), Component.literal("Y"), Component.literal("Z")};
		private static final int[] COLORS = {0xFFFF7D6E, 0xFF7BE08F, 0xFF6FB7FF};
		private final Label[] values = {new Label("0"), new Label("0"), new Label("0")};

		Coordinates() {
			super("coordinates", "pin", "Coordinates", "Where you are");
		}

		@Override
		protected void update() {
			BlockPos pos = player().blockPosition();
			this.values[0].set("" + pos.getX());
			this.values[1].set("" + pos.getY());
			this.values[2].set("" + pos.getZ());
		}

		@Override
		public float width() {
			float widest = 0;
			for (Label value : this.values) {
				widest = Math.max(widest, value.width(Ui.Type.STRONG));
			}
			return Math.max(74, widest + 42);
		}

		@Override
		public float height() {
			return 66;
		}

		@Override
		protected void draw(float w) {
			chip(0, 0, w, 66);
			for (int i = 0; i < 3; i++) {
				float center = 14 + i * 19;
				Ui.round(9, center - 6, 3, 12, 1.5F, COLORS[i]);
				Ui.text(Ui.Type.CAPTION, AXES[i], 18, center, COLORS[i]);
				Ui.right(Ui.Type.STRONG, this.values[i].get(), w - 11, center, Ui.WHITE);
			}
		}
	}

	static final class Compass extends Hud {
		/** Minecraft counts from south, clockwise. */
		private static final Component[] NAMES = {Component.literal("S"), Component.literal("SW"), Component.literal("W"), Component.literal("NW"),
			Component.literal("N"), Component.literal("NE"), Component.literal("E"), Component.literal("SE")};
		private static final float SEEN = 75;

		Compass() {
			super("compass", "compass", "Compass", "A strip that turns with you");
		}

		@Override
		protected void update() {
		}

		@Override
		public float width() {
			return 216;
		}

		@Override
		public float height() {
			return 36;
		}

		@Override
		protected void draw(float w) {
			chip(0, 0, w, 36);
			LocalPlayer player = player();
			float heading = player == null ? 180 : player.getYRot();
			for (int i = 0; i < 24; i++) {
				float away = wrap(i * 15 - heading);
				float edge = Math.abs(away) / SEEN;
				if (edge >= 1) {
					continue;
				}
				float x = w / 2 + away / SEEN * (w / 2 - 6);
				float alpha = 1F - edge * edge;
				if (i % 3 == 0) {
					boolean main = i % 6 == 0;
					Ui.centered(main ? Ui.Type.STRONG : Ui.Type.CAPTION, NAMES[i / 3], x, 14, Ui.fade(i == 12 ? HudRenderer.YELLOW : main ? Ui.WHITE : SOFT, alpha));
				} else {
					Ui.round(x - 0.75F, 9, 1.5F, 9, 0, Ui.fade(0x80FFFFFF, alpha));
				}
			}
			Ui.gradient(w / 2 - 9, 28, 18, 3, 1.5F, HudRenderer.YELLOW, HudRenderer.ORANGE);
		}
	}

	static final class Clock extends Line {
		private static final DateTimeFormatter TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT);

		Clock() {
			super("clock", "clock", "Clock", "Your real time");
		}

		@Override
		protected void update() {
			this.value.set(TIME.format(LocalTime.now()));
		}
	}

	static final class Armor extends Hud {
		private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

		private record Piece(ItemStack stack, Component text, float left) {
		}

		private List<Piece> worn = List.of();

		Armor() {
			super("armor_status", "shield", "Armor", "Your armor and its health");
		}

		@Override
		protected void update() {
			List<Piece> pieces = new ArrayList<>();
			for (EquipmentSlot slot : SLOTS) {
				ItemStack stack = player().getItemBySlot(slot);
				if (!stack.isEmpty()) {
					float left = stack.isDamageableItem() ? 1F - stack.getDamageValue() / (float) stack.getMaxDamage() : 1F;
					pieces.add(new Piece(stack, Component.literal(Math.round(left * 100) + "%"), left));
				}
			}
			this.worn = pieces;
		}

		@Override
		public boolean hasContent() {
			return !this.worn.isEmpty();
		}

		@Override
		public float width() {
			return 92;
		}

		@Override
		public float height() {
			return Math.max(1, this.worn.size()) * 28 + 8;
		}

		@Override
		protected void draw(float w) {
			chip(0, 0, w, this.height());
			for (int i = 0; i < this.worn.size(); i++) {
				Piece piece = this.worn.get(i);
				float y = 4 + i * 28;
				Ui.item(piece.stack, 8, y + 4, 20);
				int color = piece.left > 0.5F ? GREEN : piece.left > 0.2F ? HudRenderer.YELLOW : RED;
				Ui.text(Ui.Type.CAPTION, piece.text, 36, y + 9, Ui.WHITE);
				bar(36, y + 18, w - 46, piece.left, color, color);
			}
			if (this.worn.isEmpty()) {
				Ui.symbol(this.symbol, 10, 10, 16, HudRenderer.YELLOW);
				Ui.text(Ui.Type.BODY, this.name, 34, 18, Ui.WHITE);
			}
		}
	}

	static final class Potions extends Hud {
		private record Row(Component name, Component time, float left, int color) {
		}

		private final Map<String, Integer> longest = new HashMap<>();
		private List<Row> rows = List.of();

		Potions() {
			super("potion_effects", "potion", "Potions", "Your effects and the time left");
		}

		@Override
		protected void update() {
			List<Row> now = new ArrayList<>();
			player().getActiveEffects().stream().map(this::row).sorted(Comparator.comparing(row -> row.name.getString())).forEach(now::add);
			if (now.isEmpty()) {
				this.longest.clear();
			}
			this.rows = now;
		}

		private Row row(MobEffectInstance effect) {
			String name = effect.getEffect().value().getDisplayName().getString();
			if (effect.getAmplifier() > 0) {
				name += " " + (effect.getAmplifier() + 1);
			}
			int color = 0xFF000000 | effect.getEffect().value().getColor();
			if (effect.isInfiniteDuration()) {
				return new Row(Component.literal(name), Component.literal("forever"), 1F, color);
			}
			int most = this.longest.merge(name, effect.getDuration(), Math::max);
			return new Row(Component.literal(name), Component.literal(duration(effect.getDuration() / 20)), effect.getDuration() / (float) Math.max(1, most), color);
		}

		@Override
		public boolean hasContent() {
			return !this.rows.isEmpty();
		}

		@Override
		public float width() {
			float widest = 80;
			for (Row row : this.rows) {
				widest = Math.max(widest, Ui.textWidth(Ui.Type.STRONG, row.name) + Ui.textWidth(Ui.Type.CAPTION, row.time) + 14);
			}
			return widest + 22;
		}

		@Override
		public float height() {
			return Math.max(1, this.rows.size()) * 28 + 8;
		}

		@Override
		protected void draw(float w) {
			chip(0, 0, w, this.height());
			for (int i = 0; i < this.rows.size(); i++) {
				Row row = this.rows.get(i);
				float y = 4 + i * 28;
				Ui.text(Ui.Type.STRONG, row.name, 11, y + 10, Ui.WHITE);
				Ui.right(Ui.Type.CAPTION, row.time, w - 11, y + 10, SOFT);
				bar(11, y + 20, w - 22, row.left, row.color, Ui.over(row.color, 0x50FFFFFF));
			}
			if (this.rows.isEmpty()) {
				Ui.symbol(this.symbol, 10, 10, 16, HudRenderer.YELLOW);
				Ui.text(Ui.Type.BODY, this.name, 34, 18, Ui.WHITE);
			}
		}
	}

	static final class Speed extends Line {
		private final Anim shown = new Anim(0);

		Speed() {
			super("speed", "walk", "Speed", "Blocks per second");
		}

		@Override
		protected void update() {
			this.value.set(String.format(Locale.ROOT, "%.1f b/s", Live.speed));
		}

		@Override
		public float width() {
			return Math.max(104, super.width());
		}

		@Override
		public float height() {
			return 38;
		}

		@Override
		protected void draw(float w) {
			chip(0, 0, w, 38);
			Ui.symbol(this.symbol, 9, 7, 16, HudRenderer.YELLOW);
			Ui.text(Ui.Type.STRONG, this.value.get(), 32, 15, Ui.WHITE);
			bar(10, 28, w - 20, this.shown.to((float) Live.speed / 10F, 120F), HudRenderer.YELLOW, HudRenderer.ORANGE);
		}
	}

	static final class Combo extends Line {
		private static final Component UNIT = Component.literal("combo");
		private final Anim size = new Anim(1);
		private int last;

		Combo() {
			super("combo", "swords", "Combo", "Hits in a row without being hurt");
		}

		@Override
		protected void update() {
			if (Live.combo > this.last) {
				this.size.jump(1.35F);
			}
			this.last = Live.combo;
			if (Live.combo > 0) {
				this.value.set("" + Live.combo);
			}
		}

		@Override
		public boolean hasContent() {
			return Live.combo > 0;
		}

		@Override
		protected float extra() {
			return Ui.textWidth(Ui.Type.CAPTION, UNIT) + 6;
		}

		@Override
		protected void draw(float w) {
			float size = this.size.spring(1F);
			Ui.pushScale(w / 2, 15, size);
			if (size > 1.02F) {
				Ui.glow(0, 0, w, 30, 9, 14, Ui.alpha(HudRenderer.ORANGE, (size - 1) * 2));
			}
			super.draw(w);
			Ui.text(Ui.Type.CAPTION, UNIT, 38 + this.value.width(Ui.Type.STRONG), 15.5F, HudRenderer.YELLOW);
			Ui.pop();
		}
	}

	static final class Memory extends Line {
		private final Anim shown = new Anim(0);
		private float used;

		Memory() {
			super("memory", "chip", "Memory", "Memory in use");
		}

		@Override
		protected void update() {
			Runtime runtime = Runtime.getRuntime();
			this.used = (runtime.totalMemory() - runtime.freeMemory()) / (float) runtime.maxMemory();
			this.value.set(Math.round(this.used * 100) + "%");
		}

		@Override
		protected float extra() {
			return 56;
		}

		@Override
		protected void draw(float w) {
			super.draw(w);
			boolean full = this.used > 0.85F;
			bar(w - 60, 13, 50, this.shown.to(this.used, 200F), full ? RED : HudRenderer.YELLOW, full ? RED : HudRenderer.ORANGE);
		}
	}

	static final class PlayTime extends Line {
		PlayTime() {
			super("play_time", "hourglass", "Play Time", "Time since you joined");
		}

		@Override
		protected void update() {
			this.value.set(duration((net.minecraft.util.Util.getMillis() - Live.joinedAt) / 1000));
		}
	}
}

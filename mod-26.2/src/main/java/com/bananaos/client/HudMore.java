package com.bananaos.client;

import com.bananaos.Ui;
import com.bananaos.client.Module.Label;
import com.bananaos.client.Module.Tab;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** More for the UI tab, and what the PvP tab puts on the screen. */
final class HudMore {
	private static final int GREEN = 0xFF5FD87A;
	private static final int RED = 0xFFFF6B5E;
	private static final int SOFT = 0xFFB9B9BF;

	private HudMore() {
	}

	private static LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	private static Level level() {
		return player().level();
	}

	/** A symbol and one text that is asked for every tick. An empty text hides it. */
	static final class Info extends HudWidgets.Line {
		private final Supplier<String> text;
		private String now = "";

		Info(Tab tab, String id, String symbol, String name, String description, Supplier<String> text) {
			super(tab, id, symbol, name, description);
			this.text = text;
			this.value.set(name);
		}

		@Override
		protected void update() {
			this.now = this.text.get();
			if (!this.now.isEmpty()) {
				this.value.set(this.now);
			}
		}

		@Override
		public boolean hasContent() {
			return !this.now.isEmpty();
		}
	}

	/** The same with a bar below it. */
	static class Gauge extends HudWidgets.Line {
		private final Supplier<String> text;
		private final Supplier<Float> amount;
		private final int color;
		private final Anim shown = new Anim(0);
		private String now = "";
		private float part;

		Gauge(Tab tab, String id, String symbol, String name, String description, int color, Supplier<String> text, Supplier<Float> amount) {
			super(tab, id, symbol, name, description);
			this.text = text;
			this.amount = amount;
			this.color = color;
			this.value.set(name);
		}

		@Override
		protected void update() {
			this.now = this.text.get();
			this.part = this.now.isEmpty() ? 0F : this.amount.get();
			if (!this.now.isEmpty()) {
				this.value.set(this.now);
			}
		}

		@Override
		public boolean hasContent() {
			return !this.now.isEmpty();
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
			HudWidgets.chip(0, 0, w, 38);
			Ui.symbol(this.symbol, 9, 7, 16, HudRenderer.YELLOW);
			Ui.text(Ui.Type.STRONG, this.value.get(), 32, 15, Ui.WHITE);
			int from = this.color == 0 ? HudRenderer.YELLOW : this.color;
			HudWidgets.bar(10, 28, w - 20, this.shown.to(this.part, 90F), from, this.color == 0 ? HudRenderer.ORANGE : Ui.mix(from, 0xFFFFFFFF, 0.25F));
		}
	}

	private static String one(double number) {
		return String.format(Locale.ROOT, "%.1f", number);
	}

	// --- the world ---

	static Module.Hud biome() {
		return new Info(Tab.UI, "biome", "sun", "Biome", "What the land around you is called", () -> Compat.biome(level(), player().blockPosition()).name().getString());
	}

	static Module.Hud day() {
		return new Info(Tab.UI, "world_day", "hourglass", "World Time", "The day and the time in the game", () -> {
			long time = Compat.dayTime(Minecraft.getInstance().level);
			long clock = Math.floorMod(time + 6000, 24000L);
			return String.format(Locale.ROOT, "Day %d, %02d:%02d", time / 24000 + 1, clock / 1000, clock % 1000 * 60 / 1000);
		});
	}

	static Module.Hud light() {
		return new Info(Tab.UI, "light_level", "sun", "Light Level", "How bright it is where you stand", () -> "Light " + level().getMaxLocalRawBrightness(player().blockPosition()));
	}

	static Module.Hud facing() {
		return new Info(Tab.UI, "facing", "compass", "Direction", "Where you look, in words", () -> {
			Direction way = player().getDirection();
			String name = way.getName();
			return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1) + switch (way) {
				case NORTH -> " (Z-)";
				case SOUTH -> " (Z+)";
				case WEST -> " (X-)";
				default -> " (X+)";
			};
		});
	}

	static Module.Hud chunk() {
		return new Info(Tab.UI, "chunk", "layout", "Chunk", "Your place inside of the chunk", () -> {
			BlockPos at = player().blockPosition();
			return (at.getX() & 15) + ", " + (at.getZ() & 15) + " in " + (at.getX() >> 4) + ", " + (at.getZ() >> 4);
		});
	}

	static Module.Hud portal() {
		return new Info(Tab.UI, "portal", "pin", "Portal Helper", "Where a portal here comes out", () -> {
			BlockPos at = player().blockPosition();
			if (level().dimension() == Level.NETHER) {
				return "Overworld " + at.getX() * 8 + ", " + at.getZ() * 8;
			}
			return level().dimension() == Level.OVERWORLD ? "Nether " + Math.floorDiv(at.getX(), 8) + ", " + Math.floorDiv(at.getZ(), 8) : "";
		});
	}

	static Module.Hud lookingAt() {
		return new Info(Tab.UI, "looking_at", "eye", "Looking At", "The name of the block in front of you", () -> {
			HitResult hit = Minecraft.getInstance().hitResult;
			return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? level().getBlockState(block.getBlockPos()).getBlock().getName().getString() : "";
		});
	}

	static Module.Hud weather() {
		return new Info(Tab.UI, "weather_now", "potion", "Weather", "Sun, rain or a storm", () -> level().isThundering() ? "Thunderstorm" : level().isRaining() ? "Raining" : "Clear");
	}

	// --- you ---

	/** What is in your hand and how much is left of it. */
	static final class Held extends Module.Hud {
		private final Label text = new Label("");
		private ItemStack stack = ItemStack.EMPTY;
		private float left = 1F;

		Held() {
			super("held_item", "brush", "Held Item", "What you hold and how long it lasts");
		}

		@Override
		protected void update() {
			this.stack = player().getMainHandItem();
			boolean breaks = this.stack.isDamageableItem();
			int most = this.stack.getMaxDamage();
			this.left = breaks ? 1F - this.stack.getDamageValue() / (float) most : 1F;
			this.text.set(breaks ? most - this.stack.getDamageValue() + " / " + most : "x" + count(this.stack.getItem()));
		}

		@Override
		public boolean hasContent() {
			return !this.stack.isEmpty();
		}

		@Override
		public float width() {
			return Math.max(96, 50 + this.text.width(Ui.Type.STRONG));
		}

		@Override
		public float height() {
			return 38;
		}

		@Override
		protected void draw(float w) {
			HudWidgets.chip(0, 0, w, 38);
			if (this.stack.isEmpty()) {
				Ui.symbol(this.symbol, 10, 11, 16, HudRenderer.YELLOW);
				Ui.text(Ui.Type.BODY, this.name, 36, 19, Ui.WHITE);
				return;
			}
			Ui.item(this.stack, 8, 8, 22);
			Ui.text(Ui.Type.STRONG, this.text.get(), 38, 14, Ui.WHITE);
			int color = this.left > 0.5F ? GREEN : this.left > 0.2F ? HudRenderer.YELLOW : RED;
			HudWidgets.bar(38, 26, w - 48, this.left, color, color);
		}
	}

	private static int count(Item item) {
		int found = 0;
		var inventory = player().getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(item)) {
				found += stack.getCount();
			}
		}
		return found;
	}

	static Module.Hud food() {
		return new Gauge(Tab.UI, "food_info", "sparkle", "Food", "Hunger, and what is hidden behind it", 0xFFE59A4A,
			() -> player().getFoodData().getFoodLevel() + " + " + one(player().getFoodData().getSaturationLevel()), () -> player().getFoodData().getSaturationLevel() / 20F);
	}

	static Module.Hud experience() {
		return new Gauge(Tab.UI, "xp_info", "star", "Experience", "How much is missing to the next level", 0xFF7FE04A, () -> {
			int missing = Math.round((1F - player().experienceProgress) * player().getXpNeededForNextLevel());
			return "Level " + player().experienceLevel + ", " + missing + " to go";
		}, () -> player().experienceProgress);
	}

	/** The inside of your inventory. */
	static final class Backpack extends Module.Hud {
		private boolean any;

		Backpack() {
			super("backpack", "layout", "Backpack", "Your inventory without opening it");
		}

		@Override
		protected void update() {
			this.any = false;
			for (int i = 9; i < 36; i++) {
				this.any |= !player().getInventory().getItem(i).isEmpty();
			}
		}

		@Override
		public boolean hasContent() {
			return this.any;
		}

		@Override
		public float width() {
			return 214;
		}

		@Override
		public float height() {
			return 82;
		}

		@Override
		protected void draw(float w) {
			HudWidgets.chip(0, 0, w, 82);
			for (int i = 0; i < 27; i++) {
				float x = 8 + i % 9 * 22;
				float y = 8 + i / 9 * 22;
				Ui.round(x, y, 21, 21, 4, 0x16FFFFFF);
				ItemStack stack = player().getInventory().getItem(i + 9);
				if (!stack.isEmpty()) {
					Ui.slotItem(player(), stack, x + 1.5F, y + 1.5F, 18, i);
				}
			}
		}
	}

	static Module.Hud slots() {
		return new Info(Tab.UI, "free_slots", "folder", "Free Slots", "How much room is left in your inventory", () -> {
			int free = 0;
			for (int i = 0; i < 36; i++) {
				free += player().getInventory().getItem(i).isEmpty() ? 1 : 0;
			}
			return free == 0 ? "Full" : free + (free == 1 ? " slot free" : " slots free");
		});
	}

	static Module.Hud walked() {
		return new Info(Tab.UI, "walked", "walk", "Distance", "How far you went since you joined", () -> Live.walked < 1000 ? Math.round(Live.walked) + " m" : String.format(Locale.ROOT, "%.2f km", Live.walked / 1000));
	}

	static Module.Hud jumps() {
		return new Info(Tab.UI, "jumps", "up", "Jumps", "Counts every jump since you joined", () -> Live.jumps + (Live.jumps == 1 ? " jump" : " jumps"));
	}

	static Module.Hud moving() {
		return new Info(Tab.UI, "moving", "walk", "Movement", "Sprinting, sneaking, swimming or flying", () -> {
			LocalPlayer player = player();
			return player.isFallFlying() ? "Gliding" : player.getAbilities().flying ? "Flying" : player.isSwimming() ? "Swimming" : player.isCrouching() ? "Sneaking" : player.isSprinting() ? "Sprinting" : Live.speed > 0.5 ? "Walking" : "Standing";
		});
	}

	static Module.Hud fall() {
		return new Info(Tab.UI, "fall", "down", "Fall Height", "How deep you are falling right now", () -> Live.falling > 1.5 ? one(Live.falling) + " blocks" : "");
	}

	// --- the server and the time ---

	static Module.Hud server() {
		return new Info(Tab.UI, "server_address", "monitor", "Server", "The address of the server you are on", () -> {
			var server = Minecraft.getInstance().getCurrentServer();
			return server == null ? "Singleplayer" : server.ip;
		});
	}

	static Module.Hud players() {
		return new Info(Tab.UI, "players_online", "people", "Players", "How many are online with you", () -> {
			int online = player().connection.getOnlinePlayers().size();
			return online + (online == 1 ? " player" : " players");
		});
	}

	static Module.Hud date() {
		DateTimeFormatter format = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
		return new Info(Tab.UI, "date", "clock", "Date", "The real day today", () -> LocalDate.now().format(format));
	}

	/** Starts and stops with its own key. */
	static final class Stopwatch extends HudWidgets.Line {
		private long before;
		private long since;

		Stopwatch() {
			super(Tab.UI, "stopwatch", "hourglass", "Stopwatch", "Start and stop it with its key");
		}

		void press() {
			long now = Util.getMillis();
			if (this.since != 0) {
				this.before += now - this.since;
				this.since = 0;
			} else {
				this.since = now;
			}
		}

		void clear() {
			this.before = 0;
			this.since = 0;
		}

		@Override
		protected void update() {
			long time = this.before + (this.since == 0 ? 0 : Util.getMillis() - this.since);
			this.value.set(HudWidgets.duration(time / 1000) + "." + time / 100 % 10);
		}

		@Override
		public float width() {
			return Math.max(96, super.width());
		}
	}

	/** Reminds you to look away from the screen. */
	static final class Break extends HudWidgets.Line {
		private long since;

		Break() {
			super(Tab.UI, "break_reminder", "bell", "Break Reminder", "Tells you when to rest your eyes");
		}

		@Override
		protected void update() {
			long now = Util.getMillis();
			long wait = (long) Modules.BREAK_AFTER.get() * 60_000L;
			if (this.since == 0) {
				this.since = now;
			}
			if (now - this.since >= wait) {
				this.since = now;
				Toasts.show("bell", "Time for a break", "You played for " + Math.round(Modules.BREAK_AFTER.get()) + " minutes. Drink something!", Toasts.Sound.BIG);
			}
			this.value.set("Break in " + Math.max(1, (wait - (now - this.since) + 59_999) / 60_000) + " min");
		}
	}

	// --- fun ---

	/** A small banana that dances, faster when you do. */
	static final class Dancer extends Module.Hud {
		private float beat;
		private long last;

		Dancer() {
			super("dancing_banana", "sparkle", "Dancing Banana", "It hops along while you play");
		}

		@Override
		protected void update() {
		}

		@Override
		public float width() {
			return 64;
		}

		@Override
		public float height() {
			return 70;
		}

		@Override
		protected void draw(float w) {
			long now = Util.getMillis();
			float passed = Math.min(100, now - this.last) / 1000F;
			this.last = now;
			NowPlaying.Song song = Music.LYRICS.isOn() || Music.CARD.isOn() || Music.BAR.isOn() ? NowPlaying.song() : null;
			this.beat += passed * (4.2F + (float) Math.min(6, Live.speed) * 0.8F + (song != null && song.playing() ? 3F : 0F));
			float hop = Math.abs(Mth.sin(this.beat));
			float side = Mth.sin(this.beat) * 5F;
			Ui.round(32 - 15 + hop * 4, 60, 30 - hop * 8, 5, 2.5F, Ui.alpha(0x000000, 0.35F - 0.18F * hop));
			Ui.pushScale(32 + side, 38 - hop * 12, 0.94F + 0.12F * hop);
			Ui.logo(8 + side, 14 - hop * 12, 48, 1F);
			Ui.pop();
		}
	}

	/** Your face, your name and your banana. */
	static final class NameCard extends Module.Hud {
		private final Label rank = new Label("");

		NameCard() {
			super("name_card", "person", "Name Card", "Your face, name and rank");
		}

		@Override
		protected void update() {
			this.rank.set(Rank.yours() == Rank.NONE ? "Banana Client" : Rank.yours().title);
		}

		@Override
		public float width() {
			return 62 + Math.max(Ui.textWidth(Ui.Type.STRONG, Ui.username()), this.rank.width(Ui.Type.CAPTION));
		}

		@Override
		public float height() {
			return 48;
		}

		@Override
		protected void draw(float w) {
			HudWidgets.chip(0, 0, w, 48);
			Ui.avatar(9, 9, 30);
			Ui.text(Ui.Type.STRONG, Ui.username(), 48, 17, Ui.WHITE);
			Ui.text(Ui.Type.CAPTION, this.rank.get(), 48, 33, HudRenderer.YELLOW);
		}
	}

	// --- fights ---

	/** How many you have left of what matters in a fight. */
	static final class Supplies extends Module.Hud {
		private static final Item[] ITEMS = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.ENDER_PEARL, Items.END_CRYSTAL, Items.EXPERIENCE_BOTTLE, Items.SPLASH_POTION, Items.WIND_CHARGE};

		private record Row(ItemStack stack, Component many) {
		}

		private List<Row> rows = List.of();

		Supplies() {
			super(Tab.PVP, "supplies", "potion", "Supplies", "Counts your apples, pearls and more");
		}

		@Override
		protected void update() {
			List<Row> now = new ArrayList<>();
			for (Item item : ITEMS) {
				int many = count(item);
				if (many > 0) {
					now.add(new Row(new ItemStack(item), Component.literal("" + many)));
				}
			}
			this.rows = now;
		}

		@Override
		public boolean hasContent() {
			return !this.rows.isEmpty();
		}

		@Override
		public float width() {
			return Math.max(2, this.rows.size()) * 34 + 12;
		}

		@Override
		public float height() {
			return 46;
		}

		@Override
		protected void draw(float w) {
			HudWidgets.chip(0, 0, w, 46);
			for (int i = 0; i < this.rows.size(); i++) {
				Ui.item(this.rows.get(i).stack, 13 + i * 34, 6, 20);
				Ui.centered(Ui.Type.CAPTION, this.rows.get(i).many, 23 + i * 34, 35, Ui.WHITE);
			}
			if (this.rows.isEmpty()) {
				Ui.symbol(this.symbol, 10, 15, 16, HudRenderer.YELLOW);
			}
		}
	}

	static Module.Hud totems() {
		return new Info(Tab.PVP, "totem_counter", "shield", "Totem Counter", "How many totems you have left", () -> {
			int many = count(Items.TOTEM_OF_UNDYING);
			return many + (many == 1 ? " totem" : " totems");
		});
	}

	static Module.Hud arrows() {
		return new Info(Tab.PVP, "arrow_counter", "right", "Arrow Counter", "Shows up when you hold a bow", () -> {
			LocalPlayer player = player();
			boolean bow = false;
			for (InteractionHand hand : InteractionHand.values()) {
				bow |= player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem;
			}
			int many = 0;
			for (int i = 0; bow && i < player.getInventory().getContainerSize(); i++) {
				ItemStack stack = player.getInventory().getItem(i);
				many += stack.getItem() instanceof ArrowItem ? stack.getCount() : 0;
			}
			return bow ? many + (many == 1 ? " arrow" : " arrows") : "";
		});
	}

	static Module.Hud cooldown() {
		return new Gauge(Tab.PVP, "attack_cooldown", "swords", "Attack Bar", "When your next hit is strong again", 0,
			() -> player().getAttackStrengthScale(0F) >= 1F ? "Ready" : Math.round(player().getAttackStrengthScale(0F) * 100) + "%", () -> player().getAttackStrengthScale(0F));
	}

	static Module.Hud reach() {
		return new Info(Tab.PVP, "hit_distance", "find", "Hit Distance", "How far away your last hit was", () -> Util.getMillis() - Live.reachedAt < 4000 ? String.format(Locale.ROOT, "%.2f blocks", Live.reach) : "");
	}

	static Module.Hud stats() {
		return new Info(Tab.PVP, "fight_stats", "star", "Fight Stats", "Wins, deaths and your streak", () -> Live.wins + " won, " + Live.deaths + " lost, streak " + Live.streak);
	}

	static Module.Hud shield() {
		return new Info(Tab.PVP, "shield_status", "shield", "Shield Status", "Whether your shield is ready", () -> {
			LocalPlayer player = player();
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack stack = player.getItemInHand(hand);
				if (stack.getItem() instanceof ShieldItem) {
					return player.getCooldowns().isOnCooldown(stack) ? "Broken, " + Math.round(player.getCooldowns().getCooldownPercent(stack, 0F) * 100) + "%" : player.isBlocking() ? "Blocking" : "Shield ready";
				}
			}
			return "";
		});
	}
}

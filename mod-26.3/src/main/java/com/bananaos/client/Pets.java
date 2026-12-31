package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Small friends that follow the players who use Banana Client, lie in their arms or wait where they were set down. They are only drawn: the mobs are never added to the
 * world, so nothing can hit, target or count them, and the server doesn't know about them.
 */
public final class Pets {
	/** Half as high as a player. A size of 1 is as big as this allows. */
	private static final float HIGHEST = 0.9F;
	private static final float WIDEST = 1.2F;
	public static final float SMALLEST = 0.2F;
	/** Twice as high as a player. */
	public static final float BIGGEST = 4F;
	/** Pets further away than this aren't drawn, and those of players a bit further away don't exist. */
	private static final double SEEN = 48;
	private static final int MOST = 24;
	/** Further away than this your pet comes back by itself, and a place further away from its player can't be right. */
	private static final double TOO_FAR = 48;
	private static final double FAR = 64;
	private static final double REACH = 4.5;
	/** How the game calls the everyday sound of a mob, the best one first. */
	private static final String[] SOUNDS = {"ambient", "ambient_without_item", "ambient_land", "idle", "idle_air", "idle_ground", "happy", "pollinate", "squish_small"};
	private static final Component NOWHERE = Component.literal("Look at a block with room on top for your pet");
	private static final Component AWAY = Component.literal("Your pet is too far away to pet");
	private static final Component BUSY = Component.literal("You can't hold your pet right now");

	/** How a pet gets around. */
	public enum Moves {
		WALK, HOP, FLY
	}

	/** Where a pet is. */
	enum Place {
		FOLLOW, ARMS, GROUND
	}

	/** A mob that can be a pet. */
	public static final class Kind {
		/** What the game calls it, also what others are told. */
		public final String id;
		public final String name;
		final Moves moves;
		/** How much room it takes up when looked at, in blocks and at its normal size. */
		public final float tall;
		public final float wide;
		/** Whether it shines by itself. */
		final boolean bright;
		private final EntityType<?> type;
		private boolean broken;
		@Nullable
		private SoundEvent sound;
		private boolean soundKnown;

		private Kind(String id, String name, Moves moves, float tall, float wide, boolean bright, EntityType<?> type) {
			this.id = id;
			this.name = name;
			this.moves = moves;
			this.tall = tall;
			this.wide = wide;
			this.bright = bright;
			this.type = type;
		}

		/** How far below its feet the game draws it, in blocks: squids hang down from where they are. */
		public float hangs() {
			return this.id.endsWith("squid") ? 1.28F : 0F;
		}

		/** What its normal size has to be multiplied with to have a size of 1. */
		float limit() {
			return Math.min(HIGHEST / Math.max(this.tall, this.type.getHeight()), WIDEST / Math.max(this.wide * 0.7F, this.type.getWidth()));
		}

		/** What it says when it is petted, or null when there is nothing nice. */
		@Nullable
		SoundEvent sound() {
			if (!this.soundKnown) {
				this.soundKnown = true;
				String who = this.id.equals("mooshroom") ? "cow" : this.id;
				for (int i = 0; i < SOUNDS.length && this.sound == null; i++) {
					Identifier found = Identifier.withDefaultNamespace("entity." + who + "." + SOUNDS[i]);
					if (BuiltInRegistries.SOUND_EVENT.containsKey(found)) {
						this.sound = SoundEvent.createVariableRangeEvent(found);
					}
				}
			}
			return this.sound;
		}

		public boolean isBroken() {
			return this.broken;
		}

		/** Leaves this one out from now on, as something about it doesn't work here. */
		public void broke(RuntimeException why) {
			if (!this.broken) {
				this.broken = true;
				ClientSettings.LOGGER.warn("Banana Client: the pet {} doesn't work here", this.id, why);
			}
		}

		/** A new one that belongs to no world, or null when that isn't possible. */
		@Nullable
		public LivingEntity make(Level level) {
			if (this.broken) {
				return null;
			}
			try {
				if (create(this.type, level) instanceof LivingEntity mob) {
					// The game gives out the numbers above 0, and only to what is in the world.
					mob.setId(--lastId);
					mob.setSilent(true);
					if (mob instanceof Mob brain) {
						// Also keeps piglins from shaking outside the nether.
						brain.setNoAi(true);
					}
					if (mob instanceof TamableAnimal animal) {
						animal.setTame(true, false);
					}
					mob.setOnGround(this.moves != Moves.FLY);
					return mob;
				}
				throw new IllegalStateException("Not a living mob");
			} catch (RuntimeException e) {
				this.broke(e);
				return null;
			}
		}
	}

	/** Every pet there is in this version of the game. */
	public static final List<Kind> ALL = new ArrayList<>();
	private static final Map<String, Kind> BY_ID = new HashMap<>();
	private static final Map<UUID, PetLife> LIVES = new HashMap<>();
	/** Those in somebody's arms or petted by them, by the number of that player in this world. Empty most of the time. */
	private static final Int2ObjectOpenHashMap<PetLife> HELD = new Int2ObjectOpenHashMap<>();
	private static int lastId = -1_000_000;
	/** Where your own pet should be. It gets there as soon as it can. */
	private static Place place = Place.FOLLOW;
	/** Where you set it down: x, y, z and the way it faces. Never changed, only replaced. */
	private static double @Nullable [] spot;
	@Nullable
	private static Level spotLevel;
	/** Set when something went wrong that isn't the fault of one kind. */
	private static boolean off;
	private static String sizeText = "";
	private static float size = 1F;

	static {
		add("sniffer", "Sniffer", Moves.WALK, 1.9F, 2.7F);
		add("zombie", "Zombie", Moves.WALK, 2F, 1.1F);
		add("axolotl", "Axolotl", Moves.WALK, 0.55F, 1.3F);
		add("creeper", "Creeper", Moves.WALK, 1.7F, 0.9F);
		add("fox", "Fox", Moves.WALK, 0.85F, 1.4F);
		add("wolf", "Wolf", Moves.WALK, 1F, 1.3F);
		add("cat", "Cat", Moves.WALK, 0.8F, 1.2F);
		add("panda", "Panda", Moves.WALK, 1.4F, 2F);
		add("allay", "Allay", Moves.FLY, 0.75F, 0.8F, true);
		add("bee", "Bee", Moves.FLY, 0.7F, 0.9F);
		add("parrot", "Parrot", Moves.FLY, 1F, 0.8F);
		add("frog", "Frog", Moves.HOP, 0.55F, 0.8F);
		add("rabbit", "Rabbit", Moves.HOP, 0.8F, 0.8F);
		add("slime", "Slime", Moves.HOP, 0.55F, 0.6F);
		add("magma_cube", "Magma cube", Moves.HOP, 0.55F, 0.6F, true);
		add("skeleton", "Skeleton", Moves.WALK, 2F, 1.1F);
		add("enderman", "Enderman", Moves.WALK, 2.95F, 1.1F);
		add("warden", "Warden", Moves.WALK, 2.9F, 2F);
		add("iron_golem", "Iron golem", Moves.WALK, 2.7F, 1.9F);
		add("snow_golem", "Snow golem", Moves.WALK, 1.95F, 1.1F);
		add("copper_golem", "Copper golem", Moves.WALK, 1.2F, 0.9F);
		add("happy_ghast", "Happy ghast", Moves.FLY, 4.5F, 4.6F);
		add("goat", "Goat", Moves.WALK, 1.5F, 1.6F);
		add("camel", "Camel", Moves.WALK, 2.7F, 2.7F);
		add("armadillo", "Armadillo", Moves.WALK, 0.75F, 1.1F);
		add("turtle", "Turtle", Moves.WALK, 0.5F, 1.6F);
		add("chicken", "Chicken", Moves.WALK, 1F, 0.9F);
		add("cow", "Cow", Moves.WALK, 1.5F, 1.7F);
		add("mooshroom", "Mooshroom", Moves.WALK, 1.8F, 1.7F);
		add("pig", "Pig", Moves.WALK, 1F, 1.5F);
		add("sheep", "Sheep", Moves.WALK, 1.4F, 1.6F);
		add("horse", "Horse", Moves.WALK, 2.1F, 2.3F);
		add("llama", "Llama", Moves.WALK, 2F, 1.7F);
		add("polar_bear", "Polar bear", Moves.WALK, 1.45F, 2.5F);
		add("blaze", "Blaze", Moves.FLY, 1.9F, 1.2F, true);
		add("breeze", "Breeze", Moves.WALK, 1.8F, 1.2F);
		add("creaking", "Creaking", Moves.WALK, 2.75F, 1.4F);
		add("piglin", "Piglin", Moves.WALK, 2F, 1.2F);
		add("villager", "Villager", Moves.WALK, 2F, 1F);
		add("witch", "Witch", Moves.WALK, 2.5F, 1F);
		add("strider", "Strider", Moves.WALK, 1.8F, 1.3F);
		add("spider", "Spider", Moves.WALK, 1F, 2.1F);
		add("squid", "Squid", Moves.FLY, 2.08F, 1.1F);
		add("glow_squid", "Glow squid", Moves.FLY, 2.08F, 1.1F, true);
		add("bat", "Bat", Moves.FLY, 0.9F, 1F);
		add("vex", "Vex", Moves.FLY, 0.9F, 1.2F, true);
		add("phantom", "Phantom", Moves.FLY, 0.7F, 2.6F);
	}

	private Pets() {
	}

	private static void add(String id, String name, Moves moves, float tall, float wide) {
		add(id, name, moves, tall, wide, false);
	}

	/** Mobs that this version of the game doesn't have are left out. */
	private static void add(String id, String name, Moves moves, float tall, float wide, boolean bright) {
		BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace(id)).ifPresent(type -> {
			Kind kind = new Kind(id, name, moves, tall, wide, bright, type);
			ALL.add(kind);
			BY_ID.put(id, kind);
		});
	}

	// --- what works differently between Minecraft versions ---

	/** Without the usual checks, or there would be no zombies in a peaceful world. */
	@Nullable
	private static Entity create(EntityType<?> type, Level level) {
		return type.create(level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));
	}

	private static CameraRenderState camera() {
		return Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
	}

	// --- your own pick ---

	/** The pet with this id, or null for none and for one that this version doesn't know. */
	@Nullable
	public static Kind find(String id) {
		return BY_ID.get(id);
	}

	/** Your own pet, or null. */
	@Nullable
	public static Kind picked() {
		return find(ClientSettings.pick("pet"));
	}

	public static void pick(@Nullable Kind kind) {
		ClientSettings.pick("pet", kind == null ? "" : kind.id);
	}

	/** The size chosen for your own pet, where 1 is half as high as you: 0.2 to 4. */
	public static float size() {
		String text = ClientSettings.pick("petSize");
		if (!text.equals(sizeText)) {
			sizeText = text;
			try {
				size = allowed(text.isEmpty() ? 1F : Float.parseFloat(text));
			} catch (NumberFormatException e) {
				size = 1F;
			}
		}
		return size;
	}

	public static void size(float share) {
		ClientSettings.pick("petSize", Float.toString(Math.round(allowed(share) * 100) / 100F));
	}

	private static float allowed(float share) {
		return Float.isFinite(share) ? Mth.clamp(share, SMALLEST, BIGGEST) : 1F;
	}

	// --- where your own pet is ---

	/** Where it is or goes to, for {@link Looks}. */
	static String placeName() {
		return place == Place.FOLLOW || picked() == null ? "" : place.name();
	}

	/** Where it stands in the world and the way it faces, or null while it is with you. */
	static double @Nullable [] shownSpot() {
		return place == Place.GROUND && picked() != null ? spot : null;
	}

	/** Your pet as it is in the world, or null. */
	@Nullable
	private static PetLife yours() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (off || player == null || picked() == null) {
			return null;
		}
		PetLife life = LIVES.get(player.getUUID());
		return life == null || life.kind.broken ? null : life;
	}

	/** Whether the keys are for the pet right now. With a cat on they are for the cat, unless you hold the pet or look at it. */
	private static boolean isMeant() {
		PetLife life = yours();
		return life != null && (place == Place.ARMS || !CatLife.hasCat() || isLookedAt(life));
	}

	private static boolean isLookedAt(PetLife life) {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && life.isShown() && !life.isHopping() && !life.isHeld() && life.mob.level() == player.level() && CatLife.looksAt(player, life.looks());
	}

	/** Has it follow you again. */
	private static void follow() {
		place = Place.FOLLOW;
		spot = null;
		spotLevel = null;
	}

	/** Makes room in your arms for the cat. */
	static void letGo() {
		if (place == Place.ARMS) {
			follow();
		}
	}

	/** Picks your pet up, or lets it follow you again. Returns whether the key was for the pet. */
	public static boolean pickUp() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !isMeant()) {
			return false;
		}
		if (place == Place.ARMS) {
			follow();
		} else if (!PetLife.canHold(player)) {
			Compat.hint(BUSY);
		} else {
			follow();
			CatLife.letGo();
			place = Place.ARMS;
		}
		return true;
	}

	/** Sets your pet down on the block you look at, or calls it back. Returns whether the key was for the pet. */
	public static boolean setDown() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || !isMeant()) {
			return false;
		}
		if (place == Place.GROUND) {
			follow();
			return true;
		}
		Vec3 found = CatLife.seat(player.level(), minecraft.hitResult);
		if (found == null) {
			Compat.hint(NOWHERE);
			return true;
		}
		place = Place.GROUND;
		// It turns around to look at you.
		spot = new double[] {found.x, found.y, found.z, Math.toDegrees(Mth.atan2(player.getZ() - found.z, player.getX() - found.x)) - 90};
		spotLevel = player.level();
		return true;
	}

	/** Pets your pet, wherever it is. Returns whether the key was for the pet. */
	public static boolean pet() {
		LocalPlayer player = Minecraft.getInstance().player;
		PetLife life = yours();
		if (player == null || life == null || !isMeant()) {
			return false;
		}
		if (!life.isShown() || life.mob.distanceToSqr(player) > (REACH + 1) * (REACH + 1)) {
			Compat.hint(AWAY);
		} else {
			life.pet();
			HELD.put(player.getId(), life);
		}
		return true;
	}

	/**
	 * A right click on your pet. One that was set down always gets it. While it follows you or lies in your arms that only
	 * counts with empty hands, or it would be in the way when you eat, shoot or build.
	 */
	public static boolean petLookedAt() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		PetLife life = yours();
		if (player == null || life == null) {
			return false;
		}
		if (place != Place.GROUND && (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty() || isUseful(player, minecraft.hitResult))) {
			return false;
		}
		// Doors and the like still work with a pet in the arms.
		boolean inArms = life.isHeld() && place == Place.ARMS && (minecraft.hitResult == null || minecraft.hitResult.getType() == HitResult.Type.MISS);
		if (!inArms && !isLookedAt(life)) {
			return false;
		}
		life.pet();
		HELD.put(player.getId(), life);
		return true;
	}

	/** Whether a click with empty hands does something there, like opening a chest or trading. */
	private static boolean isUseful(LocalPlayer player, @Nullable HitResult hit) {
		return hit != null && (hit.getType() == HitResult.Type.ENTITY || hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK && player.level().getBlockState(block.getBlockPos()).hasBlockEntity());
	}

	/** Brings your pet back when it can't be where it should be. */
	private static void check(LocalPlayer you, ClientLevel level) {
		if (place == Place.FOLLOW) {
			return;
		}
		Kind kind = picked();
		if (kind == null || kind.broken || place == Place.ARMS && !PetLife.canHold(you)) {
			follow();
		} else if (place == Place.GROUND) {
			double[] at = spot;
			if (at == null || spotLevel != level || you.distanceToSqr(at[0], at[1], at[2]) > TOO_FAR * TOO_FAR || CatLife.gone(level, at[0], at[1], at[2])) {
				follow();
			}
		}
	}

	// --- in the arms ---

	/** The pet a player holds or pets, or null. */
	@Nullable
	private static PetLife held(int player) {
		PetLife life = off || HELD.isEmpty() ? null : HELD.get(player);
		if (life == null || life.kind.broken) {
			return null;
		}
		LocalPlayer you = Minecraft.getInstance().player;
		// Turned off a moment ago, while the game is paused.
		return you != null && you.getId() == player && picked() == null ? null : life;
	}

	/** How much of a player's pet is in their arms, from 0 to 1. */
	static float inArms(int player) {
		PetLife life = held(player);
		return life == null ? 0F : life.inArms(Cosmetics.partialTick());
	}

	/** How much a player is petting their pet, from 0 to 1. */
	static float petted(int player) {
		PetLife life = held(player);
		return life == null ? 0F : life.petted(Cosmetics.partialTick());
	}

	/** Draws the pet in a player's arms, on their model. */
	static void onPlayer(PlayerModel model, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
		PetLife life = held(state.id);
		if (life == null || !life.isHeld()) {
			return;
		}
		try {
			PoseStack body = new PoseStack();
			body.last().set(pose.last());
			model.body.translateAndRotate(body);
			// Sneaking tips the body over, but not all of the pet with it.
			life.drawHeld(body, collector, camera(), light, Cosmetics.partialTick(), state.isCrouching ? model.body.xRot * 0.7F : 0F, false);
		} catch (RuntimeException e) {
			life.kind.broke(e);
		}
	}

	/** Draws the pet in your own arms as you see it yourself. */
	static void firstPerson(PoseStack pose, SubmitNodeCollector collector, int light) {
		LocalPlayer you = Minecraft.getInstance().player;
		PetLife life = you == null ? null : held(you.getId());
		if (life == null) {
			return;
		}
		try {
			life.drawHeld(pose, collector, camera(), light, Cosmetics.partialTick(), 0F, true);
		} catch (RuntimeException e) {
			life.kind.broke(e);
		}
	}

	// --- in the world ---

	/** Every game tick while in a world. */
	static void tick() {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (off || level == null || minecraft.player == null || minecraft.isPaused()) {
			return;
		}
		try {
			check(minecraft.player, level);
			LIVES.values().forEach(life -> life.wanted = false);
			Vec3 you = minecraft.player.position();
			List<Player> owners = new ArrayList<>();
			for (Player player : level.players()) {
				if (player.distanceToSqr(you) < (SEEN + 16) * (SEEN + 16) && kind(Looks.of(player.getUUID())) != null && (Settings.OTHER_PETS.chosen() == 1 || Looks.isYou(player.getUUID()))) {
					owners.add(player);
				}
			}
			if (owners.size() > MOST) {
				owners.sort((a, b) -> Double.compare(a.distanceToSqr(you), b.distanceToSqr(you)));
				owners = owners.subList(0, MOST);
			}
			HELD.clear();
			for (Player owner : owners) {
				tick(owner, level);
			}
			LIVES.values().removeIf(life -> !life.wanted);
		} catch (RuntimeException e) {
			turnOff(e);
		}
	}

	@Nullable
	private static Kind kind(@Nullable Looks looks) {
		Kind kind = looks == null ? null : find(looks.pet());
		return kind == null || kind.broken ? null : kind;
	}

	private static void tick(Player owner, ClientLevel level) {
		Looks looks = Looks.of(owner.getUUID());
		Kind kind = kind(looks);
		if (looks == null || kind == null) {
			return;
		}
		PetLife life = LIVES.get(owner.getUUID());
		if (life == null || life.kind != kind || life.mob.level() != level) {
			LivingEntity mob = kind.make(level);
			if (mob == null) {
				return;
			}
			life = new PetLife(kind, mob, owner.getUUID());
			LIVES.put(owner.getUUID(), life);
		}
		life.wanted = true;
		Place wanted = switch (looks.petPlace()) {
			case "ARMS" -> Place.ARMS;
			case "GROUND" -> Place.GROUND;
			default -> Place.FOLLOW;
		};
		double[] seat = looks.petSpot();
		if (wanted == Place.GROUND && (seat == null || owner.distanceToSqr(seat[0], seat[1], seat[2]) > FAR * FAR)) {
			wanted = Place.FOLLOW;
		}
		try {
			life.tick(owner, allowed(looks.petSize()), wanted, seat);
			if (life.needsArms()) {
				HELD.put(owner.getId(), life);
			}
		} catch (RuntimeException e) {
			kind.broke(e);
		}
	}

	private static void turnOff(RuntimeException why) {
		off = true;
		left();
		ClientSettings.LOGGER.warn("Banana Client: something went wrong with the pets, so they are off until the next start", why);
	}

	/** Called when you left the world. */
	static void left() {
		LIVES.clear();
		HELD.clear();
		follow();
	}

	/** The names above the pets, yours and those of others. */
	static void names(NameTags.Tag tag) {
		Minecraft minecraft = Minecraft.getInstance();
		if (off || LIVES.isEmpty() || minecraft.player == null) {
			return;
		}
		boolean first = minecraft.options.getCameraType().isFirstPerson();
		for (Map.Entry<UUID, PetLife> each : LIVES.entrySet()) {
			PetLife life = each.getValue();
			boolean yours = Looks.isYou(each.getKey());
			if (life.kind.broken || life.mob.level() != minecraft.level || !life.isShown() || !Settings.shownName(yours) || yours && first && life.inArms(1F) > 0F) {
				continue;
			}
			Looks looks = Looks.of(each.getKey());
			if (looks != null) {
				tag.show(life.kind.name, life.top(Cosmetics.partialTick()), 0F);
			}
		}
	}

	/** Draws every pet that isn't in somebody's arms, yours and those of others. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
		if (off || LIVES.isEmpty()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		try {
			float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			CameraRenderState view = camera();
			PetLife yours = minecraft.options.getCameraType().isFirstPerson() ? yours() : null;
			for (PetLife life : LIVES.values()) {
				if (!life.kind.broken && life.mob.level() == minecraft.level && life.isShown() && !life.isHeld() && life.mob.distanceToSqr(camera) < SEEN * SEEN) {
					try {
						life.draw(pose, collector, view, camera, partial, life == yours);
					} catch (RuntimeException e) {
						life.kind.broke(e);
					}
				}
			}
		} catch (RuntimeException e) {
			turnOff(e);
		}
	}
}

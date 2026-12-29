package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Small friends that follow the players who use Banana Client. They are only drawn: the mobs are never added to the
 * world, so nothing can hit, target or count them, and the server doesn't know about them.
 */
public final class Pets {
	/** Half as high as a player, which is the most a pet may be. */
	private static final float HIGHEST = 0.9F;
	private static final float WIDEST = 1.2F;
	public static final float SMALLEST = 0.2F;
	/** Pets further away than this aren't drawn, and those of players a bit further away don't exist. */
	private static final double SEEN = 48;
	private static final int MOST = 24;

	/** How a pet gets around. */
	public enum Moves {
		WALK, HOP, FLY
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

		private Kind(String id, String name, Moves moves, float tall, float wide, boolean bright, EntityType<?> type) {
			this.id = id;
			this.name = name;
			this.moves = moves;
			this.tall = tall;
			this.wide = wide;
			this.bright = bright;
			this.type = type;
		}

		/** What its normal size has to be multiplied with to be as big as a pet may be. */
		float limit() {
			return Math.min(HIGHEST / Math.max(this.tall, this.type.getHeight()), WIDEST / Math.max(this.wide * 0.7F, this.type.getWidth()));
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
	private static int lastId = -1_000_000;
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

	/** The size chosen for your own pet, compared to the biggest it may be: 0.2 to 1. */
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
		return Float.isFinite(share) ? Mth.clamp(share, SMALLEST, 1F) : 1F;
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
			LIVES.values().forEach(life -> life.wanted = false);
			Vec3 you = minecraft.player.position();
			List<Player> owners = new ArrayList<>();
			for (Player player : level.players()) {
				if (player.distanceToSqr(you) < (SEEN + 16) * (SEEN + 16) && kind(Looks.of(player.getUUID())) != null) {
					owners.add(player);
				}
			}
			if (owners.size() > MOST) {
				owners.sort((a, b) -> Double.compare(a.distanceToSqr(you), b.distanceToSqr(you)));
				owners = owners.subList(0, MOST);
			}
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
		try {
			life.tick(owner, allowed(looks.petSize()));
		} catch (RuntimeException e) {
			kind.broke(e);
		}
	}

	private static void turnOff(RuntimeException why) {
		off = true;
		LIVES.clear();
		ClientSettings.LOGGER.warn("Banana Client: something went wrong with the pets, so they are off until the next start", why);
	}

	/** Called when you left the world. */
	static void left() {
		LIVES.clear();
	}

	/** Draws every pet, yours and those of others. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
		if (off || LIVES.isEmpty()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		try {
			float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			CameraRenderState view = camera();
			for (PetLife life : LIVES.values()) {
				if (!life.kind.broken && life.mob.level() == minecraft.level && life.isShown() && life.mob.distanceToSqr(camera) < SEEN * SEEN) {
					try {
						life.draw(pose, collector, view, camera, partial);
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

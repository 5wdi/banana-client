package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The ears and cats of the other players who use Banana Client. {@link Looks} only says where a cat should be; how it
 * gets there and what it does there is made up here, so on every screen it may be doing something else.
 */
final class OtherCats {
	/** How many cats on the ground are drawn at once, and from how far away. */
	private static final int MOST = 24;
	private static final double FAR = 64;
	private static final RandomSource RANDOM = RandomSource.create();

	private static final Map<UUID, Theirs> ALL = new HashMap<>();
	/** The same ones by the number of their player in this world. */
	private static final Int2ObjectOpenHashMap<Theirs> PLAYERS = new Int2ObjectOpenHashMap<>();
	private static final List<Theirs> NEAR = new ArrayList<>();
	@Nullable
	private static ClientLevel world;
	private static long ticks;
	private static boolean broken;

	private OtherCats() {
	}

	/** The ears and the cat of one player. */
	private static final class Theirs extends CatLife.Cat {
		/** Not everyone's cat breathes and blinks at the same moment. */
		private final float offset = RANDOM.nextFloat() * 100F;
		private AbstractClientPlayer owner;
		@Nullable
		private Looks looks;
		/** Null without a cat, or while nobody can know where it is. */
		private CatBody.@Nullable Coat coat;
		private CatBody body;
		private Cosmetics.Ears ears;
		private long seen;
		private Vec3 position = Vec3.ZERO;
		private double away;

		void tick(AbstractClientPlayer owner, Looks looks) {
			this.owner = owner;
			this.seen = ticks;
			boolean had = this.coat != null;
			CatLife.Place wanted = place(looks.place());
			double[] seat = looks.spot();
			if (wanted == CatLife.Place.GROUND && (seat == null || owner.distanceToSqr(seat[0], seat[1], seat[2]) > FAR * FAR)) {
				// Your own cat never stays that far away from you either.
				this.coat = null;
			} else if (looks != this.looks || !had) {
				this.coat = CatBody.Coat.of(looks.cat(), looks.lights(), looks.twinkle());
			}
			this.looks = looks;
			if (this.coat == null) {
				return;
			}
			long now = Util.getMillis();
			if (!had) {
				// It has been there for a while already.
				this.from = wanted;
				this.to = wanted;
				this.hoppedAt(now - 5000 - RANDOM.nextInt(18_000));
				if (wanted == CatLife.Place.GROUND) {
					this.sit(seat);
					this.rest.start(now - RANDOM.nextInt(30_000));
				}
			} else if (!this.hopping()) {
				if (wanted == CatLife.Place.GROUND && this.to == wanted && !this.sitsAt(seat)) {
					// Sat down somewhere else, so it goes there from its player.
					this.hop(CatLife.Place.HEAD, now);
				} else if (wanted != this.to) {
					if (wanted == CatLife.Place.GROUND) {
						this.sit(seat);
					}
					this.hop(wanted, now);
				}
			}
		}

		private void sit(double[] seat) {
			this.spot = new Vec3(seat[0], seat[1], seat[2]);
			this.facing = (float) (seat[3] % 360);
		}

		private boolean sitsAt(double[] seat) {
			return this.spot.x == seat[0] && this.spot.y == seat[1] && this.spot.z == seat[2];
		}

		private CatBody body() {
			if (this.body == null) {
				this.body = new CatBody();
			}
			return this.body;
		}

		private Cosmetics.Ears ears() {
			if (this.ears == null) {
				this.ears = new Cosmetics.Ears();
			}
			return this.ears;
		}

		private static CatLife.Place place(String name) {
			return switch (name) {
				case "SHOULDER" -> CatLife.Place.SHOULDER;
				case "ARMS" -> CatLife.Place.ARMS;
				case "GROUND" -> CatLife.Place.GROUND;
				default -> CatLife.Place.HEAD;
			};
		}
	}

	/** Every game tick: looks up what the players around you wear, so drawing doesn't have to. */
	static void tick(@Nullable LocalPlayer you) {
		if (broken) {
			return;
		}
		try {
			ClientLevel level = Minecraft.getInstance().level;
			if (level != world || you == null) {
				left();
				world = level;
			}
			if (level == null || you == null) {
				return;
			}
			ticks++;
			PLAYERS.clear();
			for (AbstractClientPlayer player : level.players()) {
				UUID id = player.getUUID();
				Looks looks = player == you || Settings.OTHER_CATS.chosen() == 0 || Looks.isYou(id) ? null : Looks.of(id);
				if (looks == null) {
					continue;
				}
				Theirs theirs = ALL.get(id);
				if (theirs == null) {
					theirs = new Theirs();
					ALL.put(id, theirs);
				}
				theirs.tick(player, looks);
				PLAYERS.put(player.getId(), theirs);
			}
			if (ALL.size() > PLAYERS.size()) {
				ALL.values().removeIf(theirs -> theirs.seen != ticks);
			}
		} catch (RuntimeException e) {
			stop(e);
		}
	}

	/** Forgets everyone, after leaving the world. */
	static void left() {
		ALL.clear();
		PLAYERS.clear();
		NEAR.clear();
		world = null;
	}

	private static void stop(RuntimeException e) {
		broken = true;
		left();
		ClientSettings.LOGGER.warn("Banana Client: the cats of other players stay hidden until the next start", e);
	}

	/** The cat of the player with that number, or null. */
	static CatLife.@Nullable Cat of(int player) {
		Theirs theirs = PLAYERS.get(player);
		return theirs == null || theirs.coat == null ? null : theirs;
	}

	/** Draws what somebody else wears, on their player. */
	static void onPlayer(PlayerModel model, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
		Theirs theirs = PLAYERS.get(state.id);
		if (theirs == null || theirs.looks == null) {
			return;
		}
		try {
			boolean ears = theirs.looks.ears();
			boolean cat = theirs.coat != null && !theirs.inWorld();
			if (ears || cat) {
				Cosmetics.wear(model, copy(pose), collector, light, state, Cosmetics.clock() + theirs.offset, theirs, ears ? theirs.ears() : null, cat ? theirs.body() : null, theirs.coat);
			}
		} catch (RuntimeException e) {
			stop(e);
		}
	}

	/** The names next to the cats of others. An invisible player would be found by it, so those have none. */
	static void names(NameTags.Tag tag) {
		if (PLAYERS.isEmpty() || !Settings.shownName(false) || Minecraft.getInstance().level != world) {
			return;
		}
		for (Theirs theirs : PLAYERS.values()) {
			if (theirs.coat != null && theirs.looks != null && !(theirs.owner.isInvisible() && (!theirs.inWorld() || theirs.hopping()))) {
				Cosmetics.name(tag, theirs, theirs.owner, NameTags.cat(theirs.looks.cat(), theirs.looks.catName()));
			}
		}
	}

	/** Draws the cats that others sat down, the closest ones first. */
	static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
		ClientLevel level = Minecraft.getInstance().level;
		if (PLAYERS.isEmpty() || level != world) {
			return;
		}
		try {
			NEAR.clear();
			for (Theirs theirs : PLAYERS.values()) {
				// On its way it would show where an invisible player is.
				if (theirs.coat == null || !theirs.inWorld() || theirs.hopping() && theirs.owner.isInvisible()) {
					continue;
				}
				theirs.position = theirs.position(theirs.owner.getPosition(Cosmetics.partialTick()), false);
				theirs.away = theirs.position.distanceToSqr(camera);
				if (theirs.away <= FAR * FAR && level.hasChunkAt(BlockPos.containing(theirs.position))) {
					NEAR.add(theirs);
				}
			}
			if (NEAR.size() > MOST) {
				NEAR.sort(Comparator.comparingDouble(theirs -> theirs.away));
			}
			for (int i = 0; i < Math.min(MOST, NEAR.size()); i++) {
				Theirs theirs = NEAR.get(i);
				Cosmetics.inWorld(copy(pose), collector, camera, Cosmetics.clock() + theirs.offset, theirs, theirs.position, theirs.body(), theirs.coat);
			}
		} catch (RuntimeException e) {
			stop(e);
		}
	}

	/** If something goes wrong halfway, the game's own one is still in order. */
	private static PoseStack copy(PoseStack pose) {
		PoseStack copy = new PoseStack();
		copy.last().set(pose.last());
		return copy;
	}
}

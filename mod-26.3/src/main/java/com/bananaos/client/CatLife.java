package com.bananaos.client;

import com.bananaos.BananaOs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Where the cat is: it lives on your head, visits a shoulder now and then, sits in your arms while you hold it, and
 * stays where you sat it down. All of it only happens on your own screen.
 */
public final class CatLife {
	public enum Place {
		HEAD, SHOULDER, ARMS, GROUND
	}

	/** Seconds a hop from one place to another takes. */
	private static final float HOP = 0.6F;
	/** How long it is petted for each time, in milliseconds. */
	private static final long PET = 1500;
	/** Further away than this it comes back by itself. */
	private static final double TOO_FAR = 48;
	private static final double REACH = 4.5;
	private static final RandomSource RANDOM = RandomSource.create();
	private static final SoundEvent PURR = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("entity.cat.purr"));
	private static final SoundEvent HAPPY = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("entity.cat.purreow"));

	private static Place from = Place.HEAD;
	private static Place to = Place.HEAD;
	private static boolean held;
	/** 1 for the left shoulder and -1 for the right one. */
	private static int side = 1;
	private static long hoppedAt = Util.getMillis() - 5000;
	/** When it wants to go somewhere else by itself. */
	private static long restless = Util.getMillis() + 22_000;

	/** Where it sits in the world, and in which one. */
	private static Vec3 spot = Vec3.ZERO;
	private static float facing;
	@Nullable
	private static Level world;

	private static long pettedFrom;
	private static long pettedUntil;
	private static long nextHeart;
	private static long nextPurr;

	private CatLife() {
	}

	public static boolean hasCat() {
		return Modules.BANANAS.isOn() || Modules.JAKES_CAT.isOn() || Modules.FIVES_CAT.isOn();
	}

	public static boolean isHeld() {
		return held;
	}

	/** Whether it was sat down somewhere. */
	public static boolean isSitting() {
		return to == Place.GROUND;
	}

	/** Picks the cat up or puts it back on your head; without a cat there is nothing to pick up. */
	public static boolean pickUp() {
		if (!hasCat()) {
			held = false;
			return false;
		}
		held = !held;
		tick();
		return true;
	}

	/** Sits the cat down on the block you look at, or calls it back. Returns whether it did. */
	public static boolean sitDown() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (!hasCat() || player == null || hopping()) {
			return false;
		}
		if (to == Place.GROUND) {
			hop(Place.HEAD, Util.getMillis());
			return true;
		}
		Vec3 found = seat(player.level(), minecraft.hitResult);
		if (found == null) {
			Compat.hint(BananaOs.text("client.cat.nowhere"));
			return false;
		}
		held = false;
		spot = found;
		world = player.level();
		// It turns around to look at you.
		facing = (float) Math.toDegrees(Mth.atan2(player.getZ() - found.z, player.getX() - found.x)) - 90F;
		hop(Place.GROUND, Util.getMillis());
		return true;
	}

	/** The top of the block someone looks at, if there is room for a cat. */
	@Nullable
	private static Vec3 seat(Level level, @Nullable HitResult hit) {
		if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		BlockPos pos = block.getBlockPos();
		VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
		if (shape.isEmpty() || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
			return null;
		}
		Vec3 at = hit.getLocation();
		boolean top = block.getDirection() == Direction.UP;
		double y = top ? at.y : pos.getY() + shape.max(Direction.Axis.Y);
		// Not over the edge.
		return new Vec3(pos.getX() + Mth.clamp(at.x - pos.getX(), 0.25, 0.75), y, pos.getZ() + Mth.clamp(at.z - pos.getZ(), 0.25, 0.75));
	}

	/** Pets the cat, wherever it is. Returns whether it felt that. */
	public static boolean pet() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!hasCat() || player == null) {
			return false;
		}
		if (to == Place.GROUND && spot.distanceTo(player.position()) > REACH + 1) {
			Compat.hint(BananaOs.text("client.cat.far"));
			return false;
		}
		long now = Util.getMillis();
		if (now >= pettedUntil) {
			pettedFrom = now;
			nextHeart = now + 150;
		}
		pettedUntil = now + PET;
		if (now >= nextPurr) {
			nextPurr = now + 2600;
			Vec3 at = where(player);
			player.level().playLocalSound(at.x, at.y, at.z, RANDOM.nextInt(4) == 0 ? HAPPY : PURR, SoundSource.NEUTRAL, 0.7F, 0.95F + 0.1F * RANDOM.nextFloat(), false);
		}
		return true;
	}

	/** Pets the cat when it sits right where you look. */
	public static boolean petLookedAt() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (!hasCat() || to != Place.GROUND || hopping() || player == null || player.level() != world) {
			return false;
		}
		Vec3 eyes = player.getEyePosition();
		Vec3 end = eyes.add(player.getViewVector(1F).scale(REACH));
		Vec3 hit = new AABB(spot.x - 0.3, spot.y, spot.z - 0.3, spot.x + 0.3, spot.y + 0.75, spot.z + 0.3).clip(eyes, end).orElse(null);
		if (hit == null || minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS && minecraft.hitResult.getLocation().distanceTo(eyes) < hit.distanceTo(eyes)) {
			return false;
		}
		return pet();
	}

	/** Starts the next hop when it is time for one. A hop is always finished first. */
	public static void tick() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!hasCat() || player == null) {
			held = false;
			pettedUntil = 0;
			if (from == Place.GROUND || to == Place.GROUND) {
				home();
			}
		}
		long now = Util.getMillis();
		if (player != null && now < pettedUntil && now >= nextHeart) {
			nextHeart = now + 260;
			Vec3 at = where(player);
			player.level().addParticle(ParticleTypes.HEART, at.x + (RANDOM.nextFloat() - 0.5) * 0.5, at.y + 0.2 + RANDOM.nextFloat() * 0.2, at.z + (RANDOM.nextFloat() - 0.5) * 0.5, 0, 0.02, 0);
		}
		if (to == Place.GROUND && player != null) {
			if (player.level() != world || spot.distanceTo(player.position()) > TOO_FAR) {
				home();
			}
		}
		if (hopping()) {
			return;
		}
		if (to == Place.GROUND && !held && player != null && gone(player.level())) {
			hop(Place.HEAD, now);
		} else if (held != (to == Place.ARMS)) {
			hop(held ? Place.ARMS : Place.HEAD, now);
		} else if (!held && to != Place.GROUND && now >= restless) {
			hop(to == Place.HEAD ? Place.SHOULDER : Place.HEAD, now);
		}
	}

	/** Whether the block it sat on isn't there anymore. */
	private static boolean gone(Level level) {
		BlockPos below = BlockPos.containing(spot.x, spot.y - 0.05, spot.z);
		return level.hasChunkAt(below) && level.getBlockState(below).getCollisionShape(level, below).isEmpty();
	}

	/** Back on your head at once. */
	private static void home() {
		from = Place.HEAD;
		to = Place.HEAD;
		world = null;
		hoppedAt = Util.getMillis() - 5000;
		restless = Util.getMillis() + 22_000;
	}

	private static boolean hopping() {
		return Util.getMillis() - hoppedAt < HOP * 1000;
	}

	private static void hop(Place place, long now) {
		from = to;
		to = place;
		hoppedAt = now;
		if (place == Place.SHOULDER) {
			side = RANDOM.nextBoolean() ? 1 : -1;
			restless = now + 12_000 + RANDOM.nextInt(10_000);
		} else {
			// On the head it is sitting up at these times, not in the middle of a roll.
			restless = now + (RANDOM.nextBoolean() ? 22_000 : 40_000);
		}
	}

	private static float hopped() {
		return Cosmetics.ease((Util.getMillis() - hoppedAt) / 1000F, 0F, HOP);
	}

	/** How much of it is at a place, from 0 to 1. */
	static float at(Place place) {
		float there = hopped();
		return (to == place ? there : 0F) + (from == place ? 1F - there : 0F);
	}

	/** Whether it is out in the world, or on its way there or back, and not on the player. */
	static boolean inWorld() {
		return to == Place.GROUND || from == Place.GROUND && hopping();
	}

	/** How high it is in the air: 0 while sitting somewhere, 1 in the middle of a hop. */
	static float air() {
		return Mth.sin(hopped() * (float) Math.PI);
	}

	static boolean hoppingBy(Place place) {
		return from == place || to == place;
	}

	/** Where it is or goes to, for {@link Looks}. */
	static String placeName() {
		return to.name();
	}

	/** Where it sits in the world and the way it faces, or null while it is with you. */
	static double @Nullable [] shownSpot() {
		return to == Place.GROUND ? new double[] {spot.x, spot.y, spot.z, facing} : null;
	}

	static int side() {
		return side;
	}

	static float facing() {
		return facing;
	}

	/** How much it is being petted, from 0 to 1. */
	static float petted() {
		long now = Util.getMillis();
		return Cosmetics.ease((now - pettedFrom) / 1000F, 0F, 0.25F) * (1F - Cosmetics.ease((now - pettedUntil) / 1000F, -0.3F, 0F));
	}

	/** Seconds since it came to where it is now. */
	static float since() {
		return (Util.getMillis() - hoppedAt) / 1000F;
	}

	/** Where it is out in the world, on its way between you and its seat. */
	static Vec3 position(Vec3 feet) {
		float seated = at(Place.GROUND);
		Place other = to == Place.GROUND ? from : to;
		// Through your own eyes it comes from below, or it would jump right through them.
		boolean yourself = Minecraft.getInstance().options.getCameraType().isFirstPerson();
		Vec3 you = feet.add(0, yourself ? 0.7 : other == Place.HEAD ? 1.9 : other == Place.SHOULDER ? 1.45 : 1.05, 0);
		return you.lerp(spot, seated).add(0, 0.45 * air(), 0);
	}

	/** Roughly where its head is, for hearts and sounds. */
	private static Vec3 where(LocalPlayer player) {
		if (to == Place.GROUND) {
			return spot.add(0, 0.55, 0);
		}
		if (Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			// Where you can see it yourself.
			return player.getEyePosition().add(player.getViewVector(1F).scale(1.3)).add(0, to == Place.ARMS ? -0.35 : 0.1, 0);
		}
		return player.position().add(0, to == Place.HEAD ? 2.3 : to == Place.SHOULDER ? 1.9 : 1.4, 0);
	}
}

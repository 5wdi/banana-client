package com.bananaos.client;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;

/** Where the cat is: it lives on your head, visits a shoulder now and then, and sits in your arms while you hold it. */
public final class CatLife {
	public enum Place {
		HEAD, SHOULDER, ARMS
	}

	/** Seconds a hop from one place to another takes. */
	private static final float HOP = 0.6F;
	private static final RandomSource RANDOM = RandomSource.create();

	private static Place from = Place.HEAD;
	private static Place to = Place.HEAD;
	private static boolean held;
	/** 1 for the left shoulder and -1 for the right one. */
	private static int side = 1;
	private static long hoppedAt = Util.getMillis() - 5000;
	/** When it wants to go somewhere else by itself. */
	private static long restless = Util.getMillis() + 22_000;

	private CatLife() {
	}

	public static boolean hasCat() {
		return Modules.BANANAS.isOn() || Modules.JAKES_CAT.isOn();
	}

	public static boolean isHeld() {
		return held;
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

	/** Starts the next hop when it is time for one. A hop is always finished first. */
	public static void tick() {
		if (!hasCat()) {
			held = false;
		}
		long now = Util.getMillis();
		if (now - hoppedAt < HOP * 1000) {
			return;
		}
		if (held != (to == Place.ARMS)) {
			hop(held ? Place.ARMS : Place.HEAD, now);
		} else if (!held && now >= restless) {
			hop(to == Place.HEAD ? Place.SHOULDER : Place.HEAD, now);
		}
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

	/** How high it is in the air: 0 while sitting somewhere, 1 in the middle of a hop. */
	static float air() {
		return Mth.sin(hopped() * (float) Math.PI);
	}

	static boolean hoppingBy(Place place) {
		return from == place || to == place;
	}

	static int side() {
		return side;
	}

	/** Seconds since it came to where it is now. */
	static float since() {
		return (Util.getMillis() - hoppedAt) / 1000F;
	}
}

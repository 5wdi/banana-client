package com.bananaos.client;

/** Looks closer while its key is held down. Scrolling goes further in or out. */
public final class Zoom {
	private static final float MOST = 40F;
	private static final Anim AMOUNT = new Anim(0);

	private static boolean held;
	/** Changed by scrolling, until the key is let go. */
	private static float scrolled = 1F;

	private Zoom() {
	}

	public static void hold(boolean down) {
		if (down != held) {
			held = down;
			scrolled = 1F;
		}
	}

	public static boolean active() {
		return held && Modules.ZOOM.isOn() && Compat.screen() == null;
	}

	/** How many times closer everything is right now. */
	private static float times() {
		// Goes by the logarithm, so it is just as quick close by as far away.
		float wanted = active() ? (float) Math.log(Math.max(1F, Math.min(MOST, Modules.ZOOM_TIMES.get() * scrolled))) : 0F;
		if (Modules.ZOOM_SMOOTH.chosen() == 0) {
			AMOUNT.jump(wanted);
			return (float) Math.exp(wanted);
		}
		return (float) Math.exp(AMOUNT.to(wanted, 55F));
	}

	public static float fov(float fov) {
		float times = times();
		return times <= 1F ? fov : (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) / times));
	}

	/** Slows the mouse down along with it, or aiming would be too jumpy. */
	public static double turn(double amount) {
		return amount / Math.exp(AMOUNT.get());
	}

	/** Returns whether the scrolling was for the zoom, and not for the hotbar. */
	public static boolean scroll(double amount) {
		if (!active()) {
			return false;
		}
		float normal = Modules.ZOOM_TIMES.get();
		scrolled = Math.max(1F / normal, Math.min(MOST / normal, scrolled * (float) Math.pow(1.25, Math.max(-3, Math.min(3, amount)))));
		return true;
	}
}

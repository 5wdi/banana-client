package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;

/** Where you see your own hands: their field of view and place, and out of sight while the cat is in your arms. */
public final class HandView {
	/** The game always draws hands with this field of view. */
	private static final double NORMAL = Math.tan(Math.toRadians(35));

	private HandView() {
	}

	/**
	 * Only the hands change, as a real field of view would also shrink the fire and water on the screen.
	 *
	 * @param side 1 for the right hand and -1 for the left one
	 * @param away how far they are out of sight, from 0 to 1
	 */
	public static void apply(PoseStack pose, int side, float away) {
		if (Modules.HAND_VIEW.isOn()) {
			float size = (float) (NORMAL / Math.tan(Math.toRadians(Modules.HAND_FOV.get()) / 2));
			// Things look smaller by exactly this much with a wider field of view.
			pose.scale(size, size, 1F);
			pose.translate(-side * Modules.HAND_IN.get() / 100F * 0.6F, Modules.HAND_UP.get() / 100F * 0.8F, 0F);
		}
		if (away > 0F) {
			pose.translate(0F, -1.1F * away, 0F);
		}
	}
}

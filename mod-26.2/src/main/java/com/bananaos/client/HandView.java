package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.joml.Matrix4f;

/** Where you see your own hands: their field of view and place, and out of sight while the cat is in your arms. */
public final class HandView {
	/** The game always draws hands with this field of view. */
	private static final double NORMAL = Math.tan(Math.toRadians(35));

	/** How far the hands are behind the way you look. */
	private static float right_;
	private static float up_;
	private static float oldRight;
	private static float oldUp;
	private static float lastYaw;
	private static float lastPitch;

	private HandView() {
	}

	static void tick(LocalPlayer player) {
		oldRight = right_;
		oldUp = up_;
		right_ = right_ * 0.72F + Mth.clamp(Mth.wrapDegrees(player.getYRot() - lastYaw) * -0.09F, -3F, 3F) * 0.5F;
		up_ = up_ * 0.72F + Mth.clamp((player.getXRot() - lastPitch) * 0.09F, -3F, 3F) * 0.5F;
		lastYaw = player.getYRot();
		lastPitch = player.getXRot();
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
		float tick = Cosmetics.partialTick();
		if (Modules.HAND_SWAY.isOn()) {
			float much = Modules.SWAY_MUCH.get() / 100F;
			float right = Mth.lerp(tick, oldRight, right_) * much;
			float up = Mth.lerp(tick, oldUp, up_) * much;
			pose.translate(right * 0.035F, up * 0.03F, 0F);
			pose.mulPose(new Matrix4f().rotateZ(right * -0.045F).rotateY(right * -0.03F).rotateX(up * 0.03F));
		}
		if (Modules.HAND_FLOAT.isOn()) {
			float time = Util.getMillis() % 1_000_000 / 1000F * (0.6F + 0.7F * Modules.FLOAT_FAST.chosen());
			pose.translate(0.012F * Mth.sin(time * 0.9F + side), 0.028F * Mth.sin(time * 1.4F + side * 0.8F), 0F);
			pose.mulPose(new Matrix4f().rotateZ(0.022F * Mth.sin(time * 1.1F + side)));
		}
		if (away > 0F) {
			pose.translate(0F, -1.1F * away, 0F);
		}
	}
}

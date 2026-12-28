package com.bananaos.client;

import com.bananaos.Ui;
import com.bananaos.screen.HudEditorScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Draws the modules over the game. Call between {@link Ui#begin} and {@link Ui#end}. */
public final class HudRenderer {
	public static final int YELLOW = 0xFFFFD23F;
	public static final int ORANGE = 0xFFFF9F1C;
	private static final float GAP = 6;
	private static final float EDGE = 8;

	/** A part where it is drawn right now. */
	public record Placed(Module.Hud hud, float x, float y, float w, float h) {
	}

	private HudRenderer() {
	}

	public static void draw() {
		Minecraft minecraft = Minecraft.getInstance();
		// The F3 screen needs the space.
		if (minecraft.player != null && !Compat.hudHidden() && !(Compat.screen() instanceof HudEditorScreen) && !minecraft.getDebugOverlay().showDebugScreen()) {
			draw(false, 70F, "");
		}
	}

	/**
	 * Moved parts sit where they were put; the rest line up from the top left corner.
	 *
	 * @param editing also shows parts that are empty right now
	 * @param glide how slowly parts move to their place
	 * @param held the part the player is dragging
	 */
	public static List<Placed> draw(boolean editing, float glide, String held) {
		List<Placed> result = new ArrayList<>();
		float x = EDGE;
		float y = EDGE;
		float column = 0;
		for (Module.Hud hud : Modules.HUDS) {
			boolean shown = hud.isOn() && hud.works() && (editing || hud.hasContent());
			boolean wasHidden = hud.visible.get() < 0.02F;
			float visible = hud.visible.to(shown ? 1F : 0F, 75F);
			if (visible < 0.02F) {
				if (!shown) {
					continue;
				}
			}
			float w = hud.width();
			float h = hud.height();
			if (shown) {
				float[] place = ClientSettings.PLACES.get(hud.id);
				float wantedX = x;
				float wantedY = y;
				if (place != null) {
					wantedX = place[0] * (Ui.width() - w);
					wantedY = place[1] * (Ui.height() - h);
				} else {
					if (y + h > Ui.height() - 110 && y > EDGE) {
						x += column + GAP;
						y = EDGE;
						column = 0;
						wantedX = x;
						wantedY = y;
					}
					y += h + GAP;
					column = Math.max(column, w);
				}
				if (wasHidden) {
					hud.x.jump(wantedX);
					hud.y.jump(wantedY);
				}
				hud.x.to(wantedX, glide);
				hud.y.to(wantedY, glide);
			}
			Placed placed = new Placed(hud, hud.x.get(), hud.y.get(), hud.smoothWidth(), h);
			float lifted = hud.lifted.spring(hud.id.equals(held) ? 1F : 0F);
			Ui.push(placed.x, placed.y);
			Ui.pushScale(placed.w / 2, h / 2, 0.88F + 0.12F * visible + 0.05F * lifted);
			Ui.opacity(visible);
			if (lifted > 0.01F) {
				Ui.glow(0, 0, placed.w, h, 9, 22, Ui.alpha(YELLOW, 0.45F * lifted));
			}
			hud.draw(placed.w);
			Ui.opacity(1F);
			Ui.pop();
			Ui.pop();
			if (shown) {
				result.add(placed);
			}
		}
		return result;
	}
}

package com.bananaos.client;

import com.bananaos.Ui;
import com.bananaos.screen.HudEditorScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Draws the modules over the game. Call between {@link Ui#begin} and {@link Ui#end}. */
public final class HudRenderer {
	/** The two colors of everything that stands out; another pair can be chosen in the settings. */
	public static int YELLOW = 0xFFFFD23F;
	public static int ORANGE = 0xFFFF9F1C;
	private static final float GAP = 6;
	private static final float EDGE = 8;

	/**
	 * A part where it is drawn right now.
	 *
	 * @param vanilla whether it is one of Minecraft's own
	 * @param empty whether there is nothing to see of it right now
	 * @param normalW how wide it is at its normal size
	 */
	public record Placed(String id, Component name, boolean vanilla, boolean empty, float x, float y, float w, float h, float normalW, float normalH) {
	}

	private HudRenderer() {
	}

	public static void draw() {
		Minecraft minecraft = Minecraft.getInstance();
		// The F3 screen needs the space.
		if (minecraft.player != null && !Compat.hudHidden() && !(Compat.screen() instanceof HudEditorScreen) && !minecraft.getDebugOverlay().showDebugScreen()) {
			Settings.color();
			Overlay.draw(minecraft.player);
			draw(false, 70F, "");
		}
	}

	/**
	 * Moved parts sit where they were put; the rest line up from the top left corner.
	 *
	 * @param editing also shows parts that are empty right now, and says where Minecraft's own are
	 * @param glide how slowly parts move to their place
	 * @param held the part the player is dragging
	 */
	public static List<Placed> draw(boolean editing, float glide, String held) {
		List<Placed> result = new ArrayList<>();
		if (editing) {
			for (VanillaHud part : VanillaHud.values()) {
				if (part.used()) {
					result.add(part.placed(glide));
				}
			}
		}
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
			float size = hud.size.to(ClientSettings.size(hud.id), editing ? glide : 70F);
			float w = hud.width() * ClientSettings.size(hud.id);
			float h = hud.height() * ClientSettings.size(hud.id);
			if (shown) {
				float[] place = ClientSettings.PLACES.getOrDefault(hud.id, hud.home());
				float wantedX = x;
				float wantedY = y;
				if (place != null) {
					wantedX = place[0] * (Ui.width() - w);
					wantedY = place[1] * (Ui.height() - h);
					if (hud == Modules.BANANA_HOTBAR) {
						wantedX = VanillaHud.roomForOffhand(wantedX, w / 182, Ui.width());
					}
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
			float drawnW = hud.smoothWidth();
			float drawnH = hud.height();
			float lifted = hud.lifted.spring(hud.id.equals(held) ? 1F : 0F);
			Ui.push(hud.x.get(), hud.y.get());
			Ui.pushScale(0, 0, size);
			Ui.pushScale(drawnW / 2, drawnH / 2, 0.88F + 0.12F * visible + 0.05F * lifted);
			Ui.opacity(visible);
			if (lifted > 0.01F) {
				Ui.glow(0, 0, drawnW, drawnH, 9, 22, Ui.alpha(YELLOW, 0.45F * lifted));
			}
			hud.draw(drawnW);
			Ui.opacity(1F);
			Ui.pop();
			Ui.pop();
			Ui.pop();
			Placed placed = new Placed(hud.id, hud.name, false, false, hud.x.get(), hud.y.get(), drawnW * size, drawnH * size, hud.width(), hud.height());
			if (shown) {
				result.add(placed);
			}
		}
		return result;
	}
}

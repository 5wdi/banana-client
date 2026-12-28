package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import com.bananaos.client.Anim;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.client.HudRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Moves the UI parts by dragging them over the game, either jumping into line (snap) or gliding freely (smooth). */
public class HudEditorScreen extends PcScreen {
	private static final int YELLOW = HudRenderer.YELLOW;
	private static final float EDGE = 8;
	private static final float GAP = 6;
	private static final float GRID = 32;
	/** How close a part has to be before it jumps into line. */
	private static final float REACH = 9;

	private final long openedAt = Util.getMillis();
	private List<HudRenderer.Placed> parts = new ArrayList<>();
	private String held = "";
	private float grabX;
	private float grabY;
	/** Where the held part lines up with something, or NaN. */
	private float lineX = Float.NaN;
	private float lineY = Float.NaN;
	private final Anim grid = new Anim(0);
	private final Anim choice = new Anim();
	private final Anim bar = new Anim(1);

	public HudEditorScreen() {
		super(BananaOs.text("client.edit"));
	}

	@Override
	protected void draw() {
		float w = Ui.width();
		float h = Ui.height();
		float opened = Ui.easeOut((Util.getMillis() - this.openedAt) / 220F);
		Ui.rect(0, 0, w + 1, h + 1, Ui.alpha(0, 0.42F * opened));
		this.drawGrid(w, h, this.grid.to(ClientSettings.snap ? opened : 0F, 90F));

		// Snapping is quick, smooth glides after the mouse.
		this.parts = HudRenderer.draw(true, ClientSettings.snap ? 26F : 105F, this.held);
		for (HudRenderer.Placed part : this.parts) {
			String id = "hud." + part.hud().id;
			this.draggable(id, part.x(), part.y(), part.w(), part.h(), (mouseX, mouseY) -> this.drag(part, mouseX, mouseY));
			boolean lit = this.held.equals(part.hud().id) || this.held.isEmpty() && this.isHovered(id);
			float strength = this.slide("edge." + id, lit ? 1F : 0F);
			float out = 3 + 2 * strength;
			Ui.stroke(part.x() - out, part.y() - out, part.w() + out * 2, part.h() + out * 2, 11, Ui.over(0xFF55555A, Ui.alpha(YELLOW, strength)) & 0xFFFFFF | (int) (0x70 + 0x8F * strength) << 24);
		}
		if (!this.held.isEmpty()) {
			if (!Float.isNaN(this.lineX)) {
				Ui.glow(this.lineX, 0, 1, h, 0, 5, Ui.alpha(YELLOW, 0.35F));
				Ui.rect(this.lineX, 0, 1.5F, h, YELLOW);
			}
			if (!Float.isNaN(this.lineY)) {
				Ui.glow(0, this.lineY, w, 1, 0, 5, Ui.alpha(YELLOW, 0.35F));
				Ui.rect(0, this.lineY, w, 1.5F, YELLOW);
			}
		}
		this.drawBar(w, h, opened);
	}

	private void drawGrid(float w, float h, float strength) {
		if (strength < 0.02F) {
			return;
		}
		for (float x = w / 2 % GRID; x < w; x += GRID) {
			Ui.rect(x, 0, 1, h, Ui.alpha(0xFFFFFF, (Math.abs(x - w / 2) < 1 ? 0.3F : 0.055F) * strength));
		}
		for (float y = h / 2 % GRID; y < h; y += GRID) {
			Ui.rect(0, y, w, 1, Ui.alpha(0xFFFFFF, (Math.abs(y - h / 2) < 1 ? 0.3F : 0.055F) * strength));
		}
	}

	// --- the bar with the choices ---

	private void drawBar(float w, float h, float opened) {
		Component hint = BananaOs.text(this.parts.isEmpty() ? "client.edit.empty" : ClientSettings.snap ? "client.edit.snap.hint" : "client.edit.smooth.hint");
		Component snap = BananaOs.text("client.edit.snap");
		Component smooth = BananaOs.text("client.edit.smooth");
		Component reset = BananaOs.text("client.edit.reset");
		Component done = BananaOs.text("client.edit.done");
		float half = Math.max(Ui.textWidth(Ui.Type.STRONG, snap), Ui.textWidth(Ui.Type.STRONG, smooth)) + 28;
		float resetW = Ui.textWidth(Ui.Type.STRONG, reset) + 28;
		float doneW = Ui.textWidth(Ui.Type.STRONG, done) + 36;
		float barW = 12 + half * 2 + 6 + 12 + resetW + 8 + doneW + 12;
		float x = (w - barW) / 2;
		float y = h / 2 - 46 + (1F - opened) * 24;
		// Out of the way while something is moved.
		float shown = this.bar.to(this.held.isEmpty() ? 1F : 0.12F, 70F) * opened;
		if (this.held.isEmpty()) {
			this.solid(x, y, barW, 92);
		}
		Ui.opacity(shown);
		Ui.glow(x, y + 6, barW, 92, 16, 26, 0x80000000);
		Ui.glow(x, y, barW, 92, 16, 30, Ui.alpha(YELLOW, 0.12F));
		Ui.card(x, y, barW, 92, 16, 0xF2111114, Ui.alpha(YELLOW, 0.35F));
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, hint, barW - 24), w / 2, y + 20, 0xFFB9B9BF);

		float left = x + 12;
		float top = y + 40;
		Ui.round(left, top, half * 2 + 6, 40, 12, 0xFF1F1F24);
		float side = this.choice.spring(ClientSettings.snap ? 0F : 1F);
		Ui.glow(left + 3 + half * side, top + 3, half, 34, 10, 9, Ui.alpha(YELLOW, 0.25F));
		Ui.gradient(left + 3 + half * side, top + 3, half, 34, 10, YELLOW, HudRenderer.ORANGE);
		this.choose("edit.snap", snap, left + 3, top + 3, half, 1F - Math.min(1F, Math.max(0F, side)), true);
		this.choose("edit.smooth", smooth, left + 3 + half, top + 3, half, Math.min(1F, Math.max(0F, side)), false);

		float buttonX = left + half * 2 + 6 + 12;
		float glow = this.press("edit.reset", reset, buttonX, top + 2, resetW, () -> {
			ClientSettings.PLACES.clear();
			ClientSettings.save();
		});
		Ui.round(buttonX, top + 2, resetW, 36, 10, Ui.alpha(0xFFFFFF, 0.1F + 0.1F * glow));
		Ui.centered(Ui.Type.STRONG, reset, buttonX + resetW / 2, top + 20, Ui.WHITE);
		buttonX += resetW + 8;
		glow = this.press("edit.done", done, buttonX, top + 2, doneW, this::onClose);
		Ui.glow(buttonX, top + 2, doneW, 36, 10, 11, Ui.alpha(YELLOW, 0.3F * glow));
		Ui.gradient(buttonX, top + 2, doneW, 36, 10, YELLOW, HudRenderer.ORANGE);
		Ui.centered(Ui.Type.STRONG, done, buttonX + doneW / 2, top + 20, 0xFF2B2410);
		Ui.opacity(1F);
	}

	private float press(String id, Component name, float x, float y, float w, Runnable click) {
		return this.held.isEmpty() ? this.button(id, name, x, y, w, 36, click) : 0F;
	}

	private void choose(String id, Component name, float x, float y, float w, float chosen, boolean snap) {
		float glow = this.press(id, name, x, y, w, () -> {
			ClientSettings.snap = snap;
			ClientSettings.save();
		});
		Ui.centered(Ui.Type.STRONG, name, x + w / 2, y + 17, Ui.over(Ui.over(0xFF8E8E95, Ui.alpha(0xFFFFFF, glow)), Ui.alpha(0x2B2410, chosen)));
	}

	// --- dragging ---

	private void drag(HudRenderer.Placed part, float mouseX, float mouseY) {
		if (!this.held.equals(part.hud().id)) {
			this.held = part.hud().id;
			this.grabX = mouseX - part.x();
			this.grabY = mouseY - part.y();
		}
		float x = mouseX - this.grabX;
		float y = mouseY - this.grabY;
		this.lineX = Float.NaN;
		this.lineY = Float.NaN;
		if (ClientSettings.snap) {
			x = this.snap(x, part.hud().width(), Ui.width(), true);
			y = this.snap(y, part.hud().height(), Ui.height(), false);
		}
		ClientSettings.PLACES.put(this.held, new float[] {share(x, Ui.width() - part.hud().width()), share(y, Ui.height() - part.hud().height())});
	}

	/** Lines the held part up with the screen, with another part, or else with the grid. */
	private float snap(float at, float size, float space, boolean across) {
		float best = Float.NaN;
		float line = Float.NaN;
		float distance = REACH;
		List<float[]> spots = new ArrayList<>();
		// Where the part would be, and where to show the line.
		spots.add(new float[] {EDGE, EDGE});
		spots.add(new float[] {space - EDGE - size, space - EDGE});
		spots.add(new float[] {(space - size) / 2, space / 2});
		for (HudRenderer.Placed other : this.parts) {
			if (!other.hud().id.equals(this.held)) {
				float from = across ? other.x() : other.y();
				float to = from + (across ? other.w() : other.h());
				spots.add(new float[] {from, from});
				spots.add(new float[] {to - size, to});
				spots.add(new float[] {to + GAP, to + GAP});
				spots.add(new float[] {from - GAP - size, from - GAP});
			}
		}
		for (float[] spot : spots) {
			if (Math.abs(spot[0] - at) < distance) {
				distance = Math.abs(spot[0] - at);
				best = spot[0];
				line = spot[1];
			}
		}
		if (Float.isNaN(best)) {
			float start = space / 2 % (GRID / 4);
			return start + Math.round((at - start) / (GRID / 4)) * (GRID / 4);
		}
		if (across) {
			this.lineX = line;
		} else {
			this.lineY = line;
		}
		return best;
	}

	private static float share(float position, float space) {
		return space <= 0 ? 0 : Math.max(0, Math.min(1, position / space));
	}

	@Override
	protected void dragFinished() {
		this.held = "";
		ClientSettings.save();
	}

	@Override
	public void removed() {
		ClientSettings.flush();
	}

	/** Leads back to the menu. */
	@Override
	public void onClose() {
		Compat.open(new BananaClientScreen());
	}

	@Override
	protected boolean onKey(KeyEvent event) {
		if (event.isEscape() || event.key() == InputConstants.KEY_RSHIFT) {
			this.onClose();
			return true;
		}
		return false;
	}
}

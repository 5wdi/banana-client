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
import org.jspecify.annotations.Nullable;

/** Moves and resizes the UI parts and Minecraft's own HUD over the game, either jumping into line (snap) or gliding freely (smooth). */
public class HudEditorScreen extends PcScreen {
	private static final float EDGE = 8;
	private static final float GAP = 6;
	private static final float GRID = 32;
	/** How close a part has to be before it jumps into line. */
	private static final float REACH = 9;
	/** How far the mouse has to go before a part comes along, so a click alone changes nothing. */
	private static final float START = 3;
	private static final float SIZE_STEP = 0.05F;
	private static final float HANDLE = 22;
	private static final float BAR_HEIGHT = 92;

	/** A part that is being resized, as it was when that started. {@code sideX} and {@code sideY} say which way its handle lies from the point that stays. */
	private record Resize(String id, float size, int sideX, int sideY, float fixedX, float fixedY, float handleX, float handleY, float grabX, float grabY, boolean stacked) {
	}

	private final long openedAt = Util.getMillis();
	private List<HudRenderer.Placed> parts = new ArrayList<>();
	private String held = "";
	private boolean moving;
	private float startX;
	private float startY;
	private float grabX;
	private float grabY;
	@Nullable
	private Resize resize;
	/** The part whose size changed last, and when; it shows the size for a moment. */
	private String sized = "";
	private long sizedAt;
	/** Where the held part lines up with something, or NaN. */
	private float lineX = Float.NaN;
	private float lineY = Float.NaN;
	private final Anim grid = new Anim(0);
	private final Anim choice = new Anim();
	private final Anim bar = new Anim(1);
	private final Anim barY = new Anim();
	private boolean barPlaced;
	private boolean barUp;

	public HudEditorScreen() {
		super(BananaOs.text("client.edit"));
	}

	private boolean busy() {
		return !this.held.isEmpty() || this.resize != null;
	}

	@Override
	protected void draw() {
		float w = Ui.width();
		float h = Ui.height();
		float opened = Ui.easeOut((Util.getMillis() - this.openedAt) / 220F);
		Ui.rect(0, 0, w + 1, h + 1, Ui.alpha(0, 0.42F * opened));
		this.drawGrid(w, h, this.grid.to(ClientSettings.snap ? opened : 0F, 90F));

		// Snapping is quick, smooth glides after the mouse.
		this.parts = HudRenderer.draw(true, ClientSettings.snap ? 26F : 105F, this.moving ? this.held : "");
		HudRenderer.Placed lit = null;
		for (HudRenderer.Placed part : this.parts) {
			this.draggable("hud." + part.id(), part.x(), part.y(), part.w(), part.h(), (mouseX, mouseY) -> this.drag(part, mouseX, mouseY));
			boolean chosen = this.isLit(part);
			if (chosen) {
				lit = part;
			}
			this.drawOutline(part, this.slide("edge." + part.id(), chosen ? 1F : 0F));
		}
		if (this.moving) {
			if (!Float.isNaN(this.lineX)) {
				Ui.glow(this.lineX, 0, 1, h, 0, 5, Ui.alpha(HudRenderer.YELLOW, 0.35F));
				Ui.rect(this.lineX, 0, 1.5F, h, HudRenderer.YELLOW);
			}
			if (!Float.isNaN(this.lineY)) {
				Ui.glow(0, this.lineY, w, 1, 0, 5, Ui.alpha(HudRenderer.YELLOW, 0.35F));
				Ui.rect(0, this.lineY, w, 1.5F, HudRenderer.YELLOW);
			}
		}
		if (lit != null) {
			// Last, so no other part lies over them.
			this.drawHandle(lit, w, h);
			this.drawName(lit, w);
		}
		this.drawBar(w, h, opened);
	}

	private boolean isLit(HudRenderer.Placed part) {
		if (this.resize != null) {
			return this.resize.id.equals(part.id());
		}
		return this.held.isEmpty() ? this.isPointedAt(part) : this.held.equals(part.id());
	}

	private boolean isPointedAt(HudRenderer.Placed part) {
		return this.isHovered("hud." + part.id()) || this.isHovered("size." + part.id());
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

	/** Minecraft's own parts have a fainter outline until they are pointed at, and say what they are while there is nothing to see. */
	private void drawOutline(HudRenderer.Placed part, float strength) {
		float out = (part.vanilla() ? 1 : 3) + 2 * strength;
		float radius = part.vanilla() ? 6 : 11;
		float quiet = part.vanilla() ? part.empty() ? 0.22F : 0.3F : 0.44F;
		int color = Ui.alpha(Ui.over(0xFF55555A, Ui.alpha(HudRenderer.YELLOW, strength)), quiet + (1F - quiet) * strength);
		if (part.empty()) {
			Ui.round(part.x() - out, part.y() - out, part.w() + out * 2, part.h() + out * 2, radius, Ui.alpha(0x111114, 0.25F + 0.3F * strength));
		}
		Ui.stroke(part.x() - out, part.y() - out, part.w() + out * 2, part.h() + out * 2, radius, color);
		if (part.empty()) {
			Ui.centered(Ui.Type.CAPTION, part.name(), part.x() + part.w() / 2, part.y() + part.h() / 2, Ui.over(0xFF8E8E95, Ui.alpha(HudRenderer.YELLOW, strength)));
		}
	}

	private void drawHandle(HudRenderer.Placed part, float w, float h) {
		int sideX = side(part.x(), part.w(), w);
		int sideY = side(part.y(), part.h(), h);
		float x = sideX < 0 ? part.x() - 4 : part.x() + part.w() + 4;
		float y = sideY < 0 ? part.y() - 4 : part.y() + part.h() + 4;
		this.draggable("size." + part.id(), x - HANDLE / 2, y - HANDLE / 2, HANDLE, HANDLE, (mouseX, mouseY) -> this.resize(part, mouseX, mouseY));
		float strong = this.slide("handle", this.resize != null || this.isHovered("size." + part.id()) ? 1F : 0F);
		float dot = 6 + 2 * strong;
		Ui.glow(x - dot, y - dot, dot * 2, dot * 2, dot, 8, Ui.alpha(HudRenderer.YELLOW, 0.3F + 0.3F * strong));
		Ui.round(x - dot, y - dot, dot * 2, dot * 2, dot, 0xFF2B2410);
		Ui.gradient(x - dot + 2, y - dot + 2, dot * 2 - 4, dot * 2 - 4, dot - 2, HudRenderer.YELLOW, HudRenderer.ORANGE);
	}

	/** What the part is called, above or below it, and its size while that changes. */
	private void drawName(HudRenderer.Placed part, float w) {
		boolean sizing = this.resize != null || this.sized.equals(part.id()) && Util.getMillis() - this.sizedAt < 900;
		if (part.empty() && !sizing) {
			return;
		}
		Component text = part.name();
		if (sizing) {
			text = Component.literal(part.name().getString() + "  " + Math.round(ClientSettings.size(part.id()) * 100) + "%");
		}
		float width = Ui.textWidth(Ui.Type.CAPTION, text) + 18;
		float x = Math.max(4, Math.min(w - width - 4, part.x() + part.w() / 2 - width / 2));
		float y = part.y() - 34;
		if (y < 4) {
			y = part.y() + part.h() + 12;
		}
		Ui.card(x, y, width, 22, 8, 0xF2111114, Ui.alpha(HudRenderer.YELLOW, 0.45F));
		Ui.centered(Ui.Type.CAPTION, text, x + width / 2, y + 11, Ui.WHITE);
	}

	// --- the bar with the choices ---

	private void drawBar(float w, float h, float opened) {
		Component snapHint = BananaOs.text("client.edit.snap.hint");
		Component smoothHint = BananaOs.text("client.edit.smooth.hint");
		Component snap = BananaOs.text("client.edit.snap");
		Component smooth = BananaOs.text("client.edit.smooth");
		Component reset = BananaOs.text("client.edit.reset");
		Component done = BananaOs.text("client.edit.done");
		float half = Math.max(Ui.textWidth(Ui.Type.STRONG, snap), Ui.textWidth(Ui.Type.STRONG, smooth)) + 28;
		float resetW = Ui.textWidth(Ui.Type.STRONG, reset) + 28;
		float doneW = Ui.textWidth(Ui.Type.STRONG, done) + 36;
		float buttonsW = half * 2 + 6 + 12 + resetW + 8 + doneW;
		// As wide as the longer hint, so it stays the same when the choice changes.
		float hintW = Math.max(Ui.textWidth(Ui.Type.CAPTION, snapHint), Ui.textWidth(Ui.Type.CAPTION, smoothHint));
		float barW = Math.max(buttonsW, Math.min(hintW, w - 48)) + 24;
		float x = (w - barW) / 2;
		// Between the titles in the middle and the hotbar, or higher up when a part would be stuck behind it there.
		float low = Math.min(h * 0.6F, h - BAR_HEIGHT - 8);
		float high = h * 0.2F;
		if (!this.busy()) {
			this.barUp = this.behind(x, low, barW) > this.behind(x, high, barW);
		}
		float wantedY = this.barUp ? high : low;
		if (!this.barPlaced) {
			this.barPlaced = true;
			this.barY.jump(wantedY);
		}
		float y = this.barY.to(wantedY, 90F) + (1F - opened) * 24;
		// Out of the way while something is moved.
		float shown = this.bar.to(this.busy() ? 0.12F : 1F, 70F) * opened;
		if (!this.busy()) {
			this.solid(x, y, barW, BAR_HEIGHT);
		}
		Ui.opacity(shown);
		Ui.glow(x, y + 6, barW, BAR_HEIGHT, 16, 26, 0x80000000);
		Ui.glow(x, y, barW, BAR_HEIGHT, 16, 30, Ui.alpha(HudRenderer.YELLOW, 0.12F));
		Ui.card(x, y, barW, BAR_HEIGHT, 16, 0xF2111114, Ui.alpha(HudRenderer.YELLOW, 0.35F));
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, ClientSettings.snap ? snapHint : smoothHint, barW - 20), w / 2, y + 20, 0xFFB9B9BF);

		float left = (w - buttonsW) / 2;
		float top = y + 40;
		Ui.round(left, top, half * 2 + 6, 40, 12, 0xFF1F1F24);
		float side = this.choice.spring(ClientSettings.snap ? 0F : 1F);
		Ui.glow(left + 3 + half * side, top + 3, half, 34, 10, 9, Ui.alpha(HudRenderer.YELLOW, 0.25F));
		Ui.gradient(left + 3 + half * side, top + 3, half, 34, 10, HudRenderer.YELLOW, HudRenderer.ORANGE);
		this.choose("edit.snap", snap, left + 3, top + 3, half, 1F - Math.min(1F, Math.max(0F, side)), true);
		this.choose("edit.smooth", smooth, left + 3 + half, top + 3, half, Math.min(1F, Math.max(0F, side)), false);

		float buttonX = left + half * 2 + 6 + 12;
		float glow = this.press("edit.reset", reset, buttonX, top + 2, resetW, () -> {
			ClientSettings.PLACES.clear();
			ClientSettings.SIZES.clear();
			ClientSettings.save();
		});
		Ui.round(buttonX, top + 2, resetW, 36, 10, Ui.alpha(0xFFFFFF, 0.1F + 0.1F * glow));
		Ui.centered(Ui.Type.STRONG, reset, buttonX + resetW / 2, top + 20, Ui.WHITE);
		buttonX += resetW + 8;
		glow = this.press("edit.done", done, buttonX, top + 2, doneW, this::onClose);
		Ui.glow(buttonX, top + 2, doneW, 36, 10, 11, Ui.alpha(HudRenderer.YELLOW, 0.3F * glow));
		Ui.gradient(buttonX, top + 2, doneW, 36, 10, HudRenderer.YELLOW, HudRenderer.ORANGE);
		Ui.centered(Ui.Type.STRONG, done, buttonX + doneW / 2, top + 20, 0xFF2B2410);
		Ui.opacity(1F);
	}

	/** How many parts are mostly covered by the bar when it is there. */
	private int behind(float x, float y, float w) {
		int covered = 0;
		for (HudRenderer.Placed part : this.parts) {
			float across = Math.min(x + w, part.x() + part.w()) - Math.max(x, part.x());
			float down = Math.min(y + BAR_HEIGHT, part.y() + part.h()) - Math.max(y, part.y());
			if (across > part.w() * 0.6F && down > part.h() * 0.6F) {
				covered++;
			}
		}
		return covered;
	}

	private float press(String id, Component name, float x, float y, float w, Runnable click) {
		return this.busy() ? 0F : this.button(id, name, x, y, w, 36, click);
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
		if (!this.held.equals(part.id())) {
			this.held = part.id();
			this.moving = false;
			this.startX = mouseX;
			this.startY = mouseY;
			this.grabX = mouseX - part.x();
			this.grabY = mouseY - part.y();
		}
		if (!this.moving && Math.hypot(mouseX - this.startX, mouseY - this.startY) < START) {
			return;
		}
		this.moving = true;
		float w = part.normalW() * ClientSettings.size(part.id());
		float h = part.normalH() * ClientSettings.size(part.id());
		float x = mouseX - this.grabX;
		float y = mouseY - this.grabY;
		this.lineX = Float.NaN;
		this.lineY = Float.NaN;
		if (ClientSettings.snap) {
			x = this.snap(x, w, Ui.width(), true);
			y = this.snap(y, h, Ui.height(), false);
		}
		put(part.id(), x, y, w, h);
	}

	private static void put(String id, float x, float y, float w, float h) {
		ClientSettings.PLACES.put(id, new float[] {share(x, Ui.width() - w), share(y, Ui.height() - h)});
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
			if (!other.id().equals(this.held) && !(other.vanilla() && other.empty())) {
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

	// --- resizing ---

	/** Which way the middle of the screen lies: 1 for right or down, -1 for left or up, and 0 for a part that is in the middle itself. */
	private static int side(float from, float size, float space) {
		float away = from + size / 2 - space / 2;
		return Math.abs(away) < 3 ? 0 : away < 0 ? 1 : -1;
	}

	/** Where a part ends up once it has stopped gliding: x, y, width and height. */
	private static float[] settled(HudRenderer.Placed part) {
		float w = part.normalW() * ClientSettings.size(part.id());
		float h = part.normalH() * ClientSettings.size(part.id());
		float[] place = ClientSettings.PLACES.get(part.id());
		return place == null ? new float[] {part.x(), part.y(), w, h} : new float[] {place[0] * (Ui.width() - w), place[1] * (Ui.height() - h), w, h};
	}

	/** Parts that line up from the top left corner by themselves can stay in that line, whatever their size. */
	private static boolean stacked(HudRenderer.Placed part, int sideX, int sideY) {
		return !part.vanilla() && !ClientSettings.PLACES.containsKey(part.id()) && sideX == 1 && sideY == 1;
	}

	/** Pulls the handle; the opposite corner stays where it is. */
	private void resize(HudRenderer.Placed part, float mouseX, float mouseY) {
		if (this.resize == null) {
			float[] at = settled(part);
			int sideX = side(at[0], at[2], Ui.width());
			int sideY = side(at[1], at[3], Ui.height());
			float fixedX = at[0] + at[2] * (sideX == 1 ? 0F : sideX == 0 ? 0.5F : 1F);
			float fixedY = at[1] + at[3] * (sideY == 1 ? 0F : sideY == 0 ? 0.5F : 1F);
			float handleX = sideX < 0 ? at[0] : at[0] + at[2];
			float handleY = sideY < 0 ? at[1] : at[1] + at[3];
			this.resize = new Resize(part.id(), ClientSettings.size(part.id()), sideX, sideY, fixedX, fixedY, handleX, handleY, mouseX - handleX, mouseY - handleY, stacked(part, sideX, sideY));
			return;
		}
		Resize from = this.resize;
		float wasX = from.handleX - from.fixedX;
		float wasY = from.handleY - from.fixedY;
		float nowX = mouseX - from.grabX - from.fixedX;
		float nowY = mouseY - from.grabY - from.fixedY;
		float times = (wasX * nowX + wasY * nowY) / Math.max(1F, wasX * wasX + wasY * wasY);
		this.size(part, from.size * times);
		if (!from.stacked) {
			float w = part.normalW() * ClientSettings.size(part.id());
			float h = part.normalH() * ClientSettings.size(part.id());
			float x = from.fixedX - w * (from.sideX == 1 ? 0F : from.sideX == 0 ? 0.5F : 1F);
			float y = from.fixedY - h * (from.sideY == 1 ? 0F : from.sideY == 0 ? 0.5F : 1F);
			put(part.id(), x, y, w, h);
		}
	}

	private void size(HudRenderer.Placed part, float size) {
		if (ClientSettings.snap) {
			size = Math.round(size / SIZE_STEP) * SIZE_STEP;
		}
		size = Math.max(ClientSettings.SMALLEST, Math.min(ClientSettings.BIGGEST, size));
		if (Math.abs(size - 1F) < 0.005F) {
			ClientSettings.SIZES.remove(part.id());
		} else {
			ClientSettings.SIZES.put(part.id(), size);
		}
		this.sized = part.id();
		this.sizedAt = Util.getMillis();
	}

	/** Scrolling over a part makes it bigger or smaller around its own middle. */
	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (this.busy() || vertical == 0) {
			return true;
		}
		for (int i = this.parts.size() - 1; i >= 0; i--) {
			HudRenderer.Placed part = this.parts.get(i);
			if (!this.isPointedAt(part)) {
				continue;
			}
			float[] at = settled(part);
			boolean stacked = stacked(part, side(at[0], at[2], Ui.width()), side(at[1], at[3], Ui.height()));
			float steps = Math.max(-3F, Math.min(3F, (float) vertical));
			if (ClientSettings.snap) {
				// At least one whole step, or a slow wheel would do nothing.
				steps = Math.signum(steps) * Math.max(1, Math.round(Math.abs(steps)));
			}
			this.size(part, ClientSettings.size(part.id()) + steps * SIZE_STEP);
			if (!stacked) {
				float w = part.normalW() * ClientSettings.size(part.id());
				float h = part.normalH() * ClientSettings.size(part.id());
				put(part.id(), at[0] + (at[2] - w) / 2, at[1] + (at[3] - h) / 2, w, h);
			}
			ClientSettings.save();
			break;
		}
		return true;
	}

	/** Puts one part back to how it was. */
	@Override
	protected void clickedRight(String id) {
		if (this.busy() || !id.startsWith("hud.") && !id.startsWith("size.")) {
			return;
		}
		String part = id.substring(id.indexOf('.') + 1);
		ClientSettings.PLACES.remove(part);
		ClientSettings.SIZES.remove(part);
		ClientSettings.save();
	}

	@Override
	protected void dragFinished() {
		this.held = "";
		this.moving = false;
		this.resize = null;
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

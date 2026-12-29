package com.bananaos.screen;

import com.bananaos.Ui;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Base for the Banana OS screens. They are redrawn from scratch each frame, and while drawing they report which areas
 * can be clicked. Clicks, keyboard focus and hover effects all work from the areas reported by the last frame.
 */
public abstract class PcScreen extends Screen {
	/** Called with the mouse position while the button is held down on an area. */
	public interface Drag {
		void move(float x, float y);
	}

	private record Area(String id, Component name, float x, float y, float w, float h, @Nullable Runnable click, @Nullable Drag drag) {
		boolean contains(float px, float py) {
			return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
		}
	}

	private List<Area> areas = new ArrayList<>();
	private List<Area> lastAreas = new ArrayList<>();
	private final Map<String, Float> glows = new HashMap<>();
	@Nullable
	private Area dragging;
	private String hovered = "";
	private String focused = "";
	private long lastFrame = Util.getNanos();
	/** Length of the last frame in milliseconds. */
	protected float frameTime;
	@Nullable
	private Area clipArea;

	protected float mouseX;
	protected float mouseY;

	protected PcScreen() {
		this(Component.literal("Banana OS"));
	}

	protected PcScreen(Component title) {
		super(title);
	}

	protected abstract void draw();

	/** A click that hit nothing. */
	protected void clickedNothing(int button) {
	}

	/** A right click on an area that has a name. */
	protected void clickedRight(String id) {
	}

	/** A key not used for moving between or pressing buttons. */
	protected boolean onKey(KeyEvent event) {
		return false;
	}

	@Override
	public final void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		// draw() covers the whole screen.
	}

	@Override
	public final void extractRenderState(GuiGraphicsExtractor graphics, int guiMouseX, int guiMouseY, float partialTick) {
		long now = Util.getNanos();
		this.frameTime = Math.min(100F, (now - this.lastFrame) / 1_000_000F);
		this.lastFrame = now;
		Ui.begin(graphics);
		this.locateMouse(this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow()), this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow()));
		Area top = topmost(this.lastAreas, this.mouseX, this.mouseY);
		this.hovered = top == null ? "" : top.id;
		this.areas = new ArrayList<>();
		this.clipArea = null;
		this.draw();
		this.lastAreas = this.areas;
		Ui.end();
	}

	private void locateMouse(double guiX, double guiY) {
		float factor = Math.max(1, this.minecraft.getWindow().getGuiScale()) / Ui.scale();
		this.mouseX = (float) guiX * factor;
		this.mouseY = (float) guiY * factor;
	}

	@Nullable
	private static Area topmost(List<Area> areas, float x, float y) {
		for (int i = areas.size() - 1; i >= 0; i--) {
			if (areas.get(i).contains(x, y)) {
				return areas.get(i);
			}
		}
		return null;
	}

	// --- reporting areas while drawing ---

	private void add(String id, Component name, float x, float y, float w, float h, @Nullable Runnable click, @Nullable Drag drag) {
		if (this.clipArea != null) {
			float bottom = Math.min(y + h, this.clipArea.y + this.clipArea.h);
			y = Math.max(y, this.clipArea.y);
			h = bottom - y;
			if (h <= 0) {
				return;
			}
		}
		this.areas.add(new Area(id, name, x, y, w, h, click, drag));
	}

	/** Makes an area clickable and returns how strongly to light it up, from 0 to 1. */
	protected float button(String id, Component name, float x, float y, float w, float h, @Nullable Runnable click) {
		this.add(id, name, x, y, w, h, click, null);
		boolean lit = click != null && (this.hovered.equals(id) || this.focused.equals(id));
		float glow = this.glows.getOrDefault(id, 0F);
		glow += ((lit ? 1F : 0F) - glow) * Ui.approach(this.frameTime, 50F);
		this.glows.put(id, glow);
		if (this.focused.equals(id)) {
			Ui.stroke(x - 2, y - 2, w + 4, h + 4, 6, Ui.WHITE);
		}
		return glow;
	}

	/** Moves smoothly towards the wanted value; starts out there when first used. */
	protected float slide(String id, float wanted) {
		float value = this.glows.getOrDefault(id, wanted);
		value += (wanted - value) * Ui.approach(this.frameTime, 45F);
		if (Math.abs(wanted - value) < 0.004F) {
			value = wanted;
		}
		this.glows.put(id, value);
		return value;
	}

	/** Stops clicks from reaching what lies underneath. */
	protected void solid(float x, float y, float w, float h) {
		this.add("", Component.empty(), x, y, w, h, null, null);
	}

	protected void draggable(String id, float x, float y, float w, float h, Drag drag) {
		this.add(id, Component.empty(), x, y, w, h, null, drag);
	}

	protected boolean isHovered(String id) {
		return this.hovered.equals(id);
	}

	/** Limits clickable areas to a scrolling region, matching {@link Ui#clip}. */
	protected void clipAreas(float x, float y, float w, float h) {
		this.clipArea = new Area("", Component.empty(), x, y, w, h, null, null);
	}

	protected void unclipAreas() {
		this.clipArea = null;
	}

	// --- controls ---

	/** Square or wide button that is only visible while pointed at or selected. */
	protected void subtle(String id, Component name, float x, float y, float w, float h, boolean selected, @Nullable Runnable click) {
		float glow = Math.max(this.button(id, name, x, y, w, h, click), selected ? 0.8F : 0F);
		if (glow > 0.02F) {
			Ui.round(x, y, w, h, 4, Ui.alpha(0xFFFFFF, 0.085F * glow));
			Ui.stroke(x, y, w, h, 4, Ui.alpha(0xFFFFFF, 0.06F * glow));
		}
	}

	protected void symbolButton(String id, Component name, String symbol, float x, float y, float w, float h, float size, Runnable click) {
		this.subtle(id, name, x, y, w, h, false, click);
		Ui.symbol(symbol, x + (w - size) / 2, y + (h - size) / 2, size, Ui.WHITE);
	}

	/** Windows 11 slider; {@code value} runs from 0 to 1. */
	protected void slider(String id, Component name, float x, float centerY, float w, float value, java.util.function.DoubleConsumer change) {
		this.add(id, name, x - 10, centerY - 14, w + 20, 28, null, (mx, my) -> change.accept(Math.max(0, Math.min(1, (mx - x) / w))));
		boolean active = this.hovered.equals(id) || this.dragging != null && this.dragging.id.equals(id);
		float glow = this.glows.getOrDefault(id, 0F);
		glow += ((active ? 1F : 0F) - glow) * Ui.approach(this.frameTime, 50F);
		this.glows.put(id, glow);
		float knob = x + w * value;
		Ui.round(x, centerY - 2, w, 4, 2, 0xFF9E9E9E);
		Ui.round(x, centerY - 2, Math.max(4, w * value), 4, 2, Ui.ACCENT);
		Ui.round(knob - 10, centerY - 10, 20, 20, 10, 0xFF454545);
		float dot = 5F + 2F * glow;
		Ui.round(knob - dot, centerY - dot, dot * 2, dot * 2, dot, Ui.ACCENT);
	}

	/** Windows 11 on/off switch, 40 by 20. */
	protected void drawSwitch(float x, float y, boolean on, float glow) {
		if (on) {
			Ui.round(x, y, 40, 20, 10, Ui.ACCENT);
		} else {
			Ui.round(x, y, 40, 20, 10, 0xFF272727);
			Ui.stroke(x, y, 40, 20, 10, 0xFF9E9E9E);
		}
		float dot = 6F + glow;
		float center = on ? x + 30 : x + 10;
		Ui.round(center - dot, y + 10 - dot, dot * 2, dot * 2, dot, on ? Ui.ON_ACCENT : 0xFFCFCFCF);
	}

	// --- input ---

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		this.locateMouse(event.x(), event.y());
		this.focused = "";
		Area area = topmost(this.lastAreas, this.mouseX, this.mouseY);
		if (area == null) {
			this.clickedNothing(event.button());
		} else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			if (!area.id.isEmpty()) {
				this.clickedRight(area.id);
			}
		} else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			if (area.drag != null) {
				this.dragging = area;
				area.drag.move(this.mouseX, this.mouseY);
			} else if (area.click != null) {
				area.click.run();
			}
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (this.dragging == null) {
			return false;
		}
		this.locateMouse(event.x(), event.y());
		this.dragging.drag.move(this.mouseX, this.mouseY);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.dragging != null) {
			this.dragging = null;
			this.dragFinished();
			return true;
		}
		return false;
	}

	protected void dragFinished() {
	}

	@Override
	public final boolean keyPressed(KeyEvent event) {
		if (event.isCycleFocus()) {
			this.moveFocus(event.hasShiftDown() ? -1 : 1);
			return true;
		}
		if (!this.focused.isEmpty() && event.isConfirmation()) {
			for (Area area : this.lastAreas) {
				if (area.id.equals(this.focused) && area.click != null) {
					area.click.run();
					return true;
				}
			}
		}
		return this.onKey(event);
	}

	/** Tab moves through the buttons in drawing order, reading out names when the narrator is on. */
	private void moveFocus(int step) {
		List<Area> stops = this.lastAreas.stream().filter(area -> area.click != null).toList();
		if (stops.isEmpty()) {
			return;
		}
		int current = -1;
		for (int i = 0; i < stops.size(); i++) {
			if (stops.get(i).id.equals(this.focused)) {
				current = i;
			}
		}
		int next = current < 0 ? step > 0 ? 0 : stops.size() - 1 : Math.floorMod(current + step, stops.size());
		this.focused = stops.get(next).id;
		this.minecraft.getNarrator().saySystemNow(stops.get(next).name);
	}

	@Override
	public void clearFocus() {
		this.focused = "";
	}

	/** Middle of a clickable area in Minecraft's window pixels, or null if it isn't showing. Used by the tests. */
	public double @Nullable [] locate(String id) {
		for (int i = this.lastAreas.size() - 1; i >= 0; i--) {
			Area area = this.lastAreas.get(i);
			if (area.id.equals(id)) {
				return new double[] {(area.x + area.w / 2) * Ui.scale(), (area.y + area.h / 2) * Ui.scale()};
			}
		}
		return null;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

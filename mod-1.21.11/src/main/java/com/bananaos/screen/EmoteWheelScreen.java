package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.client.Emote;
import com.bananaos.client.Emotes;
import com.bananaos.client.HudRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * The emotes around the middle, as many as there are on the wheel. The way the mouse goes picks one, and a click or letting
 * go of the key plays it. Your player in the middle shows what it looks like.
 */
public class EmoteWheelScreen extends PcScreen {
	private static final int YELLOW = HudRenderer.YELLOW;
	private static final int ORANGE = HudRenderer.ORANGE;
	private static final float BIGGEST = 172;
	/** A key that is let go this fast was only tapped, and the wheel stays open. */
	private static final long TAP = 220;
	private static final Component CLICK = Component.literal("Click to play it");
	private static final Component EMPTY = Component.literal("The wheel is empty");
	private static final Component FILL = Component.literal("Put emotes here in the menu");
	private static final Component PICK = Component.literal("Pick an emote");
	private static final Component POINT = Component.literal("Point at one with the mouse");
	private static final Component MOVE = Component.literal("Move to stop the one you are doing");

	private final List<Emote> emotes = Emotes.wheel();
	private final Component[] names = new Component[this.emotes.size()];
	private final Component release = Component.literal("Let go of " + Compat.key(Emotes.key()).getDisplayName().getString() + " to play it");
	private final long openedAt = Util.getMillis();
	/** The one the mouse points to, or -1. */
	private int picked = -1;
	/** The one your player shows. */
	private int shown;
	private long shownAt = this.openedAt;
	private boolean letGo;

	public EmoteWheelScreen() {
		super(Component.literal("Emotes"));
		for (int i = 0; i < this.names.length; i++) {
			this.names[i] = Component.literal(this.emotes.get(i).name());
			if (this.emotes.get(i).id().equals(Emotes.current())) {
				this.shown = i;
			}
		}
	}

	@Override
	protected void draw() {
		long now = Util.getMillis();
		float w = Ui.width();
		float h = Ui.height();
		float opened = Ui.easeOut((now - this.openedAt) / 170F);
		// Leaves room for the name below.
		float outer = Math.max(92, Math.min(BIGGEST, Math.min(w / 2 - 20, (h - 100) / 2)));
		float x = w / 2;
		float y = (h - 56) / 2;
		int count = this.emotes.size();
		// Three and more are round cards, as big as fit next to each other.
		float slot = count < 3 ? 0 : Math.min(outer * 0.54F, 2 * outer * 0.7F * (float) Math.sin(Math.PI / count) * 0.94F);
		float ring = outer - slot / 2 - 8;
		float hole = count < 3 ? outer * 0.5F : ring - slot / 2 - 6;
		float dx = this.mouseX - x;
		float dy = this.mouseY - y;
		// The mouse starts a bit below the middle of the wheel, and that has to count as nothing.
		this.pick(dx, dy, Math.max(38, hole * 0.55F));

		Ui.opacity(opened);
		Ui.rect(0, 0, w + 1, h + 1, 0x70000000);
		Ui.pushScale(x, y, 0.8F + 0.2F * opened);
		Ui.glow(x - outer, y - outer, outer * 2, outer * 2, outer, 44, Ui.alpha(YELLOW, 0.13F));
		if (count == 2) {
			this.drawHalf(0, x, y, outer, hole);
			this.drawHalf(1, x, y, outer, hole);
		} else if (count == 1) {
			this.drawRing(x, y, outer, this.lit(0));
			this.drawLabel(0, x, y - (outer + hole) / 2, outer - hole, this.lit(0));
		} else {
			this.drawRing(x, y, outer, 0F);
			for (int i = 0; i < count; i++) {
				double angle = i * Math.PI * 2 / count;
				this.drawSlot(i, x + (float) Math.sin(angle) * ring, y - (float) Math.cos(angle) * ring, slot, now);
			}
		}
		// The round middle, with a dark gap around it.
		Ui.round(x - hole - 5, y - hole - 5, hole * 2 + 10, hole * 2 + 10, hole + 5, 0xFF0B0B0D);
		Ui.card(x - hole, y - hole, hole * 2, hole * 2, hole, 0xFF1A1A1F, Ui.alpha(YELLOW, 0.4F));
		Ui.glow(x - 1, y + hole * 0.15F, 2, 2, 1, hole * 0.7F, Ui.alpha(YELLOW, 0.2F));
		if (this.picked >= 0) {
			// A light on the edge of the middle that follows the mouse.
			float far = (float) Math.sqrt(dx * dx + dy * dy);
			float dotX = x + dx / far * hole;
			float dotY = y + dy / far * hole;
			Ui.glow(dotX - 4, dotY - 4, 8, 8, 4, 10, Ui.alpha(YELLOW, 0.55F));
			Ui.gradient(dotX - 4, dotY - 4, 8, 8, 4, YELLOW, ORANGE);
		}
		Ui.pop();

		boolean any = this.emote(this.picked) != null;
		float textY = y + outer + 26;
		Ui.centered(Ui.Type.SUBTITLE, any ? this.names[this.picked] : count == 0 ? EMPTY : PICK, x, textY, any ? YELLOW : Ui.WHITE);
		Component hint = any ? this.letGo ? CLICK : this.release : count == 0 ? FILL : Emotes.current().isEmpty() ? POINT : MOVE;
		Ui.centered(Ui.Type.CAPTION, hint, x, textY + 23, Ui.alpha(0xFFFFFF, 0.7F));
		Ui.opacity(1F);

		Emote preview = this.emote(this.shown);
		if (preview != null && opened > 0.95F && this.minecraft.player != null) {
			// As big as fits into the round middle.
			float wide = hole * 1.3F;
			float high = hole * 1.5F;
			Emotes.preview(preview, (now - this.shownAt) / 1000F, () -> Ui.player(x - wide / 2, y - high / 2, wide, high, x, y, this.minecraft.player));
		}
	}

	private void pick(float dx, float dy, float nothing) {
		int count = this.emotes.size();
		if (count == 0 || dx * dx + dy * dy < nothing * nothing) {
			this.picked = -1;
			return;
		}
		// Two are left and right, more of them start at the top.
		int slot = count == 2 ? dx < 0 ? 0 : 1 : Math.floorMod(Math.round((float) (Math.atan2(dx, -dy) / (Math.PI * 2) * count)), count);
		this.picked = slot;
		if (this.shown != slot) {
			this.shown = slot;
			this.shownAt = Util.getMillis();
		}
	}

	@Nullable
	private Emote emote(int slot) {
		return slot >= 0 && slot < this.emotes.size() ? this.emotes.get(slot) : null;
	}

	/** How much an emote is lit up, from 0 to 1. */
	private float lit(int i) {
		return this.slide("lit." + i, this.picked == i ? 1F : 0F);
	}

	private void drawRing(float x, float y, float outer, float lit) {
		Ui.card(x - outer, y - outer, outer * 2, outer * 2, outer, 0xE61C1C20, 0x38FFFFFF);
		if (lit > 0.01F) {
			Ui.gradient(x - outer, y - outer, outer * 2, outer * 2, outer, Ui.alpha(YELLOW, lit), Ui.alpha(ORANGE, lit));
		}
	}

	/** The left or the right half of the wheel. The one that is pointed at moves out a little. */
	private void drawHalf(int i, float x, float y, float outer, float hole) {
		float side = i == 0 ? -1F : 1F;
		float lit = this.lit(i);
		float room = 40;
		Ui.push(side * (3 + 6 * lit), 0);
		Ui.clip(i == 0 ? x - outer - room : x, y - outer - room, outer + room, (outer + room) * 2);
		if (lit > 0.02F) {
			Ui.glow(x - outer, y - outer, outer * 2, outer * 2, outer, 26, Ui.alpha(YELLOW, 0.45F * lit));
		}
		this.drawRing(x, y, outer, lit);
		Ui.unclip();
		this.drawLabel(i, x + side * (outer + hole + 5) / 2, y, outer - hole - 5, lit);
		Ui.pop();
	}

	private void drawSlot(int i, float x, float y, float size, long now) {
		float lit = this.lit(i);
		// They come out one after the other.
		float appeared = Ui.easeOut((now - this.openedAt - i * 8L) / 150F);
		Ui.pushScale(x, y, (0.6F + 0.4F * appeared) * (1F + 0.09F * lit));
		if (lit > 0.02F) {
			Ui.glow(x - size / 2, y - size / 2, size, size, size / 2, 16, Ui.alpha(YELLOW, 0.4F * lit));
		}
		Ui.card(x - size / 2, y - size / 2, size, size, size / 2, 0xF026262C, 0x30FFFFFF);
		if (lit > 0.01F) {
			Ui.gradient(x - size / 2, y - size / 2, size, size, size / 2, Ui.alpha(YELLOW, lit), Ui.alpha(ORANGE, lit));
		}
		this.drawLabel(i, x, y, size, lit);
		Ui.pop();
	}

	/** Symbol and name of an emote around a spot. */
	private void drawLabel(int i, float x, float y, float room, float lit) {
		Emote emote = this.emotes.get(i);
		this.button("wheel." + i, this.names[i], x - room / 2 + 4, y - 30, room - 8, 60, () -> this.play(emote));
		float size = 28 + 4 * lit;
		Ui.symbol(emote.symbol(), x - size / 2, y - 11 - size / 2, size, Ui.over(YELLOW, Ui.alpha(BananaClientScreen.DARK_TEXT, lit)));
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, this.names[i], room - 8), x, y + 16, Ui.over(0xFFFFFFFF, Ui.alpha(BananaClientScreen.DARK_TEXT, lit)));
	}

	private void play(@Nullable Emote emote) {
		this.onClose();
		if (emote != null) {
			Emotes.play(emote);
		}
	}

	@Override
	public void removed() {
		ClientSettings.flush();
	}

	/** Anywhere on the screen counts, as only the direction matters. */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		this.play(event.button() == InputConstants.MOUSE_BUTTON_LEFT ? this.emote(this.picked) : null);
		return true;
	}

	@Override
	protected boolean onKey(KeyEvent event) {
		if (event.isEscape()) {
			this.onClose();
		} else if (event.key() == Emotes.key() && this.letGo) {
			// Tapped once to open it, and once more to close it. Holding it down sends the same key again and again.
			this.onClose();
		}
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (event.key() != Emotes.key() || this.letGo) {
			return false;
		}
		this.letGo = true;
		if (Util.getMillis() - this.openedAt > TAP) {
			this.play(this.emote(this.picked));
		}
		return true;
	}
}

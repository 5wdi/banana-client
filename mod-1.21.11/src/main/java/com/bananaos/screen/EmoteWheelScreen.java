package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.ClientSettings;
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

/** Eight emotes around the middle. The way the mouse goes picks one, and a click or letting go of the key plays it. */
public class EmoteWheelScreen extends PcScreen {
	private static final int YELLOW = HudRenderer.YELLOW;
	private static final int ORANGE = HudRenderer.ORANGE;
	private static final float SLOT = 84;
	private static final float BIGGEST = 158;
	/** A key that is let go this fast was only tapped, and the wheel stays open. */
	private static final long TAP = 260;
	private static final Component HINT = Component.literal("Click to play it");
	private static final Component EMPTY = Component.literal("Put emotes here in the menu");
	private static final Component PICK = Component.literal("Pick an emote");
	private static final Component FREE = Component.literal("Empty");

	private final List<Emote> emotes = Emotes.wheel();
	private final Component[] names = new Component[Emotes.WHEEL];
	private final long openedAt = Util.getMillis();
	/** The one the mouse points to, or -1. */
	private int picked = -1;
	/** The one your player shows. */
	private int shown = -1;
	private long shownAt;
	private boolean letGo;

	public EmoteWheelScreen() {
		super(Component.literal("Emotes"));
		for (int i = 0; i < this.names.length; i++) {
			this.names[i] = i < this.emotes.size() ? Component.literal(this.emotes.get(i).name()) : FREE;
		}
	}

	@Override
	protected void draw() {
		long now = Util.getMillis();
		float w = Ui.width();
		float h = Ui.height();
		float opened = Ui.easeOut((now - this.openedAt) / 200F);
		// Leaves room for the name below.
		float ring = Math.max(96, Math.min(BIGGEST, (Math.min(w, h - 60) - SLOT) / 2 - 12));
		float slot = Math.min(SLOT, ring * 0.7F);
		float x = w / 2;
		float y = (h - 40) / 2;
		this.pick(this.mouseX - x, this.mouseY - y, ring * 0.36F);

		Ui.opacity(opened);
		Ui.rect(0, 0, w + 1, h + 1, 0x66000000);
		Ui.pushScale(x, y, 0.88F + 0.12F * opened);
		float outer = ring + slot / 2 + 10;
		Ui.glow(x - outer, y - outer, outer * 2, outer * 2, outer, 40, Ui.alpha(YELLOW, 0.12F));
		Ui.card(x - outer, y - outer, outer * 2, outer * 2, outer, 0xB8101013, Ui.alpha(YELLOW, 0.35F));
		float inner = ring - slot / 2 - 8;
		Ui.card(x - inner, y - inner, inner * 2, inner * 2, inner, 0x80000000, 0x1EFFFFFF);
		for (int i = 0; i < Emotes.WHEEL; i++) {
			double angle = i * Math.PI * 2 / Emotes.WHEEL;
			this.drawSlot(i, x + (float) Math.sin(angle) * ring, y - (float) Math.cos(angle) * ring, slot, now);
		}
		Ui.pop();

		Emote emote = this.emote(this.picked);
		float textY = y + outer + 22;
		Ui.centered(Ui.Type.STRONG, emote == null ? this.emotes.isEmpty() ? EMPTY : PICK : this.names[this.picked], x, textY, Ui.WHITE);
		Ui.centered(Ui.Type.CAPTION, HINT, x, textY + 19, Ui.alpha(0xFFFFFF, emote == null ? 0F : 0.65F));
		Ui.opacity(1F);

		Emote preview = this.emote(this.shown);
		if (preview != null && opened > 0.95F && this.minecraft.player != null) {
			// As big as fits into the round middle.
			float wide = inner * 1.3F;
			float high = inner * 1.5F;
			Emotes.preview(preview, (now - this.shownAt) / 1000F, () -> Ui.player(x - wide / 2, y - high / 2, wide, high, x, y, this.minecraft.player));
		}
	}

	private void pick(float dx, float dy, float nothing) {
		if (dx * dx + dy * dy < nothing * nothing) {
			this.picked = -1;
			return;
		}
		int slot = Math.floorMod(Math.round((float) (Math.atan2(dx, -dy) / (Math.PI * 2) * Emotes.WHEEL)), Emotes.WHEEL);
		this.picked = slot;
		if (this.shown != slot && this.emote(slot) != null) {
			this.shown = slot;
			this.shownAt = Util.getMillis();
		}
	}

	@Nullable
	private Emote emote(int slot) {
		return slot >= 0 && slot < this.emotes.size() ? this.emotes.get(slot) : null;
	}

	private void drawSlot(int i, float x, float y, float size, long now) {
		Emote emote = this.emote(i);
		if (emote != null) {
			this.button("wheel." + i, this.names[i], x - size / 2, y - size / 2, size, size, () -> this.play(emote));
		}
		float lit = this.slide("lit." + i, emote != null && this.picked == i ? 1F : 0F);
		// They come out of the middle one after the other.
		float appeared = Ui.easeOut((now - this.openedAt - i * 14L) / 220F);
		Ui.pushScale(x, y, (0.6F + 0.4F * appeared) * (1F + 0.09F * lit));
		if (lit > 0.02F) {
			Ui.glow(x - size / 2, y - size / 2, size, size, size / 2, 16, Ui.alpha(YELLOW, 0.4F * lit));
		}
		Ui.card(x - size / 2, y - size / 2, size, size, size / 2, emote == null ? 0x401C1C20 : 0xF01C1C20, emote == null ? 0x14FFFFFF : 0x30FFFFFF);
		if (lit > 0.01F) {
			Ui.gradient(x - size / 2, y - size / 2, size, size, size / 2, Ui.alpha(YELLOW, lit), Ui.alpha(ORANGE, lit));
		}
		int text = Ui.over(0xFFFFFFFF, Ui.alpha(BananaClientScreen.DARK_TEXT, lit));
		if (emote != null) {
			Ui.symbol(emote.symbol(), x - 12, y - 23, 24, Ui.over(YELLOW, Ui.alpha(BananaClientScreen.DARK_TEXT, lit)));
			Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, this.names[i], size - 8), x, y + 13, text);
		} else {
			Ui.centered(Ui.Type.CAPTION, FREE, x, y, 0x70FFFFFF);
		}
		Ui.pop();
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
		if (this.emote(this.picked) != null) {
			this.play(this.emote(this.picked));
		} else if (Util.getMillis() - this.openedAt > TAP) {
			this.onClose();
		}
		return true;
	}
}

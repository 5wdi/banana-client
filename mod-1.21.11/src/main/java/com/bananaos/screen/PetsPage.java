package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.Anim;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.client.HudRenderer;
import com.bananaos.client.Modules;
import com.bananaos.client.NameTags;
import com.bananaos.client.Online;
import com.bananaos.client.PetLife;
import com.bananaos.client.Pets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Every pet as a card with the mob in it. One click makes it follow you, another one sends it away. */
final class PetsPage extends Page {
	private static final Component SIZE = Component.literal("Size");
	private static final Component OFF = Component.literal("No pet");
	private static final Component NONE = Component.literal("Pick a pet");
	private static final Component YOU = Component.literal("Only you can see it right now");
	private static final Component ALL = Component.literal("Others with the mod see it too");
	private static final float CARD_H = 112;
	private static final float NAME_H = 28;
	private static final float BAR = 58;
	/** The line about the keys below it, when there is room. */
	private static final float HELP = 16;
	/** The mobs are made one after another, so opening the page doesn't stop the game for a moment. */
	private static final int MADE_PER_FRAME = 2;

	/** A mob on a card; it isn't in the world and only moves here. */
	private static final class Shown {
		@Nullable
		final LivingEntity mob;
		final long since = Util.getMillis();
		final Anim turn = new Anim(0F);

		Shown(@Nullable LivingEntity mob) {
			this.mob = mob;
		}

		/** Lets the time go on for it and returns how far it is into this tick. */
		float move(long now) {
			float ticks = Math.max(0, now - this.since) / 50F;
			int tick = (int) ticks;
			if (this.mob != null && tick > this.mob.tickCount) {
				// After a pause it doesn't have to catch up.
				this.mob.tickCount = Math.max(this.mob.tickCount, tick - 3);
				while (this.mob.tickCount < tick) {
					this.mob.tickCount++;
					PetLife.animate(this.mob, false, false, false);
				}
			}
			return ticks - tick;
		}
	}

	private final Map<Pets.Kind, Shown> shown = new HashMap<>();
	private final Map<Pets.Kind, Component> names = new HashMap<>();
	private final long openedAt = Util.getMillis();
	private int made;
	/** What the keys do, and which keys that was written for. */
	private Component helpKeys = Component.empty();
	private Component helpPet = Component.empty();
	private Component help = Component.empty();
	private int helpFor = -1;
	private final Field petName = new Field("client.pets.name", NameTags.LONGEST);
	private String named = "";

	PetsPage(BananaClientScreen screen) {
		super(screen);
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		this.made = 0;
		boolean wide = w > 480 && h > 210;
		float sideW = wide ? Math.min(210, w * 0.34F) : 0;
		float gridX = x;
		this.writeHelp();
		float bar = h > 170 ? BAR + HELP : BAR;
		float gridY = wide ? y : y + bar;
		float gridW = wide ? w - sideW - 12 : w;
		float gridH = wide ? h : h - bar;
		// The game can't fade mobs or let them grow along with the window, so they wait until it is open.
		boolean ready = Minecraft.getInstance().level != null && this.screen.opacity > 0.98F && now - this.openedAt > 260;
		PetPictures.Sheet sheet = ready ? new PetPictures.Sheet(x, gridY, w, gridH) : null;

		this.drawGrid(gridX, gridY, gridW, gridH, c, now, sheet);
		float appeared = this.screen.appeared(now, 2);
		Ui.opacity(this.screen.opacity * appeared);
		if (wide) {
			this.drawSide(x + w - 12 - sideW, y + 12, sideW, h - 24, c, now, appeared, sheet);
		} else {
			this.drawBar(x + 12, y + 8, w - 24, c);
			if (bar > BAR) {
				Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, this.help, w - 32), x + w / 2, y + BAR + HELP / 2, c.muted());
			}
		}
		Ui.opacity(this.screen.opacity);
		if (sheet != null) {
			sheet.draw();
		}
	}

	/** Uses the real names of the keys, as all of them can be changed. */
	private void writeHelp() {
		int up = ClientSettings.catKey;
		int down = Modules.CAT_SIT.key();
		int pet = Modules.CAT_PET.key();
		int all = (up * 1009 + down) * 1009 + pet & 0x7FFFFFFF;
		if (all == this.helpFor) {
			return;
		}
		this.helpFor = all;
		String first = (up > 0 ? key(up) + " picks it up" : "") + (up > 0 && down > 0 ? ", " : "") + (down > 0 ? key(down) + " sets it down" : "");
		String second = pet > 0 ? key(pet) + " or right click pets it" : "Right click pets it";
		this.helpKeys = Component.literal(first);
		this.helpPet = Component.literal(second);
		this.help = Component.literal(first.isEmpty() ? second : first + ", " + (pet > 0 ? key(pet) + " pets it" : "right click pets it"));
	}

	private static String key(int number) {
		return Compat.key(number).getDisplayName().getString();
	}

	private Component name(Pets.Kind kind) {
		return this.names.computeIfAbsent(kind, each -> Component.literal(each.name));
	}

	/** The name it was given, or what it is. */
	private static Component named(Pets.Kind kind, Component otherwise) {
		String given = NameTags.given("pet", kind.id);
		return given.isEmpty() ? otherwise : Component.literal(given);
	}

	@Nullable
	private Shown shown(Pets.Kind kind) {
		Shown shown = this.shown.get(kind);
		if (shown == null && this.made < MADE_PER_FRAME && Minecraft.getInstance().level != null) {
			this.made++;
			shown = new Shown(kind.make(Minecraft.getInstance().level));
			this.shown.put(kind, shown);
		}
		return shown;
	}

	// --- the cards ---

	private void drawGrid(float x, float y, float w, float h, BananaClientScreen.Colors c, long now, PetPictures.@Nullable Sheet sheet) {
		float gap = BananaClientScreen.GAP;
		int columns = Math.max(2, (int) ((w - 24 + gap) / (108 + gap)));
		float cardW = (w - 24 - gap * (columns - 1)) / columns;
		int rows = (Pets.ALL.size() + columns - 1) / columns;
		this.screen.startScroll(x, y, w, h, rows * (CARD_H + gap) - gap + 24);
		Pets.Kind picked = Pets.picked();
		for (int i = 0; i < Pets.ALL.size(); i++) {
			float cardY = y + 12 + i / columns * (CARD_H + gap) - this.screen.scroll;
			if (cardY + CARD_H > y - 10 && cardY < y + h + 10) {
				// Those further down don't have to wait for all the others.
				float appeared = this.screen.appeared(now, 1 + Math.min(i, 14));
				this.drawCard(Pets.ALL.get(i), Pets.ALL.get(i) == picked, x + 12 + i % columns * (cardW + gap), cardY, cardW, appeared, c, now, sheet);
			}
		}
		this.screen.endScroll(x, y, w, h, c);
	}

	private void drawCard(Pets.Kind kind, boolean picked, float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now, PetPictures.@Nullable Sheet sheet) {
		Component name = this.name(kind);
		String id = "client.pets." + kind.id;
		float glow = this.screen.button(id, name, x, y, w, CARD_H, kind.isBroken() ? null : () -> Pets.pick(picked ? null : kind));
		float lit = Math.max(0F, Math.min(1F, this.screen.spring("on." + id, picked ? 1F : 0F)));
		Ui.opacity(this.screen.opacity * appeared);
		y += (1F - appeared) * 22 - 2 * glow;
		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y + 2, w, CARD_H, 12, 8 + 6 * glow, Ui.alpha(HudRenderer.YELLOW, 0.14F * lit + 0.14F * glow));
		}
		int fill = Ui.over(Ui.over(c.card(), Ui.alpha(HudRenderer.YELLOW, lit * (ClientSettings.light ? 0.22F : 0.09F))), Ui.alpha(c.text(), 0.04F * glow));
		Ui.card(x, y, w, CARD_H, 12, fill, Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), 0.65F * lit + 0.2F * glow)));
		float pictureH = CARD_H - NAME_H;
		Ui.glow(x + w / 2 - 1, y + pictureH * 0.6F, 2, 2, 1, pictureH * 0.42F, Ui.alpha(HudRenderer.YELLOW, 0.08F + 0.16F * lit + 0.08F * glow));
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, name, w - 16), x + w / 2, y + CARD_H - NAME_H / 2 - 2, Ui.over(c.text(), Ui.alpha(c.accent(), ClientSettings.light ? lit : 0F)));

		Shown shown = sheet == null || kind.isBroken() ? null : this.shown(kind);
		if (shown == null || shown.mob == null) {
			Ui.symbol("paw", x + w / 2 - 14, y + pictureH / 2 - 10, 28, Ui.fade(c.muted(), kind.isBroken() ? 0.25F : 0.5F));
			return;
		}
		float partial = shown.move(now);
		// Turns towards you when the mouse is on it.
		float turn = shown.turn.to(this.screen.isHovered("client.pets." + kind.id) ? 0F : 1F, 90F);
		float grown = Ui.easeOut((now - shown.since) / 220F) * appeared * (1F + 0.06F * glow);
		float idle = (float) Math.sin(now / 1300.0 + kind.id.hashCode() % 7);
		sheet.add(kind, shown.mob, partial, x + w / 2, y + pictureH - 2, (w - 20) * grown, (pictureH - 16) * grown, 32F * turn, -12F * turn + 9F * idle, 4F);
	}

	// --- the one that was picked ---

	private void drawSide(float x, float y, float w, float h, BananaClientScreen.Colors c, long now, float appeared, PetPictures.@Nullable Sheet sheet) {
		Ui.card(x, y, w, h, 12, c.card(), c.line());
		Pets.Kind picked = Pets.picked();
		boolean names = picked != null && h > 330;
		float controls = 50 + 36 + 16 + (names ? 54 : 0);
		// Without room for two more lines they take the place of the one about others.
		float lines = h > 270 ? 32 : 0;
		float pictureH = h - controls - 48 - lines;
		float pulse = 0.5F + 0.5F * (float) Math.sin(now / 900.0);
		Ui.glow(x + w / 2 - 1, y + pictureH * 0.6F, 2, 2, 1, Math.min(w, pictureH) * 0.45F, Ui.alpha(HudRenderer.YELLOW, 0.2F + 0.1F * pulse));
		Shown shown = picked == null || sheet == null || picked.isBroken() ? null : this.shown(picked);
		if (shown != null && shown.mob != null && appeared > 0.6F) {
			float partial = shown.move(now);
			// As big as it will be compared to the most there is.
			float size = 0.45F + 0.55F * this.screen.slide("client.pets.preview", Pets.size());
			float round = (float) Math.sin(now / 1700.0);
			sheet.add(picked, shown.mob, partial, x + w / 2, y + 10 + pictureH, (w - 24) * size, (pictureH - 14) * size, 28F * round, 12F * round, 3F);
		} else if (picked == null) {
			Ui.symbol("paw", x + w / 2 - 20, y + pictureH / 2 - 12, 40, Ui.fade(c.muted(), 0.5F));
		}
		float textY = y + pictureH + 24;
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, picked == null ? NONE : named(picked, this.name(picked)), w - 20), x + w / 2, textY, c.text());
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, lines == 0 && picked != null ? this.helpKeys : Online.connected() ? ALL : YOU, w - 16), x + w / 2, textY + 17, c.muted());
		if (lines > 0) {
			Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, this.helpKeys, w - 16), x + w / 2, textY + 34, c.muted());
			Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, this.helpPet, w - 16), x + w / 2, textY + 49, c.muted());
		}
		if (names) {
			this.named = this.screen.nameField(this.petName, "pet", picked.id, this.named, "Give it a name", x + 14, y + h - controls + 8, w - 28, c, now);
		}
		this.drawSize(x + 14, y + h - controls + (names ? 54 : 0), w - 28, c);
		this.drawOff(x + 14, y + h - 14 - 34, w - 28, 34, picked == null, c);
	}

	/** The same in one line, for a small window. */
	private void drawBar(float x, float y, float w, BananaClientScreen.Colors c) {
		float offW = Ui.textWidth(Ui.Type.STRONG, OFF) + 32;
		Ui.card(x, y, w, BAR - 8, 12, c.card(), c.line());
		this.drawSize(x + 14, y + 2, w - offW - 40, c);
		this.drawOff(x + w - offW - 8, y + 8, offW, 34, Pets.picked() == null, c);
	}

	private void drawOff(float x, float y, float w, float h, boolean none, BananaClientScreen.Colors c) {
		float glow = this.screen.button("client.pets.off", OFF, x, y, w, h, () -> Pets.pick(null));
		float lit = this.screen.slide("client.pets.none", none ? 1F : 0F);
		Ui.card(x, y, w, h, 11, Ui.over(c.tile(), Ui.alpha(c.text(), 0.1F * glow)), Ui.over(Ui.over(c.card(), c.line()), Ui.alpha(c.accent(), 0.6F * lit)));
		Ui.centered(Ui.Type.STRONG, OFF, x + w / 2, y + h / 2, Ui.over(c.text(), Ui.alpha(c.accent(), lit)));
	}

	/** The slider; all the way to the right is half as big as a player. */
	private void drawSize(float x, float y, float w, BananaClientScreen.Colors c) {
		float smallest = Pets.SMALLEST;
		Ui.text(Ui.Type.STRONG, SIZE, x, y + 11, c.text());
		Ui.right(Ui.Type.STRONG, Component.literal(Math.round(Pets.size() * 100) + "%"), x + w, y + 11, c.accent());
		float from = x + 8;
		float wide = w - 16;
		float middle = y + 32;
		String id = "client.pets.size";
		this.screen.draggable(id, x, middle - 12, w, 24, (mouseX, mouseY) -> Pets.size(smallest + (1F - smallest) * Math.max(0F, Math.min(1F, (mouseX - from) / wide))));
		float glow = this.screen.slide("knob." + id, this.screen.isHovered(id) ? 1F : 0F);
		float share = this.screen.slide("share." + id, (Pets.size() - smallest) / (1F - smallest));
		Ui.round(from, middle - 2.5F, wide, 5, 2.5F, ClientSettings.light ? 0xFFDDD3B4 : 0xFF3A3A40);
		if (wide * share >= 5) {
			Ui.gradient(from, middle - 2.5F, wide * share, 5, 2.5F, HudRenderer.YELLOW, HudRenderer.ORANGE);
		}
		float knob = from + wide * share;
		float dot = 7.5F + 1.5F * glow;
		Ui.glow(knob - dot, middle - dot, dot * 2, dot * 2, dot, 8, Ui.alpha(HudRenderer.YELLOW, 0.25F + 0.3F * glow));
		Ui.round(knob - dot, middle - dot, dot * 2, dot * 2, dot, HudRenderer.ORANGE);
		Ui.round(knob - dot + 2.5F, middle - dot + 2.5F, dot * 2 - 5, dot * 2 - 5, dot - 2.5F, Ui.WHITE);
	}
}

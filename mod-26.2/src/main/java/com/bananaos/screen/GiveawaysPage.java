package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.HudRenderer;
import com.bananaos.client.Online;
import com.bananaos.client.Toasts;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Prizes everyone with Banana Client can win for free. The server picks the winners. */
final class GiveawaysPage extends Page {
	private static final float GAP = BananaClientScreen.GAP;
	private static final float CARD = 92;
	private static final float WON = 122;
	private static final float ADMIN = 44;
	private static final float FORM = 132;
	private static final float NOTHING = 170;
	private static final int LONGEST_TIME = 60 * 24 * 30;
	private static final int MOST_WINNERS = 20;

	private final Field prize = new Field("client.giveaways.prize", 80);
	private final Field minutes = new Field("client.giveaways.minutes", 5);
	private final Field winners = new Field("client.giveaways.winners", 2);
	/** The button that was clicked once and wants a second click. */
	private String sure = "";
	private long sureUntil;

	GiveawaysPage(BananaClientScreen screen) {
		super(screen);
		this.minutes.text = "60";
		this.winners.text = "1";
		this.prize.enter = this::start;
		this.minutes.enter = this::start;
		this.winners.enter = this::start;
	}

	private static int number(Field field, int most) {
		String text = field.text.trim();
		int number = text.matches("[0-9]{1,5}") ? Integer.parseInt(text) : 0;
		return number > most ? 0 : number;
	}

	private void start() {
		String what = this.prize.text.trim();
		int time = number(this.minutes, LONGEST_TIME);
		int count = number(this.winners, MOST_WINNERS);
		if (what.isEmpty()) {
			Toasts.show("gift", "What can they win?", "Type the prize first", Toasts.Sound.NONE);
		} else if (time == 0) {
			Toasts.show("gift", "How long should it run?", "Type the minutes, up to " + LONGEST_TIME, Toasts.Sound.NONE);
		} else if (count == 0) {
			Toasts.show("gift", "How many can win?", "Type a number from 1 to " + MOST_WINNERS, Toasts.Sound.NONE);
		} else {
			Online.startGiveaway(what, time, count);
			this.prize.text = "";
		}
	}

	private static float height(Online.Giveaway giveaway) {
		return Online.youWon(giveaway) ? WON : CARD + (Online.admin() && !giveaway.done() ? ADMIN : 0);
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		if (!Online.connected()) {
			this.screen.startScroll(x, y, w, h, FriendsPage.STATE + 24);
			this.fade(now, 1);
			FriendsPage.drawState(this.screen, "client.giveaways", x + 12, y + 12 - this.screen.scroll, w - 24, c);
			this.screen.endScroll(x, y, w, h, c);
			return;
		}
		List<Online.Giveaway> all = Online.giveaways();
		boolean admin = Online.admin();
		float content = 24 - GAP + (admin ? FORM + GAP : 0) + (all.isEmpty() ? NOTHING : 0);
		for (Online.Giveaway giveaway : all) {
			content += height(giveaway) + GAP;
		}
		this.screen.startScroll(x, y, w, h, content);
		float left = x + 12;
		float wide = w - 24;
		float top = y + 12 - this.screen.scroll;
		int order = 1;
		if (admin) {
			this.drawForm(left, top, wide, c, now);
			top += FORM + GAP;
			order++;
		}
		if (all.isEmpty()) {
			this.fade(now, order);
			FriendsPage.drawEmpty("gift", "No giveaways right now", "Come back later, you get a message when one starts", left, top, wide, NOTHING, c);
		}
		for (Online.Giveaway giveaway : all) {
			float high = height(giveaway);
			if (top + high > y - 20 && top < y + h + 20) {
				this.drawGiveaway(giveaway, left, top, wide, high, this.screen.appeared(now, Math.min(order, 12)), c);
			}
			top += high + GAP;
			order++;
		}
		this.screen.endScroll(x, y, w, h, c);
	}

	private void fade(long now, int order) {
		Ui.opacity(this.screen.opacity * this.screen.appeared(now, order));
	}

	// --- for admins ---

	private void drawForm(float x, float y, float w, BananaClientScreen.Colors c, long now) {
		this.fade(now, 1);
		Ui.card(x, y, w, FORM, 12, c.card(), Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), 0.3F)));
		Ui.text(Ui.Type.STRONG, Component.literal("New giveaway"), x + 14, y + 19, c.text());
		this.screen.drawField(this.prize, "Prize", x + 12, y + 36, w - 24, c, now);
		float rowY = y + 82;
		float button = this.screen.pill("client.giveaways.start", Component.literal("Start giveaway"), x + w - 12, rowY, true, c, this::start);
		float each = Math.min(150, (button - x - 12 - 16) / 2);
		this.drawNumber(this.minutes, "minutes", x + 12, rowY, each, c, now);
		this.drawNumber(this.winners, "winners", x + 12 + each + 8, rowY, each, c, now);
	}

	/** A field with what the number means written at its end, when there is room. */
	private void drawNumber(Field field, String unit, float x, float y, float w, BananaClientScreen.Colors c, long now) {
		this.screen.drawField(field, unit, x, y, w, c, now);
		Component name = Component.literal(unit);
		if (!field.text.isEmpty() && Ui.textWidth(Ui.Type.CAPTION, name) + Ui.textWidth(Ui.Type.BODY, Component.literal(field.text)) + 34 < w) {
			Ui.right(Ui.Type.CAPTION, name, x + w - 12, y + 18, c.muted());
		}
	}

	/** A button that only does something on the second click. */
	private float sure(String id, String name, float right, float y, BananaClientScreen.Colors c, Runnable action) {
		boolean asking = id.equals(this.sure) && Util.getMillis() < this.sureUntil;
		return this.screen.pill(id, Component.literal(asking ? "Click again" : name), right, y, false, c, () -> {
			if (id.equals(this.sure) && Util.getMillis() < this.sureUntil) {
				this.sure = "";
				action.run();
			} else {
				this.sure = id;
				this.sureUntil = Util.getMillis() + FriendsPage.SURE_TIME;
			}
		});
	}

	// --- one giveaway ---

	private static String left(long millis) {
		long seconds = Math.max(0, (millis + 999) / 1000);
		if (seconds == 0) {
			return "Picking...";
		}
		if (seconds >= 86400) {
			return seconds / 86400 + " d " + seconds % 86400 / 3600 + " h";
		}
		if (seconds >= 3600) {
			return seconds / 3600 + " h " + seconds % 3600 / 60 + " min";
		}
		return seconds >= 60 ? seconds / 60 + " min " + seconds % 60 + " s" : seconds + " s";
	}

	private static String count(int number, String one, String many) {
		return number + " " + (number == 1 ? one : many);
	}

	private void drawGiveaway(Online.Giveaway giveaway, float x, float y, float w, float h, float appeared, BananaClientScreen.Colors c) {
		boolean won = Online.youWon(giveaway);
		boolean running = !giveaway.done();
		float lit = running && giveaway.joined() || won ? 1F : 0F;
		Ui.opacity(this.screen.opacity * appeared);
		y += (1F - appeared) * 22;
		if (lit > 0F) {
			Ui.glow(x, y + 2, w, h, 12, won ? 16 : 8, Ui.alpha(HudRenderer.YELLOW, won ? 0.3F : 0.1F));
		}
		int fill = Ui.over(c.card(), Ui.alpha(HudRenderer.YELLOW, lit * (ClientSettings.light ? 0.22F : 0.09F)));
		Ui.card(x, y, w, h, 12, fill, Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), 0.65F * lit)));
		Ui.round(x + 14, y + 16, 44, 44, 12, c.tile());
		if (running || won) {
			Ui.gradient(x + 14, y + 16, 44, 44, 12, HudRenderer.YELLOW, HudRenderer.ORANGE);
		}
		Ui.symbol("gift", x + 24, y + 26, 24, running || won ? BananaClientScreen.DARK_TEXT : c.muted());

		float textX = x + 72;
		if (won) {
			float textW = w - 72 - 14;
			Ui.text(Ui.Type.SUBTITLE, Component.literal("You won!"), textX, y + 25, c.accent());
			Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(giveaway.prize()), textW), textX, y + 51, c.text());
			List<Component> how = Toasts.wrap(Ui.Type.CAPTION, "Open a Giveaway Claim ticket in our Discord to get it", textW, 2);
			for (int i = 0; i < how.size(); i++) {
				Ui.text(Ui.Type.CAPTION, how.get(i), textX, y + 75 + i * 16, c.muted());
			}
			return;
		}
		float right = x + w - 14;
		if (running) {
			long time = giveaway.ends() - System.currentTimeMillis();
			Component clock = Component.literal(left(time));
			Ui.right(Ui.Type.STRONG, clock, right, y + 23, c.accent());
			float textW = right - Ui.textWidth(Ui.Type.STRONG, clock) - 10 - textX;
			Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(giveaway.prize()), textW), textX, y + 23, c.text());
			String id = "client.giveaways.join." + giveaway.id();
			if (time > 0) {
				right = giveaway.joined()
					? this.screen.pill(id, Component.literal("Leave"), right, y + 42, false, c, () -> Online.leaveGiveaway(giveaway.id()))
					: this.screen.pill(id, Component.literal("Join"), right, y + 42, true, c, () -> Online.joinGiveaway(giveaway.id()));
			}
			textW = right - 10 - textX;
			String people = (giveaway.joined() ? "You are in, " : "") + count(giveaway.entries(), "player", "players") + (giveaway.joined() ? " in total" : " in it");
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal("From " + giveaway.host() + ", " + count(giveaway.winners(), "winner", "winners")), textW), textX, y + 47, c.muted());
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(people), textW), textX, y + 67, giveaway.joined() ? c.accent() : c.muted());
			if (Online.admin()) {
				float buttonY = y + CARD - 4;
				float next = this.sure("client.giveaways.end." + giveaway.id(), "Pick winners now", x + w - 14, buttonY, c, () -> Online.endGiveaway(giveaway.id()));
				this.sure("client.giveaways.cancel." + giveaway.id(), "Cancel it", next - 8, buttonY, c, () -> Online.cancelGiveaway(giveaway.id()));
			}
		} else {
			float textW = right - textX;
			String names = giveaway.won().isEmpty() ? "Nobody won" : "Won by " + String.join(", ", giveaway.won());
			Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(giveaway.prize()), textW), textX, y + 23, c.text());
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(names), textW), textX, y + 47, c.accent());
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal("From " + giveaway.host() + ", " + count(giveaway.entries(), "player", "players") + " joined, finished"), textW), textX, y + 67, c.muted());
		}
	}
}

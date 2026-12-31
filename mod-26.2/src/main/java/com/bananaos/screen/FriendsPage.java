package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.HudRenderer;
import com.bananaos.client.NameLogo;
import com.bananaos.client.Online;
import com.bananaos.client.Rank;
import com.bananaos.client.Toasts;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Who your friends are and which of them are online, and the switch for the whole online part. */
final class FriendsPage extends Page {
	static final int GREEN = 0xFF2FBF5B;
	private static final float GAP = BananaClientScreen.GAP;
	private static final float SWITCH = 62;
	private static final float FORM = 36;
	private static final float ROW = 54;
	private static final float HEADING = 24;
	private static final float NOTHING = 130;
	private static final float DELETE = 58;
	private static final float LINK = 62;
	private static final int[][] TILES = {{0xFFFFD23F, 0xFFFF9F1C}, {0xFFFFB37A, 0xFFF0795B}, {0xFF9AD9A0, 0xFF4FAE7B}, {0xFF9CCBFF, 0xFF5B8DEF}, {0xFFD9B5FF, 0xFF9B6DE0}, {0xFFFFB3CF, 0xFFE76A9B}};
	static final long SURE_TIME = 3000;

	private final Field name = new Field("client.friends.name", 25);
	/** The friend whose remove button was clicked once. */
	@Nullable
	private UUID sure;
	private long sureUntil;
	/** "Delete my online data" needs a second click before this time. */
	private long deleteUntil;

	FriendsPage(BananaClientScreen screen) {
		super(screen);
		OnlineAsk.reset();
		this.name.enter = this::add;
	}

	private void add() {
		String wanted = this.name.text.trim();
		if (wanted.isEmpty()) {
			return;
		}
		if (!wanted.matches("[A-Za-z0-9_]{1,25}")) {
			Toasts.show("people", "That is no player name", "Names have letters, numbers and _ in them", Toasts.Sound.NONE);
			return;
		}
		Online.addFriend(wanted);
		this.name.text = "";
	}

	private static float section(int rows) {
		return rows == 0 ? 0 : HEADING + rows * (ROW + GAP);
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		boolean connected = Online.connected();
		List<Online.Friend> requests = Online.requests();
		List<Online.Friend> asked = Online.asked();
		List<Online.Friend> friends = Online.friends();
		float content = 24 + SWITCH + GAP;
		if (connected) {
			content += FORM + GAP + LINK + GAP + section(requests.size()) + section(asked.size()) + (friends.isEmpty() ? NOTHING : section(friends.size())) + DELETE - GAP;
		} else {
			content += STATE;
		}
		this.screen.startScroll(x, y, w, h, content);
		float left = x + 12;
		float wide = w - 24;
		float top = y + 12 - this.screen.scroll;
		this.drawSwitch(left, top, wide, c, now);
		top += SWITCH + GAP;
		if (connected) {
			this.fade(now, 2);
			float buttonW = Ui.textWidth(Ui.Type.STRONG, Component.literal("Add friend")) + 32;
			this.screen.drawField(this.name, "Name of a player", left, top, wide - buttonW - 8, c, now);
			this.screen.pill("client.friends.add", Component.literal("Add friend"), left + wide, top, true, c, this::add);
			top += FORM + GAP;
			this.fade(now, 3);
			this.drawLink(left, top, wide, c);
			top += LINK + GAP;
			int order = 4;
			top = this.drawSection("Friend requests", requests, 0, left, top, wide, y, h, order, c, now);
			top = this.drawSection("Friends", friends, 1, left, top, wide, y, h, order + requests.size(), c, now);
			if (friends.isEmpty()) {
				this.fade(now, order);
				drawEmpty("people", "No friends yet", "Type a name above. You are friends when both say yes", left, top, wide, NOTHING, c);
				top += NOTHING;
			}
			top = this.drawSection("Waiting for an answer", asked, 2, left, top, wide, y, h, order + requests.size() + friends.size(), c, now);
			this.fade(now, order + requests.size() + friends.size() + asked.size());
			this.drawDelete(left, top, wide, c);
		} else {
			this.fade(now, 2);
			drawState(this.screen, "client.friends", left, top, wide, c);
		}
		this.screen.endScroll(x, y, w, h, c);
	}

	/** Links the Discord account, which is where the gold and purple bananas come from. */
	private void drawLink(float x, float y, float w, BananaClientScreen.Colors c) {
		String code = Online.code();
		Rank rank = Rank.yours();
		boolean linked = rank != Rank.NONE;
		Ui.card(x, y, w, LINK, 12, c.card(), Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), code.isEmpty() ? 0F : 0.6F)));
		Ui.round(x + 12, y + 14, 34, 34, 11, c.tile());
		Ui.photo(NameLogo.picture(rank), x + 20, y + 22, 18, 18, 0);
		String button = code.isEmpty() ? linked ? "Link again" : "Link Discord" : "Copy";
		float right = this.screen.pill("client.friends.link", Component.literal(button), x + w - 12, y + 13, code.isEmpty() && !linked, c, () -> {
			if (Online.code().isEmpty()) {
				Online.askCode();
			} else {
				Minecraft.getInstance().keyboardHandler.setClipboard("/link code:" + Online.code());
				Toasts.show("chat", "Copied", "Paste it in our Discord and press Enter", Toasts.Sound.NONE);
			}
		});
		float textW = right - x - 58 - 10;
		String title = code.isEmpty() ? linked ? "Discord is linked: " + rank.title : "Link your Discord" : "Type /link " + code;
		String text = code.isEmpty() ? linked ? "Your role decides your banana, cape and colors" : "Boosters and staff get their own banana, cape and colors"
			: "In our Discord, in the next " + Online.codeMinutes() + " minutes";
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(title), textW), x + 58, y + LINK / 2 - 9, c.text());
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(text), textW), x + 58, y + LINK / 2 + 11, c.muted());
	}

	private void drawDelete(float x, float y, float w, BananaClientScreen.Colors c) {
		boolean asking = Util.getMillis() < this.deleteUntil;
		String name = Online.deleting() ? "Deleting..." : asking ? "Click again to delete" : "Delete my online data";
		float start = this.screen.pill("client.friends.delete", Component.literal(name), x + w, y + 12, false, c, () -> {
			if (Util.getMillis() < this.deleteUntil) {
				this.deleteUntil = 0;
				Online.deleteData();
			} else {
				this.deleteUntil = Util.getMillis() + SURE_TIME;
			}
		});
		Component text = Component.literal(asking ? "Friends, messages and giveaways, for good" : "Also turns online off. For your role, type /unlink in Discord");
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, text, start - x - 16), x + 4, y + 30, c.muted());
	}

	private void fade(long now, int order) {
		Ui.opacity(this.screen.opacity * this.screen.appeared(now, Math.min(order, 12)));
	}

	// --- shared with the giveaways ---

	/** How high {@link #drawState} is. */
	static final float STATE = 180;

	/** Says in words why there is nothing to see here. */
	static void drawState(BananaClientScreen screen, String id, float x, float y, float w, BananaClientScreen.Colors c) {
		Online.State state = Online.state();
		drawEmpty(state == Online.State.NOT_SET_UP ? "hourglass" : state == Online.State.NO_KEY ? "lock" : "wifi", state.title, Online.why(), x, y, w, 120, c);
		boolean off = state == Online.State.OFF;
		if (off || state == Online.State.LOST || state == Online.State.NO_KEY || state == Online.State.REFUSED) {
			Component name = Component.literal(off ? "Go online" : "Try again");
			screen.pill(id + ".state", name, x + w / 2 + Ui.textWidth(Ui.Type.STRONG, name) / 2 + 16, y + 126, off, c, off ? OnlineAsk::open : Online::retry);
		}
	}

	static void drawEmpty(String symbol, String title, String text, float x, float y, float w, float h, BananaClientScreen.Colors c) {
		float middle = y + h / 2;
		Ui.symbol(symbol, x + w / 2 - 16, middle - 42, 32, Ui.fade(c.muted(), 0.7F));
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(title), w), x + w / 2, middle + 10, c.text());
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(text), w), x + w / 2, middle + 31, c.muted());
	}

	static void drawDot(float x, float y, boolean on, BananaClientScreen.Colors c, long now) {
		if (on) {
			float beat = now % 1800 / 1800F;
			Ui.round(x - 5 * beat, y - 5 * beat, 10 + 10 * beat, 10 + 10 * beat, 5 + 5 * beat, Ui.alpha(GREEN, 0.5F * (1F - beat)));
		}
		Ui.round(x, y, 10, 10, 5, on ? GREEN : Ui.over(c.card(), Ui.fade(c.muted(), 0.7F)));
	}

	// --- the switch ---

	private void drawSwitch(float x, float y, float w, BananaClientScreen.Colors c, long now) {
		boolean wanted = Online.wanted();
		float glow = this.screen.button("client.friends.online", Component.literal("Online"), x, y, w, SWITCH, () -> {
			if (Online.wasAsked()) {
				Online.want(!Online.wanted());
			} else {
				OnlineAsk.open();
			}
		});
		float slide = this.screen.spring("on.online", wanted ? 1F : 0F);
		float lit = Math.max(0F, Math.min(1F, slide));
		float infoX = x + w - 56 - 12 - 30;
		float info = this.screen.button("client.friends.info", Component.literal("What is shared?"), infoX, y + SWITCH / 2 - 15, 30, 30, OnlineAsk::open);
		float appeared = this.screen.appeared(now, 1);
		Ui.opacity(this.screen.opacity * appeared);
		y += (1F - appeared) * 22 - 2 * glow;
		if (glow > 0.02F || lit > 0.02F) {
			Ui.glow(x, y + 2, w, SWITCH, 12, 8 + 6 * glow, Ui.alpha(HudRenderer.YELLOW, 0.1F * lit + 0.14F * glow));
		}
		int fill = Ui.over(Ui.over(c.card(), Ui.alpha(HudRenderer.YELLOW, lit * (ClientSettings.light ? 0.22F : 0.09F))), Ui.alpha(c.text(), 0.04F * glow));
		Ui.card(x, y, w, SWITCH, 12, fill, Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), 0.65F * lit + 0.2F * glow)));
		drawDot(x + 18, y + SWITCH / 2 - 5, Online.connected(), c, now);
		float textW = infoX - x - 40 - 8;
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(Online.state().title), textW), x + 40, y + SWITCH / 2 - 9, c.text());
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(this.screen.isHovered("client.friends.info") ? "See what is shared" : Online.why()), textW), x + 40, y + SWITCH / 2 + 11, c.muted());
		Ui.round(infoX, y + SWITCH / 2 - 15, 30, 30, 9, Ui.over(c.tile(), Ui.alpha(c.text(), 0.12F * info)));
		Ui.symbol("eye", infoX + 7, y + SWITCH / 2 - 8, 16, Ui.over(c.muted(), Ui.alpha(c.text(), info)));
		BananaClientScreen.drawToggle(x + w - 56, y + SWITCH / 2 - 11, slide, glow);
	}

	// --- the lists ---

	/** @param kind 0 for players who asked you, 1 for friends and 2 for players you asked */
	private float drawSection(String title, List<Online.Friend> list, int kind, float x, float y, float w, float pageY, float pageH, int order, BananaClientScreen.Colors c, long now) {
		if (list.isEmpty()) {
			return y;
		}
		String shown = title;
		if (kind == 1) {
			int on = 0;
			for (Online.Friend friend : list) {
				on += friend.online() ? 1 : 0;
			}
			shown = title + ", " + on + " of " + list.size() + " online";
		}
		this.fade(now, order);
		Ui.text(Ui.Type.CAPTION, Component.literal(shown), x + 4, y + 9, c.muted());
		y += HEADING;
		for (int i = 0; i < list.size(); i++) {
			if (y + ROW > pageY - 20 && y < pageY + pageH + 20) {
				this.drawFriend(list.get(i), kind, x, y, w, this.screen.appeared(now, Math.min(order + i, 12)), c, now);
			}
			y += ROW + GAP;
		}
		return y;
	}

	private void drawFriend(Online.Friend friend, int kind, float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now) {
		UUID player = friend.uuid();
		String id = "client.friends." + kind + "." + player;
		boolean online = kind == 1 && friend.online();
		Ui.opacity(this.screen.opacity * appeared);
		y += (1F - appeared) * 22;
		if (online) {
			Ui.glow(x, y + 2, w, ROW, 12, 8, Ui.alpha(HudRenderer.YELLOW, 0.08F));
		}
		int fill = online ? Ui.over(c.card(), Ui.alpha(HudRenderer.YELLOW, ClientSettings.light ? 0.16F : 0.06F)) : c.card();
		Ui.card(x, y, w, ROW, 12, fill, Ui.over(Ui.over(c.window(), c.line()), Ui.alpha(c.accent(), online ? 0.4F : 0F)));

		int[] tile = TILES[Math.floorMod(player.hashCode(), TILES.length)];
		float tileY = y + (ROW - 34) / 2;
		float strength = kind == 1 && !online ? 0.45F : 1F;
		Ui.gradient(x + 12, tileY, 34, 34, 11, Ui.fade(tile[0], strength), Ui.fade(tile[1], strength));
		String letter = friend.name().substring(0, friend.name().offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
		Ui.centered(Ui.Type.STRONG, Component.literal(letter), x + 29, tileY + 17, strength < 1F ? c.text() : BananaClientScreen.DARK_TEXT);
		if (kind == 1) {
			drawDot(x + 39, tileY + 26, online, c, now);
		}

		float right = x + w - 12;
		float buttonY = y + (ROW - 36) / 2;
		if (kind == 0) {
			right = this.screen.pill(id + ".yes", Component.literal("Accept"), right, buttonY, true, c, () -> Online.acceptFriend(player));
			right = this.screen.pill(id + ".no", Component.literal("Decline"), right - 8, buttonY, false, c, () -> Online.declineFriend(player));
		} else if (kind == 1 && player.equals(this.sure) && Util.getMillis() < this.sureUntil) {
			right = this.screen.pill(id + ".remove", Component.literal("Click to remove"), right, buttonY, false, c, () -> {
				this.sure = null;
				Online.removeFriend(player);
			});
		} else {
			right -= 30;
			float glow = this.screen.button(id + ".remove", Component.literal(kind == 1 ? "Remove " + friend.name() : "Take back the request"), right, y + ROW / 2 - 15, 30, 30, () -> {
				if (kind == 1) {
					this.sure = player;
					this.sureUntil = Util.getMillis() + SURE_TIME;
				} else {
					Online.removeFriend(player);
				}
			});
			Ui.round(right, y + ROW / 2 - 15, 30, 30, 9, Ui.alpha(c.text(), 0.1F * glow));
			Ui.symbol("close", right + 8, y + ROW / 2 - 7, 14, Ui.over(c.muted(), Ui.alpha(c.text(), glow)));
		}
		float textW = right - x - 58 - 8;
		String text = kind == 0 ? "Wants to be your friend" : kind == 2 ? "Didn't answer yet" : online ? "Online" : "Offline";
		Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(friend.name()), textW), x + 58, y + ROW / 2 - 9, kind == 1 && !online ? c.muted() : c.text());
		Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(text), textW), x + 58, y + ROW / 2 + 10, online ? GREEN : c.muted());
	}
}

package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.HudRenderer;
import com.bananaos.client.LiveChat;
import com.bananaos.client.NameLogo;
import com.bananaos.client.Online;
import com.bananaos.client.Rank;
import com.bananaos.client.Settings;
import com.bananaos.client.Toasts;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/** Everyone with Banana Client can talk here, wherever they play. */
final class ChatPage extends Page {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
	private static final String[] RULES = {
		"Be nice. No insults, no hate and no spam",
		"Never write your real name, where you live, passwords or anything else that is private",
		"No links and no ads",
		"Our staff can delete messages and mute players",
	};
	private static final String SHARED = "Everyone in the chat sees your Minecraft name, your role and what you write. Our server keeps messages for one day.";
	/** The bar at the top with how many are here. */
	private static final float BAR = 42;
	private static final float LINE = 18;
	private static final float TOP = 22;
	private static final float GAP = 6;
	private static final float FORM = 60;

	private record Lines(float width, List<Component> lines, String time) {
	}

	private final Field text = new Field("client.chat.text", LiveChat.LONGEST);
	/** The messages broken into lines, by their number. */
	private final Map<Long, Lines> lines = new HashMap<>();
	/** The message that was clicked, or -1. */
	private long picked = -1;

	ChatPage(BananaClientScreen screen) {
		super(screen);
		this.text.enter = () -> {
			this.send();
			// The next one can follow right away.
			this.screen.type(this.text);
		};
	}

	private void send() {
		if (!this.text.text.isBlank()) {
			LiveChat.say(this.text.text.trim());
			this.text.text = "";
			this.screen.scrollToEnd();
		}
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		if (!Online.connected()) {
			this.screen.startScroll(x, y, w, h, FriendsPage.STATE + 24);
			Ui.opacity(this.screen.opacity * this.screen.appeared(now, 1));
			FriendsPage.drawState(this.screen, "client.chat", x + 12, y + 12 - this.screen.scroll, w - 24, c);
			this.screen.endScroll(x, y, w, h, c);
		} else if (!LiveChat.wanted()) {
			this.drawRules(x, y, w, h, c, now);
		} else if (!LiveChat.joined()) {
			Ui.opacity(this.screen.opacity * this.screen.appeared(now, 1));
			FriendsPage.drawEmpty("hourglass", "Joining the chat...", "If this takes long, your name couldn't be checked. Restart Minecraft and try again", x + 12, y + 12, w - 24, 150, c);
		} else {
			this.drawChat(x, y, w, h, c, now);
		}
	}

	private void drawRules(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		float inner = w - 64;
		float rules = 0;
		for (String rule : RULES) {
			rules += Toasts.wrap(Ui.Type.BODY, rule, inner - 18, 4).size() * 19 + 5;
		}
		List<Component> shared = Toasts.wrap(Ui.Type.CAPTION, SHARED, inner, 6);
		float high = 70 + rules + shared.size() * 16 + 70;
		this.screen.startScroll(x, y, w, h, high + 24);
		Ui.opacity(this.screen.opacity * this.screen.appeared(now, 1));
		float left = x + 12;
		float top = y + 12 - this.screen.scroll;
		Ui.card(left, top, w - 24, high, 12, c.card(), c.line());
		Ui.symbol("chat", left + 20, top + 22, 24, c.accent());
		Ui.text(Ui.Type.SUBTITLE, Component.literal("Before you join"), left + 54, top + 34, c.text());
		float lineY = top + 72;
		for (String rule : RULES) {
			Ui.round(left + 21, lineY - 2.5F, 6, 6, 3, HudRenderer.ORANGE);
			for (Component line : Toasts.wrap(Ui.Type.BODY, rule, inner - 18, 4)) {
				Ui.text(Ui.Type.BODY, line, left + 38, lineY, c.text());
				lineY += 19;
			}
			lineY += 5;
		}
		for (Component line : shared) {
			Ui.text(Ui.Type.CAPTION, line, left + 20, lineY + 4, c.muted());
			lineY += 16;
		}
		this.screen.pill("client.chat.join", Component.literal("Join the chat"), left + w - 24 - 20, top + high - 54, true, c, () -> LiveChat.want(true));
		this.screen.endScroll(x, y, w, h, c);
	}

	private Lines lines(LiveChat.Message message, float width) {
		Lines known = this.lines.get(message.id());
		if (known == null || known.width != width) {
			known = new Lines(width, Toasts.wrap(Ui.Type.BODY, message.text(), width, 12), TIME.format(Instant.ofEpochMilli(message.at()).atZone(ZoneId.systemDefault())));
			this.lines.put(message.id(), known);
		}
		return known;
	}

	private static float height(Lines lines, boolean first, boolean picked) {
		return (first ? TOP : 0) + lines.lines.size() * LINE + 8 + (picked ? 44 : 0);
	}

	private static int color(Rank rank, BananaClientScreen.Colors c) {
		return switch (rank) {
			case OWNER -> 0xFFFFB800;
			case STAFF -> 0xFF4FC3F7;
			case BOOSTER -> 0xFFC583FF;
			case TESTER -> 0xFF7ED957;
			default -> c.accent();
		};
	}

	/** Whether it stands under a name of its own, and not under the one before. */
	private static boolean isFirst(List<LiveChat.Message> all, int at) {
		return at == 0 || !all.get(at - 1).player().equals(all.get(at).player()) || all.get(at).at() - all.get(at - 1).at() > 300_000;
	}

	private void drawChat(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		LiveChat.seen();
		List<LiveChat.Message> all = LiveChat.messages();
		if (this.lines.size() > 500) {
			this.lines.clear();
		}
		float width = w - 24 - 28;
		float content = GAP;
		for (int i = 0; i < all.size(); i++) {
			content += height(this.lines(all.get(i), width), isFirst(all, i), all.get(i).id() == this.picked) + (isFirst(all, i) ? GAP : 0);
		}
		float listY = y + BAR;
		float listH = h - FORM - BAR;
		this.screen.keepEnd();
		this.screen.startScroll(x, listY, w, listH, content);
		float top = listY - this.screen.scroll;
		if (all.isEmpty()) {
			Ui.opacity(this.screen.opacity * this.screen.appeared(now, 2));
			FriendsPage.drawEmpty("chat", "Nobody wrote anything yet", "Say hi!", x + 12, listY, w - 24, 150, c);
		}
		for (int i = 0; i < all.size(); i++) {
			LiveChat.Message message = all.get(i);
			boolean first = isFirst(all, i);
			boolean open = message.id() == this.picked;
			Lines shown = this.lines(message, width);
			float high = height(shown, first, open);
			top += first ? GAP : 0;
			if (top + high > listY - 10 && top < listY + listH + 10) {
				this.drawMessage(message, shown, first, open, x + 12, top, w - 24, high, c);
			}
			top += high;
		}
		this.screen.endScroll(x, listY, w, listH, c);

		// How many are here, above the messages.
		String here = LiveChat.count() == 1 ? "Only you are here" : LiveChat.count() + " are here";
		Ui.opacity(this.screen.opacity);
		Ui.card(x + 8, y + 7, w - 16, 30, 10, 0xFF000000 | Ui.over(c.window(), c.card()), c.line());
		Ui.round(x + 20, y + 18, 8, 8, 4, FriendsPage.GREEN);
		Ui.text(Ui.Type.CAPTION, Component.literal(here), x + 36, y + 22, c.text());
		float right = this.small("client.chat.leave", "Leave", x + w - 16, y + 22, c, () -> LiveChat.want(false));
		String how = switch (Settings.CHAT_SHOW.chosen()) {
			case 1 -> "Shown as small messages";
			case 2 -> "Shown in Minecraft's chat";
			default -> "Shown only here";
		};
		right = this.small("client.chat.show", how, right - 8, y + 22, c, () -> {
			Settings.CHAT_SHOW.set((Settings.CHAT_SHOW.chosen() + 1) % Settings.CHAT_SHOW.choices.length);
			ClientSettings.save();
		});
		if (LiveChat.blocked() > 0) {
			this.small("client.chat.blocked", "Unblock " + LiveChat.blocked(), right - 8, y + 22, c, LiveChat::unblockAll);
		}

		String problem = LiveChat.problem();
		float formY = y + h - 48;
		if (!problem.isEmpty()) {
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(problem), w - 40), x + 16, formY - 9, 0xFFE5484D);
		}
		float buttonW = Ui.textWidth(Ui.Type.STRONG, Component.literal("Send")) + 32;
		this.screen.drawField(this.text, "Say something to everyone", x + 12, formY, w - 24 - buttonW - 8, c, now);
		this.screen.pill("client.chat.send", Component.literal("Send"), x + w - 12, formY, true, c, this::send);
	}

	/** A button that is only text. Returns where it starts. */
	private float small(String id, String name, float right, float middle, BananaClientScreen.Colors c, Runnable click) {
		Component text = Component.literal(name);
		float w = Ui.textWidth(Ui.Type.CAPTION, text) + 16;
		float glow = this.screen.button(id, text, right - w, middle - 11, w, 22, click);
		Ui.round(right - w, middle - 11, w, 22, 7, Ui.over(c.tile(), Ui.alpha(c.text(), 0.12F * glow)));
		Ui.centered(Ui.Type.CAPTION, text, right - w / 2, middle, Ui.over(c.muted(), Ui.alpha(c.text(), glow)));
		return right - w;
	}

	private void drawMessage(LiveChat.Message message, Lines shown, boolean first, boolean open, float x, float y, float w, float h, BananaClientScreen.Colors c) {
		float glow = this.screen.button("client.chat." + message.id(), Component.literal(message.name() + ": " + message.text()), x, y, w, h - (open ? 44 : 0), () -> this.picked = open ? -1 : message.id());
		if (glow > 0.02F || open) {
			Ui.round(x, y, w, h, 9, Ui.alpha(c.text(), 0.05F * Math.max(glow, open ? 1F : 0F)));
		}
		float textY = y + 4;
		if (first) {
			Ui.text(Ui.Type.STRONG, Component.literal(message.name()), x + 32, y + 12, color(message.rank(), c));
			Ui.photo(NameLogo.picture(message.rank()), x + 11, y + 4, 16, 16, 0);
			float after = x + 32 + Ui.textWidth(Ui.Type.STRONG, Component.literal(message.name())) + 8;
			Ui.text(Ui.Type.CAPTION, Component.literal(message.rank().ordinal() > Rank.MEMBER.ordinal() ? message.rank().title + ", " + shown.time : shown.time), after, y + 12, c.muted());
			textY += TOP;
		}
		for (Component line : shown.lines) {
			Ui.text(Ui.Type.BODY, line, x + 14, textY + LINE / 2 - 1, c.text());
			textY += LINE;
		}
		if (!open) {
			return;
		}
		float right = x + w - 8;
		float middle = y + h - 22;
		if (!message.isYours()) {
			right = this.small("client.chat.block", "Block", right, middle, c, () -> {
				LiveChat.block(message);
				this.picked = -1;
			}) - 6;
			right = this.small("client.chat.report", "Report", right, middle, c, () -> {
				LiveChat.report(message);
				this.picked = -1;
			}) - 6;
			right = this.small("client.chat.friend", "Add friend", right, middle, c, () -> {
				Online.addFriend(message.name());
				this.picked = -1;
			}) - 6;
		}
		if (Online.staff()) {
			right = this.small("client.chat.delete", "Delete", right, middle, c, () -> {
				LiveChat.delete(message);
				this.picked = -1;
			}) - 6;
			if (!message.isYours()) {
				right = this.small("client.chat.mute", "Mute 1 h", right, middle, c, () -> {
					LiveChat.mute(message, 60);
					this.picked = -1;
				}) - 6;
				this.small("client.chat.unmute", "Unmute", right, middle, c, () -> {
					LiveChat.mute(message, 0);
					this.picked = -1;
				});
			}
		}
	}
}

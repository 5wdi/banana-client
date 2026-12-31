package com.bananaos.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** The chat of everyone with Banana Client, wherever they play. It is off until the player agreed to its rules. */
public final class LiveChat {
	public record Message(long id, UUID player, String name, Rank rank, String text, long at) {
		public boolean isYours() {
			return Looks.isYou(this.player);
		}
	}

	private static final int MOST = 200;
	public static final int LONGEST = 200;

	private static final List<Message> MESSAGES = new ArrayList<>();
	private static final Set<UUID> BLOCKED = new HashSet<>();
	private static String blockedText = "";
	private static boolean joined;
	private static int count;
	private static int unread;
	private static long mutedUntil;
	/** Why the last message wasn't sent, and until when to show that. */
	private static String problem = "";
	private static long problemUntil;
	/** When the page was drawn last, as nothing is unread while you look at it. */
	private static long seenAt;

	private LiveChat() {
	}

	/** Whether you said yes to the rules and didn't leave again. */
	public static boolean wanted() {
		return ClientSettings.pick("live_chat").equals("yes");
	}

	public static void want(boolean yes) {
		ClientSettings.pick("live_chat", yes ? "yes" : "no");
		if (yes) {
			join();
		} else {
			Online.send(Online.message("chat.leave"));
			left();
		}
	}

	/** Whether the server let you in. */
	public static boolean joined() {
		return joined;
	}

	/** How many are in it right now. */
	public static int count() {
		return count;
	}

	public static int unread() {
		return unread;
	}

	/** The oldest one first, without those you blocked. */
	public static List<Message> messages() {
		readBlocked();
		return BLOCKED.isEmpty() ? List.copyOf(MESSAGES) : MESSAGES.stream().filter(message -> !BLOCKED.contains(message.player)).toList();
	}

	/** What to tell the player instead of sending, or empty. */
	public static String problem() {
		if (System.currentTimeMillis() < problemUntil) {
			return problem;
		}
		long left = mutedUntil - System.currentTimeMillis();
		return left > 0 ? "You can only read for " + (left / 60_000 + 1) + " more minutes" : "";
	}

	/** The page is open. */
	public static void seen() {
		unread = 0;
		seenAt = System.currentTimeMillis();
	}

	public static void say(String text) {
		if (joined && !text.isBlank()) {
			JsonObject message = Online.message("chat.say");
			message.addProperty("text", text);
			Online.send(message);
		}
	}

	private static void about(String type, Message about) {
		JsonObject message = Online.message(type);
		message.addProperty("id", about.id);
		Online.send(message);
	}

	public static void report(Message message) {
		about("chat.report", message);
	}

	/** For the staff. */
	public static void delete(Message message) {
		about("chat.delete", message);
	}

	/** For the staff. 0 minutes takes it back. */
	public static void mute(Message about, int minutes) {
		JsonObject message = Online.message("chat.mute");
		message.addProperty("uuid", about.player.toString());
		message.addProperty("minutes", minutes);
		Online.send(message);
	}

	/** Never shows anything of that player again. */
	public static void block(Message message) {
		readBlocked();
		if (BLOCKED.size() < 500 && BLOCKED.add(message.player)) {
			writeBlocked();
			Toasts.show("chat", "You blocked " + message.name, "You don't see what they write anymore", Toasts.Sound.NONE);
		}
	}

	public static int blocked() {
		readBlocked();
		return BLOCKED.size();
	}

	public static void unblockAll() {
		BLOCKED.clear();
		writeBlocked();
	}

	private static void writeBlocked() {
		blockedText = String.join(",", BLOCKED.stream().map(UUID::toString).toList());
		ClientSettings.pick("chat_blocked", blockedText);
	}

	private static void readBlocked() {
		String saved = ClientSettings.pick("chat_blocked");
		if (!saved.equals(blockedText)) {
			blockedText = saved;
			BLOCKED.clear();
			for (String each : saved.split(",")) {
				if (each.length() == 36) {
					try {
						BLOCKED.add(UUID.fromString(each));
					} catch (IllegalArgumentException e) {
						// Somebody changed the file.
					}
				}
			}
		}
	}

	// --- from the server ---

	/** Going online also joins the chat, for those who want it. */
	static void join() {
		if (wanted()) {
			Online.send(Online.message("chat.join"));
		}
	}

	static void left() {
		joined = false;
		count = 0;
		unread = 0;
		mutedUntil = 0;
		problemUntil = 0;
		MESSAGES.clear();
	}

	static void hear(String type, JsonObject message) {
		switch (type) {
			case "chat.log" -> {
				joined = true;
				mutedUntil = message.has("until") ? message.get("until").getAsLong() : 0;
				MESSAGES.clear();
				for (JsonElement each : message.getAsJsonArray("list")) {
					add(read(each.getAsJsonObject()));
				}
			}
			case "chat" -> {
				if (joined) {
					Message fresh = read(message);
					add(fresh);
					show(fresh);
				}
			}
			case "chat.count" -> count = Math.max(0, message.get("count").getAsInt());
			case "chat.gone" -> {
				long id = message.get("id").getAsLong();
				MESSAGES.removeIf(each -> each.id == id);
			}
			case "chat.muted" -> mutedUntil = message.get("until").getAsLong();
			case "chat.no" -> {
				problem = Online.clean(message.get("why").getAsString(), 120);
				problemUntil = System.currentTimeMillis() + 4000;
			}
			default -> {
			}
		}
	}

	private static void add(Message message) {
		MESSAGES.add(message);
		if (MESSAGES.size() > MOST) {
			MESSAGES.removeFirst();
		}
	}

	private static Message read(JsonObject json) {
		String text = Online.clean(json.get("text").getAsString(), LONGEST);
		String name = Online.clean(json.get("name").getAsString(), 25);
		if (text.isBlank() || name.isBlank()) {
			throw new IllegalArgumentException("Nothing in it");
		}
		return new Message(json.get("id").getAsLong(), UUID.fromString(json.get("uuid").getAsString()), name, Rank.byName(json.get("rank").getAsString()), text, json.get("at").getAsLong());
	}

	/** Tells you about a new message while the page isn't open. */
	private static void show(Message message) {
		readBlocked();
		if (message.isYours() || BLOCKED.contains(message.player) || System.currentTimeMillis() - seenAt < 500) {
			return;
		}
		unread++;
		switch (Settings.CHAT_SHOW.chosen()) {
			case 1 -> Toasts.show("chat", message.name, message.text, Toasts.Sound.NONE);
			case 2 -> Compat.chat(Component.empty().append(NameLogo.of(message.rank)).append(Component.literal(message.name).withStyle(style -> style.withColor(HudRenderer.YELLOW & 0xFFFFFF)))
				.append(Component.literal(": " + message.text).withStyle(ChatFormatting.WHITE)));
			default -> {
			}
		}
	}
}

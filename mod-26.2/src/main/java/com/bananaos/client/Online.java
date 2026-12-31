package com.bananaos.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Friends, giveaways and what others wear. All of it lives on Banana Client's own server, and nothing at all is sent
 * before the player said yes to it. Everything in here happens on the game's thread; {@link OnlineLink} does the rest.
 */
public final class Online {
	/** How it is going, in words for the player. */
	public enum State {
		OFF("Online is off", "Turn it on for friends, giveaways and showing your cosmetics"),
		CONNECTING("Connecting...", "This only takes a moment"),
		ON("You are online", "Players around you with Banana Client can see your cosmetics"),
		NOT_SET_UP("The online part isn't set up yet", "It starts by itself when it is ready"),
		LOST("Can't reach the online part", "It tries again by itself"),
		NO_KEY("Your account can't go online", "It needs a real Minecraft account that is allowed to chat"),
		REFUSED("The online part said no", "Press Try again when you want to go online"),
		BROKEN("The online part stopped working", "Start the game again to use it");

		public final String title;
		public final String text;

		State(String title, String text) {
			this.title = title;
			this.text = text;
		}
	}

	public record Friend(UUID uuid, String name, boolean online) {
	}

	/** @param ends when the winners are picked, in milliseconds since 1970 */
	public record Giveaway(String id, String prize, String host, long ends, int winners, int entries, boolean joined, boolean done, List<String> won) {
	}

	private static final int MOST_AROUND = 200;
	private static final int MOST_FRIENDS = 500;
	private static final int MOST_GIVEAWAYS = 50;
	private static final int LONGEST_NAME = 25;
	private static final long LOOKS_PAUSE = 250;
	private static final long WATCH_PAUSE = 3000;
	/** Sent again this often without a change, as the server only takes so many new players at once. */
	private static final long WATCH_AGAIN = 30_000;
	private static final long DELETE_TIME = 15_000;
	/** A friend with a bad connection shouldn't show up again and again. */
	private static final long FRIEND_PAUSE = 60_000;

	@Nullable
	private static OnlineLink link;
	/** 0 for nothing, 1 for only the Discord number and 2 for everything. */
	private static int mode;
	private static State state = State.OFF;
	private static String why = "";
	private static boolean admin;
	private static boolean staff;
	/** What to type in Discord to link the account, and until when that works. */
	private static String code = "";
	private static long codeUntil;
	private static boolean discordKnown;

	private static List<Friend> friends = List.of();
	private static List<Friend> requests = List.of();
	private static List<Friend> asked = List.of();
	private static List<Giveaway> giveaways = List.of();
	private static final Map<UUID, Looks> LOOKS = new HashMap<>();

	// What the server was told last.
	@Nullable
	private static Looks sent;
	private static long sentAt;
	/** Null when it wasn't told yet since the last welcome. */
	@Nullable
	private static Set<UUID> watched;
	private static long watchedAt;
	private static long watchAt;
	@Nullable
	private static ClientPacketListener server;
	private static int ticks;
	/** When the server was asked to delete everything, or 0. */
	private static long deletingSince;

	// What there already was a message about since the game started.
	private static boolean greeted;
	private static final Set<UUID> SEEN_REQUESTS = new HashSet<>();
	private static final Set<String> SEEN_GIVEAWAYS = new HashSet<>();
	private static final Set<String> WON = new HashSet<>();
	private static final Map<UUID, Long> SEEN_FRIENDS = new HashMap<>();

	private Online() {
	}

	// --- for the rest of the mod ---

	/** What a player wears who is online with Banana Client, or null. */
	@Nullable
	public static Looks looks(UUID player) {
		return LOOKS.get(player);
	}

	/** Whether that player is using Banana Client right now, as far as we know. True for yourself. */
	public static boolean uses(UUID player) {
		return Looks.isYou(player) || LOOKS.containsKey(player);
	}

	/** Whether others can see your cosmetics right now. */
	public static boolean connected() {
		return state == State.ON;
	}

	public static State state() {
		return state;
	}

	/** A bit more about the state. */
	public static String why() {
		return why.isEmpty() ? state.text : why;
	}

	/** Whether the player was asked and said yes or no. */
	public static boolean wasAsked() {
		return !ClientSettings.pick("online").isEmpty();
	}

	/** Whether the player said yes. */
	public static boolean wanted() {
		return ClientSettings.pick("online").equals("yes");
	}

	public static void want(boolean yes) {
		ClientSettings.pick("online", yes ? "yes" : "no");
	}

	/** Starts over right now instead of waiting. */
	public static void retry() {
		if (state != State.BROKEN && state != State.ON && mode == 2) {
			start(2);
		}
	}

	/** Whether you may start giveaways. The server checks it again. */
	public static boolean admin() {
		return admin;
	}

	/** Whether you may look after the live chat. The server checks it again. */
	public static boolean staff() {
		return staff;
	}

	/** Asks for a code that links this account with Discord. */
	public static void askCode() {
		send(message("link.code"));
	}

	/** The code to type in Discord, or empty when there is none right now. */
	public static String code() {
		return System.currentTimeMillis() < codeUntil ? code : "";
	}

	/** Minutes the code still works. */
	public static int codeMinutes() {
		return (int) Math.max(1, (codeUntil - System.currentTimeMillis() + 59_999) / 60_000);
	}

	/** Those who are online come first. */
	public static List<Friend> friends() {
		return friends;
	}

	/** Players who want to be your friend. */
	public static List<Friend> requests() {
		return requests;
	}

	/** Players you asked, who didn't answer yet. */
	public static List<Friend> asked() {
		return asked;
	}

	public static List<Giveaway> giveaways() {
		return giveaways;
	}

	public static boolean youWon(Giveaway giveaway) {
		return giveaway.done && (WON.contains(giveaway.id) || giveaway.won.stream().anyMatch(Minecraft.getInstance().getUser().getName()::equalsIgnoreCase));
	}

	public static void addFriend(String name) {
		JsonObject message = message("friend.add");
		message.addProperty("name", name);
		send(message);
	}

	public static void acceptFriend(UUID player) {
		sendPlayer("friend.accept", player);
	}

	public static void declineFriend(UUID player) {
		sendPlayer("friend.decline", player);
	}

	/** Also takes back a request. */
	public static void removeFriend(UUID player) {
		sendPlayer("friend.remove", player);
	}

	public static void joinGiveaway(String id) {
		sendGiveaway("give.join", id);
	}

	public static void leaveGiveaway(String id) {
		sendGiveaway("give.leave", id);
	}

	public static void startGiveaway(String prize, int minutes, int winners) {
		JsonObject message = message("give.new");
		message.addProperty("prize", prize);
		message.addProperty("minutes", minutes);
		message.addProperty("winners", winners);
		send(message);
	}

	/** Picks the winners right now. */
	public static void endGiveaway(String id) {
		sendGiveaway("give.end", id);
	}

	public static void cancelGiveaway(String id) {
		sendGiveaway("give.cancel", id);
	}

	/** Asks the server to delete everything about you. Online is off afterwards, as going online would save your name again. */
	public static void deleteData() {
		if (state == State.ON && deletingSince == 0) {
			deletingSince = Util.getMillis();
			send(message("forget"));
		}
	}

	/** Whether the server is deleting your data right now. */
	public static boolean deleting() {
		return deletingSince != 0;
	}

	/** @param answer what the server said, or empty when it said nothing */
	private static void deleted(String answer) {
		deletingSince = 0;
		want(false);
		// Also when no menu is open that would do it on closing.
		ClientSettings.flush();
		if (answer.isEmpty()) {
			Toasts.show("people", "Your data may still be there", "The server didn't answer. Go online and try it again", Toasts.Sound.NONE);
		} else {
			Toasts.show("people", "Online is off now", answer, Toasts.Sound.NONE);
		}
	}

	// --- sending ---

	static JsonObject message(String type) {
		JsonObject message = new JsonObject();
		message.addProperty("t", type);
		return message;
	}

	private static void sendPlayer(String type, UUID player) {
		JsonObject message = message(type);
		message.addProperty("uuid", player.toString());
		send(message);
	}

	private static void sendGiveaway(String type, String id) {
		JsonObject message = message(type);
		message.addProperty("id", id);
		send(message);
	}

	static void send(JsonObject message) {
		if (link != null && state == State.ON) {
			link.send(message);
		}
	}

	// --- every tick ---

	/** Every game tick, also in the main menu. */
	static void tick() {
		if (state == State.BROKEN) {
			return;
		}
		try {
			if (deletingSince != 0 && Util.getMillis() - deletingSince > DELETE_TIME) {
				deleted("");
			}
			int wanted = wanted() ? 2 : wasAsked() && !discordKnown && Modules.DISCORD_STATUS.isOn() ? 1 : 0;
			if (wanted != mode) {
				start(wanted);
			}
			if (state == State.ON && deletingSince == 0) {
				share();
			}
		} catch (RuntimeException | LinkageError e) {
			ClientSettings.LOGGER.error("Banana Client: the online part stopped working", e);
			OnlineLink old = link;
			link = null;
			state = State.BROKEN;
			why = "";
			forget();
			if (old != null) {
				old.stop();
			}
		}
	}

	private static void start(int wanted) {
		if (deletingSince != 0) {
			// Turned off before the server answered.
			deleted("");
		}
		if (link != null) {
			link.stop();
			link = null;
		}
		mode = wanted;
		state = wanted == 2 ? State.CONNECTING : State.OFF;
		why = "";
		forget();
		if (wanted > 0) {
			link = new OnlineLink(wanted == 2);
			link.start();
		}
	}

	private static void forget() {
		admin = false;
		staff = false;
		codeUntil = 0;
		LiveChat.left();
		friends = List.of();
		requests = List.of();
		asked = List.of();
		giveaways = List.of();
		LOOKS.clear();
		sent = null;
		watched = null;
		watchAt = 0;
		server = null;
	}

	/** Tells the server what you wear and who is around you, when that changed. */
	private static void share() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		ClientPacketListener connection = minecraft.getConnection();
		long now = Util.getMillis();
		if (player == null || minecraft.level == null || connection == null) {
			server = null;
			watch(Set.of());
			return;
		}
		if (connection != server) {
			server = connection;
			watch(Set.of());
			// The list of players comes in a moment after joining.
			watchAt = now + 1000;
		}
		ticks++;
		if ((sent == null || ticks % 10 == 0) && now - sentAt >= LOOKS_PAUSE) {
			Looks mine = Looks.mine();
			if (!mine.equals(sent)) {
				JsonObject message = message("looks");
				message.add("looks", mine.toJson());
				send(message);
				sent = mine;
				sentAt = now;
			}
		}
		if (now >= watchAt) {
			watchAt = now + WATCH_PAUSE;
			watch(around(minecraft, player, connection));
		}
	}

	private static void watch(Set<UUID> players) {
		long now = Util.getMillis();
		if (!players.equals(watched) || !players.isEmpty() && now - watchedAt > WATCH_AGAIN) {
			watched = players;
			watchedAt = now;
			LOOKS.keySet().retainAll(players);
			JsonArray list = new JsonArray();
			players.forEach(player -> list.add(player.toString()));
			JsonObject message = message("watch");
			message.add("uuids", list);
			send(message);
		}
	}

	/** The players on this server with a real account, the nearest ones first when there are too many. */
	private static Set<UUID> around(Minecraft minecraft, LocalPlayer player, ClientPacketListener connection) {
		Set<UUID> found = new LinkedHashSet<>();
		List<Player> near = new ArrayList<>(minecraft.level.players());
		near.sort(Comparator.comparingDouble(player::distanceToSqr));
		for (Player each : near) {
			add(found, each.getUUID(), player);
		}
		for (PlayerInfo each : connection.getListedOnlinePlayers()) {
			add(found, each.getProfile().id(), player);
		}
		return found;
	}

	private static void add(Set<UUID> found, UUID id, LocalPlayer player) {
		// Other versions are bots, or made up by a server that doesn't check accounts.
		if (found.size() < MOST_AROUND && id.version() == 4 && !id.equals(player.getUUID()) && !id.equals(Minecraft.getInstance().getUser().getProfileId())) {
			found.add(id);
		}
	}

	// --- called by the connection, on the game's thread ---

	static void discord(String application) {
		discordKnown = !application.isEmpty();
		DiscordStatus.setApplication(application);
	}

	static void changed(OnlineLink from, State now, String text) {
		if (from != link || state == now && why.equals(text)) {
			return;
		}
		state = now;
		why = text;
		forget();
		if (deletingSince != 0) {
			deleted(now == State.REFUSED ? why() : "");
		}
	}

	/** A message from the server. It is never trusted: one that makes no sense is skipped. */
	static void hear(OnlineLink from, String type, JsonObject message) {
		if (from != link || state != State.ON) {
			return;
		}
		try {
			switch (type) {
				case "welcome" -> {
					heardRank(message);
					LiveChat.join();
				}
				case "rank" -> heardRank(message);
				case "linked" -> Toasts.show("star", "Discord is linked", "You are: " + Rank.byName(message.get("rank").getAsString()).title, Toasts.Sound.BIG);
				case "link.code" -> {
					String fresh = message.get("code").getAsString();
					if (fresh.matches("[A-Z0-9]{4,12}")) {
						code = fresh;
						codeUntil = System.currentTimeMillis() + Math.max(0, Math.min(3600, message.get("seconds").getAsInt())) * 1000L;
					}
				}
				case "chat", "chat.log", "chat.count", "chat.gone", "chat.muted", "chat.no" -> LiveChat.hear(type, message);
				case "looks" -> {
					UUID player = uuid(message);
					// Only players we asked about.
					if (watched != null && watched.contains(player)) {
						LOOKS.put(player, Looks.fromJson(message.getAsJsonObject("looks")));
					}
				}
				case "gone" -> LOOKS.remove(uuid(message));
				case "friends" -> heardFriends(message);
				case "friend.on" -> friendChanged(uuid(message), true);
				case "friend.off" -> friendChanged(uuid(message), false);
				case "note" -> {
					String text = clean(message.get("text").getAsString(), 160);
					if (!text.isBlank()) {
						Toasts.show("people", "Banana Client", text, Toasts.Sound.NONE);
					}
				}
				case "giveaways" -> heardGiveaways(message);
				case "give.won" -> {
					won(id(message), prize(message.get("prize").getAsString()));
				}
				default -> {
				}
			}
		} catch (RuntimeException e) {
			ClientSettings.LOGGER.debug("Banana Client: skipped a message that makes no sense", e);
		}
	}

	/** What you are in our Discord. A server from before 2.2.1 doesn't say anything about it. */
	private static void heardRank(JsonObject message) {
		admin = flag(message, "admin");
		staff = flag(message, "staff");
		if (message.has("rank")) {
			String rank = Rank.byName(message.get("rank").getAsString()).name();
			if (!ClientSettings.pick("rank").equals(rank)) {
				ClientSettings.pick("rank", rank);
			}
		}
	}

	private static void heardFriends(JsonObject message) {
		friends = sorted(list(message, "friends", MOST_FRIENDS, Online::friend));
		requests = List.copyOf(list(message, "incoming", MOST_FRIENDS, Online::friend));
		asked = List.copyOf(list(message, "outgoing", MOST_FRIENDS, Online::friend));

		// Kept in the settings, so it also works for whoever said yes while you were away.
		List<String> waited = List.of(ClientSettings.pick("asked").split(","));
		for (Friend friend : friends) {
			if (waited.contains(friend.uuid.toString())) {
				Toasts.show("people", friend.name + " is your friend now", friend.online ? "They said yes and are online" : "They said yes to you", Toasts.Sound.BIG);
				SEEN_FRIENDS.put(friend.uuid, Util.getMillis());
			}
		}
		String waiting = String.join(",", asked.stream().map(friend -> friend.uuid.toString()).toList());
		if (!waiting.equals(ClientSettings.pick("asked"))) {
			ClientSettings.pick("asked", waiting);
		}

		List<Friend> fresh = requests.stream().filter(friend -> !SEEN_REQUESTS.contains(friend.uuid)).toList();
		// So a request that is taken back and sent again shows up again.
		SEEN_REQUESTS.clear();
		requests.forEach(friend -> SEEN_REQUESTS.add(friend.uuid));
		if (fresh.size() == 1) {
			Toasts.show("people", "Friend request", fresh.getFirst().name + " wants to be your friend. Say yes in the Friends tab", Toasts.Sound.BIG);
		} else if (fresh.size() > 1) {
			Toasts.show("people", "Friend requests", fresh.size() + " players want to be your friend. Look in the Friends tab", Toasts.Sound.BIG);
		}
		if (!greeted) {
			greeted = true;
			List<Friend> on = friends.stream().filter(Friend::online).toList();
			on.forEach(friend -> SEEN_FRIENDS.put(friend.uuid, Util.getMillis()));
			if (!on.isEmpty()) {
				Toasts.show("people", on.size() == 1 ? on.getFirst().name + " is online" : on.size() + " friends are online", "", Toasts.Sound.SOFT);
			}
		}
	}

	private static List<Friend> sorted(List<Friend> list) {
		return list.stream().sorted(Comparator.comparing((Friend friend) -> !friend.online).thenComparing(friend -> friend.name.toLowerCase(Locale.ROOT))).toList();
	}

	private static void friendChanged(UUID player, boolean online) {
		Friend found = null;
		List<Friend> changed = new ArrayList<>();
		for (Friend friend : friends) {
			boolean same = friend.uuid.equals(player);
			found = same ? friend : found;
			changed.add(same ? new Friend(friend.uuid, friend.name, online) : friend);
		}
		if (found == null) {
			return;
		}
		friends = sorted(changed);
		long now = Util.getMillis();
		Long before = SEEN_FRIENDS.put(player, now);
		if (online && (before == null || now - before > FRIEND_PAUSE)) {
			Toasts.show("people", found.name + " is online", "Your friend just started playing", Toasts.Sound.SOFT);
		}
	}

	private static void won(String id, String prize) {
		if (WON.size() < 1000 && WON.add(id)) {
			Toasts.show("gift", "You won!", prize + ". Open a Giveaway Claim ticket in our Discord to get it", Toasts.Sound.BIG);
		}
	}

	private static void heardGiveaways(JsonObject message) {
		// Those that run come first, the next one to end on top; then the ones that ended last.
		giveaways = list(message, "list", MOST_GIVEAWAYS, Online::giveaway).stream().sorted(Comparator.comparing(Giveaway::done).thenComparing(giveaway -> giveaway.done ? -giveaway.ends : giveaway.ends)).toList();
		for (Giveaway giveaway : giveaways) {
			if (youWon(giveaway)) {
				// The message about it may have got lost.
				won(giveaway.id, giveaway.prize);
			}
			boolean fresh = SEEN_GIVEAWAYS.size() < 1000 && SEEN_GIVEAWAYS.add(giveaway.id);
			if (fresh && !giveaway.done && !giveaway.joined && !giveaway.host.equalsIgnoreCase(Minecraft.getInstance().getUser().getName())) {
				Toasts.show("gift", "New giveaway", giveaway.prize + ". Join it for free in the Giveaways tab", Toasts.Sound.SOFT);
			}
		}
	}

	// --- reading ---

	private static <T> List<T> list(JsonObject message, String name, int most, Function<JsonObject, T> read) {
		List<T> result = new ArrayList<>();
		if (message.has(name) && message.get(name).isJsonArray()) {
			for (JsonElement each : message.getAsJsonArray(name)) {
				if (result.size() >= most) {
					break;
				}
				try {
					result.add(read.apply(each.getAsJsonObject()));
				} catch (RuntimeException e) {
					// The others may be fine.
				}
			}
		}
		return result;
	}

	private static UUID uuid(JsonObject json) {
		String text = json.get("uuid").getAsString();
		if (text.length() != 36) {
			throw new IllegalArgumentException("Not a player");
		}
		return UUID.fromString(text);
	}

	private static String id(JsonObject json) {
		String id = json.get("id").getAsString();
		if (!id.matches("[A-Za-z0-9_-]{1,64}")) {
			throw new IllegalArgumentException("Not a giveaway");
		}
		return id;
	}

	private static String name(String text) {
		String name = clean(text, LONGEST_NAME);
		if (name.isBlank()) {
			throw new IllegalArgumentException("No name");
		}
		return name;
	}

	private static Friend friend(JsonObject json) {
		return new Friend(uuid(json), name(json.get("name").getAsString()), json.has("online") && json.get("online").getAsBoolean());
	}

	private static Giveaway giveaway(JsonObject json) {
		List<String> won = new ArrayList<>();
		if (json.has("won") && json.get("won").isJsonArray()) {
			for (JsonElement each : json.getAsJsonArray("won")) {
				if (won.size() < 100) {
					won.add(name(each.getAsString()));
				}
			}
		}
		return new Giveaway(id(json), prize(json.get("prize").getAsString()), name(json.get("host").getAsString()), json.get("ends").getAsLong(),
			Math.max(1, json.get("winners").getAsInt()), Math.max(0, json.get("entries").getAsInt()), flag(json, "joined"), flag(json, "done"), List.copyOf(won));
	}

	private static String prize(String text) {
		String prize = clean(text, 100);
		if (prize.isBlank()) {
			throw new IllegalArgumentException("No prize");
		}
		return prize;
	}

	private static boolean flag(JsonObject json, String name) {
		return json.has(name) && json.get(name).getAsBoolean();
	}

	/** Text from others without colour codes, line breaks and letters that can't be seen or turn the text around. */
	static String clean(String text, int longest) {
		StringBuilder result = new StringBuilder();
		int letters = 0;
		boolean code = false;
		for (int i = 0; i < text.length() && letters < longest; ) {
			int letter = text.codePointAt(i);
			i += Character.charCount(letter);
			if (code || letter == '\u00a7') {
				// The letter after it is part of the code.
				code = !code;
				continue;
			}
			switch (Character.getType(letter)) {
				case Character.CONTROL, Character.FORMAT, Character.SURROGATE, Character.PRIVATE_USE, Character.UNASSIGNED, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> {
				}
				default -> {
					result.appendCodePoint(letter);
					letters++;
				}
			}
		}
		return result.toString().strip();
	}
}

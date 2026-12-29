package com.bananaos.client;

import com.bananaos.BananaOs;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import org.jetbrains.annotations.Nullable;

/**
 * Shows on your Discord profile that you play with Banana Client, through the Discord app on this computer. The game
 * only says what to show; a thread of its own talks to Discord, so a slow answer never holds up the game.
 */
public final class DiscordStatus {
	private static final String PICTURE = "https://5wdi.github.io/banana-client/img/banana.png";
	private static final String INVITE = "https://discord.gg/bananaclient";
	private static final String PRIVATE = "On a private server";
	private static final long RETRY = 30_000;
	private static final long UPDATE = 15_000;
	private static final int LONGEST = 60;

	/** Endings and names of servers that run at somebody's home, or that only friends should find. */
	private static final Pattern HOME_ENDING = Pattern.compile("(^|\\.)(local|localhost|localdomain|lan|internal|intranet|home|corp|private|arpa|test|invalid|example|onion"
		// Names that follow a changing home address.
		+ "|ddns\\.net|duckdns\\.org|no-ip\\.(com|org|net|biz|info)|noip\\.(me|com|us)|hopto\\.(org|me)|zapto\\.org|sytes\\.net|servegame\\.(com|org)|serveminecraft\\.net|servehttp\\.com|serveftp\\.com|servebeer\\.com|myftp\\.(org|biz)|myvnc\\.com"
		+ "|redirectme\\.net|bounceme\\.net|viewdns\\.net|webhop\\.me|onthewifi\\.com|gotdns\\.(ch|com|org)|dyndns\\.[a-z.]+|dyn\\.com|dynu\\.(net|com)|dynv6\\.net|freeddns\\.org|mooo\\.com|afraid\\.org|chickenkiller\\.com|strangled\\.net"
		+ "|us\\.to|crabdance\\.com|ignorelist\\.com|jumpingcrab\\.com|twilightparadox\\.com|ddnss\\.(de|org)|spdns\\.(de|org|eu)|dedyn\\.io|selfhost\\.[a-z]+|goip\\.de|cloudns\\.[a-z]+|changeip\\.com"
		+ "|synology\\.me|diskstation\\.me|dscloud\\.(me|biz)|i234\\.me|myds\\.me|myqnapcloud\\.com|asuscomm\\.com|tplinkdns\\.com|mynetgear\\.com|fritz\\.box|myfritz\\.net|keenetic\\.[a-z]+|nip\\.io|sslip\\.io|xip\\.io"
		// Tunnels to a computer at home.
		+ "|ngrok\\.(io|app|dev|com)|ngrok-free\\.(app|dev)|playit\\.gg|ply\\.gg|joinmc\\.link|e4mc\\.link|essential\\.gg|feathermc\\.gg|jemnetworks\\.com|trycloudflare\\.com|loclx\\.io|localtonet\\.com|pinggy\\.(io|link|online)|bore\\.pub|serveo\\.net|ts\\.net"
		// Free or small servers for friends, where the name is all it takes to join.
		+ "|aternos\\.(me|org|host)|exaroton\\.(me|com)|minehut\\.gg|falixserver\\.net|falix\\.(me|gg)|mcserver\\.us|server\\.pro|minefort\\.com|mcsh\\.io|apexmc\\.co|ggservers\\.com|pebble\\.host|sparked\\.host|bisecthosting\\.com|shockbyte\\.com|nitrado\\.net|g-portal\\.game|realms\\.minecraft\\.net)$");
	private static final Pattern HOME_WORD = Pattern.compile("ddns|dyndns|duckdns|no-?ip\\.|ngrok|tunnel|aternos|e4mc|playit");
	/** An address written into a name, like the ones internet providers give to homes. */
	private static final Pattern NUMBERS = Pattern.compile("(^|[^0-9])[0-9]{1,3}([.-][0-9]{1,3}){3}([^0-9]|$)");
	private static final Pattern PUBLIC = Pattern.compile("([a-z0-9_]([a-z0-9_-]*[a-z0-9_])?\\.)+([a-z]{2,}|xn--[a-z0-9-]+)");

	/** What the profile should say. */
	private record Shown(String details, String state) {
	}

	private static volatile String application = "";
	@Nullable
	private static volatile Shown wanted;
	@Nullable
	private static Thread thread;
	private static int pause;
	private static boolean broken;

	private DiscordStatus() {
	}

	/** Which Discord application to show, from online.json. Without one nothing here does anything. */
	public static void setApplication(@Nullable String id) {
		application = id != null && id.matches("[0-9]{15,22}") ? id : "";
	}

	/** Every game tick, also in the main menu. */
	static void tick() {
		if (broken || --pause > 0) {
			return;
		}
		pause = 20;
		try {
			wanted = Modules.DISCORD_STATUS.isOn() && !application.isEmpty() ? new Shown("Playing Minecraft " + SharedConstants.getCurrentVersion().name(), place()) : null;
			if (wanted != null && thread == null) {
				thread = new Thread(new Talk(), "Banana Client Discord");
				thread.setDaemon(true);
				thread.start();
			}
		} catch (RuntimeException e) {
			broken = true;
			wanted = null;
			ClientSettings.LOGGER.warn("Banana Client: the Discord status is off until you restart", e);
		}
	}

	private static String place() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return "In the menu";
		}
		if (minecraft.hasSingleplayerServer()) {
			return "In a world";
		}
		if (Modules.DISCORD_SERVER.chosen() == 0) {
			return "On a server";
		}
		ServerData server = minecraft.getCurrentServer();
		if (server == null || server.isLan()) {
			return PRIVATE;
		}
		String name = server.isRealm() ? null : publicName(server.ip);
		return server.isRealm() ? "On a Realm" : name == null ? PRIVATE : "On " + name;
	}

	/** The name of a server everyone may know, without its port, or null when it could lead to somebody's home. */
	@Nullable
	static String publicName(@Nullable String address) {
		if (address == null) {
			return null;
		}
		String host = address.strip().toLowerCase(Locale.ROOT);
		int port = host.indexOf(':');
		if (port >= 0) {
			// More than one is an IPv6 address, and that is no name anyway.
			host = host.substring(0, port);
		}
		while (host.endsWith(".")) {
			host = host.substring(0, host.length() - 1);
		}
		if (host.length() > 253 || !PUBLIC.matcher(host).matches() || HOME_ENDING.matcher(host).find() || HOME_WORD.matcher(host).find() || NUMBERS.matcher(host).find()) {
			return null;
		}
		return host.length() > LONGEST ? host.substring(0, LONGEST) : host;
	}

	/** Everything that waits for Discord. */
	private static final class Talk implements Runnable {
		private final long started = ProcessHandle.current().info().startInstant().orElseGet(Instant::now).getEpochSecond();
		@Nullable
		private DiscordPipe pipe;
		private String connectedAs = "";
		@Nullable
		private Shown shown;
		private long nextTry;
		private long nextUpdate;
		private long nextPing;
		private boolean complained;

		@Override
		public void run() {
			while (true) {
				try {
					this.step(System.nanoTime() / 1_000_000);
				} catch (IOException | RuntimeException e) {
					// Discord was closed or doesn't want to; try again later without filling the log.
					ClientSettings.LOGGER.debug("Banana Client: no Discord status for now", e);
					this.hangUp();
				}
				try {
					Thread.sleep(1000);
				} catch (InterruptedException e) {
					this.hangUp();
					return;
				}
			}
		}

		private void step(long now) throws IOException {
			String application = DiscordStatus.application;
			Shown wanted = DiscordStatus.wanted;
			if (this.pipe != null && (wanted == null || !application.equals(this.connectedAs))) {
				this.nextTry = now + 3000;
				this.pipe.show(null);
				this.hangUp();
				return;
			}
			if (wanted == null || application.isEmpty()) {
				return;
			}
			if (this.pipe == null) {
				if (this.nextTry != 0 && now - this.nextTry < 0) {
					return;
				}
				this.nextTry = now + RETRY;
				this.pipe = DiscordPipe.open(application);
				if (this.pipe == null) {
					return;
				}
				this.connectedAs = application;
				this.nextPing = now + RETRY;
			}
			this.pipe.listen();
			if (!wanted.equals(this.shown) && (this.nextUpdate == 0 || now - this.nextUpdate >= 0)) {
				this.nextUpdate = now + UPDATE;
				String problem = this.pipe.show(this.activity(wanted));
				this.shown = wanted;
				if (problem != null && !this.complained) {
					this.complained = true;
					ClientSettings.LOGGER.info("Banana Client: Discord didn't take the status: {}", problem);
				}
			} else if (now - this.nextPing >= 0) {
				// Otherwise nobody would notice that Discord was restarted.
				this.nextPing = now + RETRY;
				this.pipe.ping();
			}
		}

		private void hangUp() {
			if (this.pipe != null) {
				this.pipe.close();
			}
			this.pipe = null;
			this.shown = null;
		}

		private JsonObject activity(Shown wanted) {
			JsonObject timestamps = new JsonObject();
			timestamps.addProperty("start", this.started);
			JsonObject assets = new JsonObject();
			assets.addProperty("large_image", PICTURE);
			assets.addProperty("large_text", "Banana Client " + BananaOs.version());
			JsonObject button = new JsonObject();
			button.addProperty("label", "Get Banana Client");
			button.addProperty("url", INVITE);
			JsonArray buttons = new JsonArray();
			buttons.add(button);
			JsonObject activity = new JsonObject();
			activity.addProperty("details", wanted.details);
			activity.addProperty("state", wanted.state);
			activity.add("timestamps", timestamps);
			activity.add("assets", assets);
			activity.add("buttons", buttons);
			return activity;
		}
	}
}

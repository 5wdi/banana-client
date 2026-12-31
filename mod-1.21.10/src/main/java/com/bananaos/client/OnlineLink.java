package com.bananaos.client;

import com.bananaos.BananaOs;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.properties.Property;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.Flow;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;
import org.jetbrains.annotations.Nullable;

/**
 * The connection to Banana Client's own server. It is only made after the player said yes, see {@link Online}.
 * Everything in here happens on one thread of its own; what comes in is handed over to the game's thread.
 *
 * <p>The player is proven with the key pair the game has for signing chat. The login token is never read.
 */
final class OnlineLink {
	private static final URI INFO = URI.create("https://5wdi.github.io/banana-client/online.json");
	private static final int BIGGEST_INFO = 4096;
	private static final int BIGGEST_MESSAGE = 256 * 1024;
	private static final int MOST_WAITING = 100;
	private static final long LOOK_AGAIN = 600_000;
	private static final long FIRST_PAUSE = 5_000;
	private static final long LONGEST_PAUSE = 300_000;
	private static final long STABLE = 60_000;
	private static final long PING = 30_000;
	private static final long SILENCE = 75_000;
	private static final long HELLO_TIME = 20_000;
	private static final String SIGNED = "bananaclient-online-v1\n";

	private static final ScheduledExecutorService THREAD = Executors.newSingleThreadScheduledExecutor(task -> {
		Thread thread = new Thread(task, "Banana Client online");
		thread.setDaemon(true);
		return thread;
	});

	/** Made on the thread when it is first needed, as that takes a moment. */
	private static final class Web {
		private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
	}

	private static boolean complained;

	/** False when only the number for the Discord status is wanted. */
	private final boolean connects;
	private volatile boolean stopped;

	// Only used on the thread.
	@Nullable
	private URI address;
	private long addressAt;
	private long pause = FIRST_PAUSE;
	@Nullable
	private ProfileKeyPair keys;
	private UUID uuid = new UUID(0, 0);
	private String name = "";
	@Nullable
	private Ears ears;
	@Nullable
	private ScheduledFuture<?> beat;
	@Nullable
	private ScheduledFuture<?> next;
	private final ArrayDeque<String> waiting = new ArrayDeque<>();
	private boolean sending;
	private boolean answered;
	private boolean welcomed;
	private long startedAt;
	private long pingedAt;

	OnlineLink(boolean connects) {
		this.connects = connects;
	}

	private static long now() {
		return System.nanoTime() / 1_000_000;
	}

	// --- called by the game ---

	void start() {
		this.run(this::look);
	}

	void stop() {
		this.stopped = true;
		THREAD.execute(this::drop);
	}

	/** Sends a message, or forgets it when there is no connection. */
	void send(JsonObject message) {
		String text = message.toString();
		this.run(() -> {
			if (this.welcomed) {
				this.write(text);
			}
		});
	}

	// --- the thread ---

	private Runnable guarded(Runnable task) {
		return () -> {
			if (this.stopped) {
				return;
			}
			try {
				task.run();
			} catch (RuntimeException | LinkageError e) {
				complain(e);
				this.failed();
			}
		};
	}

	private void run(Runnable task) {
		THREAD.execute(this.guarded(task));
	}

	private void lookAgain(long millis) {
		if (this.next != null) {
			this.next.cancel(false);
		}
		this.next = THREAD.schedule(this.guarded(this::look), millis, TimeUnit.MILLISECONDS);
	}

	/** Once is enough, or a server that is down would fill the log. */
	private static void complain(Throwable error) {
		if (!complained) {
			complained = true;
			ClientSettings.LOGGER.warn("Banana Client: something went wrong in the online part", error);
		}
	}

	private void tell(Online.State state, String why) {
		Minecraft.getInstance().execute(() -> Online.changed(this, state, why));
	}

	// --- finding the server ---

	private void look() {
		if (this.connects && this.pause == FIRST_PAUSE) {
			this.tell(Online.State.CONNECTING, "");
		}
		if (this.address != null && now() - this.addressAt < LOOK_AGAIN) {
			this.prove();
			return;
		}
		HttpRequest request = HttpRequest.newBuilder(INFO).timeout(Duration.ofSeconds(5)).header("Accept", "application/json").build();
		CompletableFuture<HttpResponse<byte[]>> answer = Web.HTTP.sendAsync(request, info -> new Small());
		answer.orTimeout(8, TimeUnit.SECONDS).whenComplete((response, error) -> this.run(() -> {
			if (error != null || response.statusCode() != 200 && response.statusCode() != 404) {
				this.failed();
			} else {
				this.found(response.statusCode() == 200 ? parse(new String(response.body(), StandardCharsets.UTF_8)) : null);
			}
		}));
	}

	private void found(@Nullable JsonObject info) {
		String discord = text(info, "discord");
		String known = discord.matches("[0-9]{15,22}") ? discord : "";
		Minecraft.getInstance().execute(() -> Online.discord(known));
		if (!this.connects) {
			if (known.isEmpty()) {
				this.lookAgain(LOOK_AGAIN);
			}
			return;
		}
		this.address = address(text(info, "server"));
		this.addressAt = now();
		if (this.address == null) {
			this.tell(Online.State.NOT_SET_UP, "");
			this.lookAgain(LOOK_AGAIN);
		} else {
			this.prove();
		}
	}

	/** Only encrypted connections are good enough. */
	@Nullable
	private static URI address(String text) {
		if (text.isEmpty() || text.length() > 200) {
			return null;
		}
		try {
			URI address = new URI(text);
			boolean fine = "wss".equalsIgnoreCase(address.getScheme()) && address.getHost() != null && address.getUserInfo() == null && address.getFragment() == null;
			return fine ? address : null;
		} catch (URISyntaxException e) {
			return null;
		}
	}

	@Nullable
	private static JsonObject parse(String text) {
		try {
			return JsonParser.parseString(text) instanceof JsonObject object ? object : null;
		} catch (RuntimeException | StackOverflowError e) {
			return null;
		}
	}

	private static String text(@Nullable JsonObject json, String name) {
		return json != null && json.has(name) && json.get(name).isJsonPrimitive() ? json.get(name).getAsString() : "";
	}

	// --- connecting ---

	/** Gets the game's own chat keys, which the game asks Mojang for when it has none yet. */
	private void prove() {
		if (this.keys != null && !this.keys.dueRefresh() && !this.keys.publicKey().data().hasExpired()) {
			this.connect();
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.execute(() -> {
			if (this.stopped) {
				return;
			}
			UUID id = minecraft.getUser().getProfileId();
			String called = minecraft.getUser().getName();
			if (id == null || id.version() != 4) {
				// Made up by an offline launcher.
				this.run(() -> this.tell(Online.State.NO_KEY, ""));
				return;
			}
			minecraft.getProfileKeyPairManager().prepareKeyPair().whenComplete((pair, error) -> this.run(() -> {
				if (error != null || pair.isEmpty() || pair.get().publicKey().data().hasExpired()) {
					// Asking again and again wouldn't help; the player can press "Try again".
					this.tell(Online.State.NO_KEY, "");
					return;
				}
				this.keys = pair.get();
				this.uuid = id;
				this.name = called;
				this.connect();
			}));
		});
	}

	private void connect() {
		this.drop();
		Ears mine = new Ears();
		this.ears = mine;
		this.startedAt = now();
		this.beat = THREAD.scheduleWithFixedDelay(this.guarded(this::beat), 5, 5, TimeUnit.SECONDS);
		Web.HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10)).buildAsync(this.address, mine).whenComplete((socket, error) -> {
			if (error != null) {
				boolean full = isFull(error);
				this.run(() -> {
					if (this.ears == mine && full) {
						this.pause = LONGEST_PAUSE;
						this.failed("It is full right now. It tries again in a few minutes");
					} else {
						this.lost(mine);
					}
				});
			} else if (mine.dead) {
				socket.abort();
			}
		});
	}

	/** Keeps the connection awake, and notices when nobody is there anymore. */
	private void beat() {
		if (this.ears == null) {
			return;
		}
		long now = now();
		if (now - this.ears.heardAt > SILENCE || !this.welcomed && now - this.startedAt > HELLO_TIME) {
			this.failed();
		} else if (this.welcomed && now - this.pingedAt >= PING) {
			this.pingedAt = now;
			this.write("ping");
		}
	}

	private void lost(Ears from) {
		if (this.ears == from) {
			this.failed();
		}
	}

	/** Tries again later, waiting longer every time. */
	private void failed() {
		this.failed("");
	}

	private void failed(String why) {
		if (this.welcomed && now() - this.startedAt > STABLE) {
			this.pause = FIRST_PAUSE;
		}
		this.drop();
		if (this.connects) {
			this.tell(Online.State.LOST, why);
		}
		// Not everyone at the same moment after the server was away.
		this.lookAgain((long) (this.pause * ThreadLocalRandom.current().nextDouble(0.75, 1.25)));
		this.pause = Math.min(LONGEST_PAUSE, this.pause * 2);
	}

	/** The server said no. Only the player can try again, or two games with one account would throw each other out forever. */
	private void refused(String why) {
		this.drop();
		if (this.next != null) {
			this.next.cancel(false);
			this.next = null;
		}
		this.tell(Online.State.REFUSED, why);
	}

	/** Whether the server didn't let us in because too many are there already. */
	private static boolean isFull(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof WebSocketHandshakeException handshake && handshake.getResponse() != null) {
			int status = handshake.getResponse().statusCode();
			return status == 429 || status == 503;
		}
		return false;
	}

	private void drop() {
		if (this.beat != null) {
			this.beat.cancel(false);
			this.beat = null;
		}
		this.waiting.clear();
		this.sending = false;
		this.answered = false;
		this.welcomed = false;
		Ears old = this.ears;
		this.ears = null;
		if (old != null) {
			old.dead = true;
			WebSocket socket = old.socket;
			if (socket != null) {
				socket.sendClose(WebSocket.NORMAL_CLOSURE, "");
				THREAD.schedule(socket::abort, 2, TimeUnit.SECONDS);
			}
		}
	}

	// --- sending ---

	private void write(String text) {
		if (this.waiting.size() >= MOST_WAITING) {
			this.failed();
			return;
		}
		this.waiting.add(text);
		if (!this.sending) {
			this.writeNext();
		}
	}

	/** One at a time, as the next one may only start when the last one is out. */
	private void writeNext() {
		Ears mine = this.ears;
		String text = mine == null || mine.socket == null ? null : this.waiting.poll();
		this.sending = text != null;
		if (text != null) {
			mine.socket.sendText(text, true).whenComplete((socket, error) -> this.run(() -> {
				if (error != null) {
					this.lost(mine);
				} else if (this.ears == mine) {
					this.writeNext();
				}
			}));
		}
	}

	/** Proves who the player is by signing what the server made up, together with the server's name so nobody else can use it. */
	private void answer(String nonce) {
		if (this.answered || this.keys == null || this.address == null || !nonce.matches("[A-Za-z0-9+/=]{16,128}")) {
			return;
		}
		this.answered = true;
		String host = this.address.getHost().toLowerCase(Locale.ROOT);
		ProfilePublicKey.Data key = this.keys.publicKey().data();
		byte[] signed;
		try {
			Signature signature = Signature.getInstance("SHA256withRSA");
			signature.initSign(this.keys.privateKey());
			signature.update((SIGNED + host + "\n" + nonce).getBytes(StandardCharsets.UTF_8));
			signed = signature.sign();
		} catch (GeneralSecurityException e) {
			complain(e);
			this.drop();
			this.tell(Online.State.NO_KEY, "");
			return;
		}
		JsonObject hello = new JsonObject();
		hello.addProperty("t", "hello");
		hello.addProperty("uuid", this.uuid.toString());
		hello.addProperty("name", this.name);
		hello.addProperty("mod", BananaOs.version());
		hello.addProperty("expires", key.expiresAt().toEpochMilli());
		hello.addProperty("key", Base64.getEncoder().encodeToString(key.key().getEncoded()));
		hello.addProperty("keySig", Base64.getEncoder().encodeToString(key.keySignature()));
		hello.addProperty("sig", Base64.getEncoder().encodeToString(signed));
		JsonObject profile = profile();
		if (profile != null) {
			hello.add("profile", profile);
		}
		this.write(hello.toString());
	}

	/**
	 * Your name as Mojang signed it, which the game loaded for your skin. Everybody you play with gets the same from their
	 * server. Our server can't ask Mojang itself, and friends need a name that is surely yours.
	 */
	@Nullable
	private static JsonObject profile() {
		try {
			for (Property property : Minecraft.getInstance().getGameProfile().properties().get("textures")) {
				if (property.signature() != null && property.value().length() <= 4096 && property.signature().length() <= 2048) {
					JsonObject profile = new JsonObject();
					profile.addProperty("value", property.value());
					profile.addProperty("signature", property.signature());
					return profile;
				}
			}
		} catch (RuntimeException e) {
			ClientSettings.LOGGER.debug("Banana Client: no signed name", e);
		}
		return null;
	}

	// --- hearing ---

	private void hear(Ears from, String text) {
		if (this.ears != from) {
			return;
		}
		JsonObject message = text.equals("pong") ? null : parse(text);
		String type = text(message, "t");
		if (type.equals("no")) {
			this.refused(Online.clean(text(message, "why"), 120));
			return;
		}
		if (type.equals("nonce") && !this.welcomed) {
			this.answer(text(message, "nonce"));
		} else if (type.equals("welcome") && this.answered && !this.welcomed) {
			this.welcomed = true;
			this.pingedAt = now();
			this.tell(Online.State.ON, "");
		}
		if (message == null || !this.welcomed) {
			from.more();
			return;
		}
		Minecraft.getInstance().execute(() -> {
			try {
				Online.hear(this, type, message);
			} finally {
				// Only now, so a server that sends too much waits for the game instead of filling the memory.
				from.more();
			}
		});
	}

	/** Puts the parts of a message together. */
	private final class Ears implements WebSocket.Listener {
		private final StringBuilder parts = new StringBuilder();
		@Nullable
		private volatile WebSocket socket;
		private volatile long heardAt = now();
		private volatile boolean dead;

		void more() {
			WebSocket open = this.socket;
			if (open != null && !this.dead) {
				open.request(1);
			}
		}

		@Override
		public void onOpen(WebSocket opened) {
			this.socket = opened;
			this.heardAt = now();
			if (this.dead) {
				opened.abort();
				return;
			}
			opened.request(1);
		}

		@Override
		@Nullable
		public CompletionStage<?> onText(WebSocket from, CharSequence data, boolean last) {
			this.heardAt = now();
			if (this.parts.length() + data.length() > BIGGEST_MESSAGE) {
				from.abort();
				OnlineLink.this.run(() -> OnlineLink.this.lost(this));
				return null;
			}
			this.parts.append(data);
			if (last) {
				String text = this.parts.toString();
				this.parts.setLength(0);
				OnlineLink.this.run(() -> OnlineLink.this.hear(this, text));
			} else {
				from.request(1);
			}
			return null;
		}

		@Override
		@Nullable
		public CompletionStage<?> onClose(WebSocket from, int code, String reason) {
			OnlineLink.this.run(() -> OnlineLink.this.lost(this));
			return null;
		}

		@Override
		public void onError(WebSocket from, Throwable error) {
			OnlineLink.this.run(() -> OnlineLink.this.lost(this));
		}
	}

	/** Reads an answer that has to be small, and gives up on anything bigger. */
	private static final class Small implements HttpResponse.BodySubscriber<byte[]> {
		private final CompletableFuture<byte[]> body = new CompletableFuture<>();
		private final ByteArrayOutputStream read = new ByteArrayOutputStream();
		private Flow.@Nullable Subscription subscription;

		@Override
		public CompletionStage<byte[]> getBody() {
			return this.body;
		}

		@Override
		public void onSubscribe(Flow.Subscription given) {
			this.subscription = given;
			given.request(Long.MAX_VALUE);
		}

		@Override
		public void onNext(List<ByteBuffer> buffers) {
			for (ByteBuffer buffer : buffers) {
				if (this.read.size() + buffer.remaining() > BIGGEST_INFO) {
					if (this.subscription != null) {
						this.subscription.cancel();
					}
					this.body.completeExceptionally(new IOException("Too big"));
					return;
				}
				byte[] bytes = new byte[buffer.remaining()];
				buffer.get(bytes);
				this.read.write(bytes, 0, bytes.length);
			}
		}

		@Override
		public void onError(Throwable error) {
			this.body.completeExceptionally(error);
		}

		@Override
		public void onComplete() {
			this.body.complete(this.read.toByteArray());
		}
	}
}

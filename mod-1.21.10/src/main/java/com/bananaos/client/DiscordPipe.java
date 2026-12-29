package com.bananaos.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.Closeable;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * The line to the Discord app on this computer: a named pipe on Windows and a socket file elsewhere. Every message is a
 * number for its kind, its length and JSON. It waits for answers, so only use it on a thread of its own.
 */
final class DiscordPipe implements Closeable {
	private static final int HANDSHAKE = 0;
	private static final int FRAME = 1;
	private static final int CLOSE = 2;
	private static final int PING = 3;
	private static final int PONG = 4;
	private static final int BIGGEST = 1 << 20;
	private static final long ANSWER_TIME = 5000;

	/** The two ways to reach Discord. Reading never waits, as on Windows that would block writing too. */
	private interface Line extends Closeable {
		void write(byte[] bytes) throws IOException;

		/** Reads what is there already, which can be nothing. */
		int read(byte[] into, int from, int length) throws IOException;
	}

	private record Message(int kind, String text) {
	}

	private final Line line;

	private DiscordPipe(Line line) {
		this.line = line;
	}

	/** Connects as an application, or gives null when Discord isn't running here. */
	@Nullable
	static DiscordPipe open(String application) throws IOException {
		Line line = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows") ? windows("\\\\.\\pipe\\discord-ipc-") : unix();
		return line == null ? null : greet(line, application);
	}

	static DiscordPipe greet(Line line, String application) throws IOException {
		DiscordPipe pipe = new DiscordPipe(line);
		try {
			JsonObject hello = new JsonObject();
			hello.addProperty("v", 1);
			hello.addProperty("client_id", application);
			pipe.write(HANDSHAKE, hello.toString());
			pipe.answer(null);
			return pipe;
		} catch (IOException | RuntimeException e) {
			pipe.close();
			throw e;
		}
	}

	/** Shows an activity on the profile, or takes it away with null. Gives what Discord didn't like about it, or null. */
	@Nullable
	String show(@Nullable JsonObject activity) throws IOException {
		JsonObject args = new JsonObject();
		args.addProperty("pid", ProcessHandle.current().pid());
		if (activity != null) {
			args.add("activity", activity);
		}
		String nonce = UUID.randomUUID().toString();
		JsonObject command = new JsonObject();
		command.addProperty("cmd", "SET_ACTIVITY");
		command.add("args", args);
		command.addProperty("nonce", nonce);
		this.write(FRAME, command.toString());
		JsonObject answer = this.answer(nonce);
		if (!"ERROR".equals(text(answer, "evt"))) {
			return null;
		}
		return answer.get("data") instanceof JsonObject data ? text(data, "message") : "";
	}

	/** Finds out whether Discord is still there; it throws when not. */
	void ping() throws IOException {
		this.write(PING, "{}");
		this.listen();
	}

	/** Answers what Discord sent by itself. */
	void listen() throws IOException {
		while (this.next(0) != null) {
			// next() has already dealt with it.
		}
	}

	@Override
	public void close() {
		try {
			this.line.close();
		} catch (IOException e) {
			// It is gone either way.
		}
	}

	/** Waits for the answer with this nonce, or for the first message of all without one. */
	private JsonObject answer(@Nullable String nonce) throws IOException {
		long until = now() + ANSWER_TIME;
		while (true) {
			Message message = this.next(Math.max(1, until - now()));
			if (message == null) {
				throw new IOException("Discord doesn't answer");
			}
			if (message.kind == FRAME) {
				JsonObject json = parse(message.text);
				if (nonce == null || nonce.equals(text(json, "nonce"))) {
					return json;
				}
			}
		}
	}

	/** The next message, or null when none starts in this many milliseconds. */
	@Nullable
	private Message next(long wait) throws IOException {
		byte[] head = this.read(8, wait);
		if (head == null) {
			return null;
		}
		ByteBuffer numbers = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
		int kind = numbers.getInt();
		int length = numbers.getInt();
		if (length < 0 || length > BIGGEST) {
			throw new IOException("Discord sent something odd");
		}
		byte[] body = length == 0 ? new byte[0] : this.read(length, ANSWER_TIME);
		if (body == null) {
			throw new IOException("Discord stopped halfway");
		}
		String text = new String(body, StandardCharsets.UTF_8);
		if (kind == CLOSE) {
			throw new IOException("Discord hung up: " + text);
		} else if (kind == PING) {
			this.write(PONG, text);
		}
		return new Message(kind, text);
	}

	/** Reads exactly this much, or gives null when nothing at all comes in time. */
	private byte @Nullable [] read(int length, long wait) throws IOException {
		byte[] bytes = new byte[length];
		int have = 0;
		long until = now() + wait;
		while (true) {
			have += this.line.read(bytes, have, length - have);
			if (have == length) {
				return bytes;
			}
			if (now() >= until) {
				if (have == 0) {
					return null;
				}
				if (now() >= until + ANSWER_TIME) {
					throw new IOException("Discord stopped halfway");
				}
			}
			pause();
		}
	}

	/** Everything goes out at once, as Discord wants the numbers and the text together. */
	private void write(int kind, String text) throws IOException {
		byte[] body = text.getBytes(StandardCharsets.UTF_8);
		this.line.write(ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN).putInt(kind).putInt(body.length).put(body).array());
	}

	private static JsonObject parse(String text) throws IOException {
		try {
			return JsonParser.parseString(text).getAsJsonObject();
		} catch (JsonParseException | IllegalStateException e) {
			throw new IOException("Discord sent something odd", e);
		}
	}

	private static String text(JsonObject json, String name) {
		return json.has(name) && json.get(name).isJsonPrimitive() ? json.get(name).getAsString() : "";
	}

	private static long now() {
		return System.nanoTime() / 1_000_000;
	}

	private static void pause() throws IOException {
		try {
			Thread.sleep(20);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Stopped", e);
		}
	}

	@Nullable
	static Line windows(String name) {
		for (int i = 0; i < 10; i++) {
			try {
				RandomAccessFile file = new RandomAccessFile(name + i, "rw");
				FileInputStream in = new FileInputStream(file.getFD());
				return new Line() {
					@Override
					public void write(byte[] bytes) throws IOException {
						file.write(bytes);
					}

					@Override
					public int read(byte[] into, int from, int length) throws IOException {
						int there = Math.min(length, in.available());
						return there <= 0 ? 0 : Math.max(0, in.read(into, from, there));
					}

					@Override
					public void close() throws IOException {
						file.close();
					}
				};
			} catch (IOException e) {
				// Not this one.
			}
		}
		return null;
	}

	@Nullable
	private static Line unix() {
		String folder = "/tmp";
		for (String name : new String[] {"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
			String value = System.getenv(name);
			if (value != null && !value.isBlank()) {
				folder = value;
				break;
			}
		}
		// The last two are where Discord from Flatpak and Snap puts it.
		for (String inside : new String[] {"", "app/com.discordapp.Discord", "snap.discord"}) {
			for (int i = 0; i < 10; i++) {
				Path path = Path.of(folder, inside, "discord-ipc-" + i);
				if (!Files.exists(path)) {
					continue;
				}
				SocketChannel channel = null;
				try {
					channel = SocketChannel.open(StandardProtocolFamily.UNIX);
					channel.connect(UnixDomainSocketAddress.of(path));
					channel.configureBlocking(false);
					return socket(channel);
				} catch (IOException | RuntimeException e) {
					closeQuietly(channel);
				}
			}
		}
		return null;
	}

	private static void closeQuietly(@Nullable Closeable thing) {
		try {
			if (thing != null) {
				thing.close();
			}
		} catch (IOException e) {
			// It is gone either way.
		}
	}

	private static Line socket(SocketChannel channel) {
		return new Line() {
			@Override
			public void write(byte[] bytes) throws IOException {
				ByteBuffer rest = ByteBuffer.wrap(bytes);
				long until = now() + ANSWER_TIME;
				while (rest.hasRemaining()) {
					if (channel.write(rest) == 0) {
						if (now() > until) {
							throw new IOException("Discord doesn't listen");
						}
						pause();
					}
				}
			}

			@Override
			public int read(byte[] into, int from, int length) throws IOException {
				int got = channel.read(ByteBuffer.wrap(into, from, length));
				if (got < 0) {
					throw new IOException("Discord is gone");
				}
				return got;
			}

			@Override
			public void close() throws IOException {
				channel.close();
			}
		};
	}
}

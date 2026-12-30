package com.bananaos.client;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The song that plays on this computer, asked from Windows itself, which shows the same thing next to its volume bar. That
 * way it works without logging in anywhere. It runs on a thread of its own, as some answers take a moment, and only
 * while something wants to show the song. On other systems there is never a song.
 */
public final class NowPlaying {
	private static final Logger LOGGER = LoggerFactory.getLogger("bananaos");

	/**
	 * A song as it was a moment ago.
	 *
	 * @param length how long it is, in seconds, or 0 when nobody knows
	 * @param position how far it was, in seconds
	 * @param at when that was, in milliseconds
	 */
	public record Song(String app, String title, String artist, String album, double length, double position, long at, boolean playing) {
		/** How far it is by now, in seconds. */
		public double now() {
			double now = this.playing ? this.position + (System.currentTimeMillis() - this.at) / 1000.0 : this.position;
			return Math.max(0, this.length > 0 ? Math.min(this.length, now) : now);
		}

		/** Whether it is still the same one, wherever it is by now. */
		public boolean same(Song other) {
			return other != null && this.title.equals(other.title) && this.artist.equals(other.artist);
		}
	}

	/** The picture of the album, {@link #COVER} pixels wide and high, as ARGB. */
	public record Cover(int[] pixels, int color) {
	}

	private enum Command {
		TOGGLE, NEXT, PREVIOUS
	}

	public static final int COVER = 128;
	private static final long EVERY = 400;
	private static final long KEEP = 4000;
	private static final int BIGGEST_COVER = 6 * 1024 * 1024;

	private static final String MANAGER = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
	private static final UUID MANAGER_STATICS = UUID.fromString("2050c4ee-11a0-57de-aed7-c97c70338245");
	private static final UUID ASYNC_INFO = UUID.fromString("00000036-0000-0000-c000-000000000046");
	private static final UUID STREAM = UUID.fromString("0000000c-0000-0000-c000-000000000046");

	private static final LinkedBlockingQueue<Command> COMMANDS = new LinkedBlockingQueue<>(8);
	private static volatile Song song;
	private static volatile Cover cover;
	private static volatile long wantedAt;
	private static volatile boolean onlySpotify = true;
	private static volatile boolean broken = !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	private static Thread thread;

	private NowPlaying() {
	}

	/** Whether songs can be read here at all. */
	public static boolean works() {
		return !broken;
	}

	/** Has to be called again and again while something shows the song. */
	public static synchronized void want(boolean spotify) {
		onlySpotify = spotify;
		wantedAt = System.currentTimeMillis();
		if (!broken && thread == null) {
			thread = new Thread(NowPlaying::run, "Banana Client song");
			thread.setDaemon(true);
			thread.start();
		}
	}

	/** The song, or null when there is none. */
	public static Song song() {
		return song;
	}

	/** The picture of the song, or null. */
	public static Cover cover() {
		return cover;
	}

	public static void toggle() {
		COMMANDS.offer(Command.TOGGLE);
	}

	public static void next() {
		COMMANDS.offer(Command.NEXT);
	}

	public static void previous() {
		COMMANDS.offer(Command.PREVIOUS);
	}

	/** Takes the thread away, unless someone wanted the song again just now. */
	private static synchronized boolean finished() {
		if (System.currentTimeMillis() - wantedAt < KEEP) {
			return false;
		}
		thread = null;
		song = null;
		cover = null;
		return true;
	}

	private static void run() {
		try {
			Windows windows = new Windows();
			try {
				while (!finished()) {
					windows.read();
					Command command = COMMANDS.poll(EVERY, TimeUnit.MILLISECONDS);
					if (command != null) {
						windows.send(command);
						Thread.sleep(120);
					}
				}
			} finally {
				windows.close();
			}
		} catch (Exception | LinkageError e) {
			broken = true;
			song = null;
			cover = null;
			LOGGER.warn("Banana Client: can't read the song that plays, so it stays hidden until the next start", e);
		}
	}

	/** Something Windows couldn't do. Often it works a moment later. */
	private static final class Refused extends RuntimeException {
		Refused(int code) {
			super("Windows said 0x" + Integer.toHexString(code), null, false, false);
		}
	}

	/** The part that talks to Windows. Objects there are pointers to a list of functions, counted from 0. */
	private static final class Windows {
		private static final int RELEASE = 2;
		private final NativeLibrary combase = NativeLibrary.getInstance("combase");
		private final NativeLibrary shcore = NativeLibrary.getInstance("shcore");
		/** Everything asked for since the last time it was cleaned up. */
		private final Deque<Pointer> used = new ArrayDeque<>();
		private final Pointer manager;
		private boolean refused;
		private String coverFor = "";
		private int coverTries;
		private long coverAt;
		private byte[] lastCover = new byte[0];

		Windows() throws InterruptedException {
			// Several threads may use it; 1 only means that it was ready already.
			this.combase.getFunction("RoInitialize").invokeInt(new Object[] {1});
			Pointer name = this.text(MANAGER);
			try {
				PointerByReference factory = new PointerByReference();
				check(this.combase.getFunction("RoGetActivationFactory").invokeInt(new Object[] {name, id(MANAGER_STATICS), factory}));
				Pointer statics = factory.getValue();
				try {
					this.manager = this.wait(get(statics, 6));
				} finally {
					release(statics);
				}
			} finally {
				this.combase.getFunction("WindowsDeleteString").invokeInt(new Object[] {name});
			}
			this.clean(this.manager);
		}

		void close() {
			this.clean(null);
			release(this.manager);
			this.combase.getFunction("RoUninitialize").invokeVoid(new Object[0]);
		}

		// --- the song ---

		void read() throws InterruptedException {
			try {
				Pointer session = this.session();
				if (session == null) {
					song = null;
					cover = null;
					this.coverFor = "";
				} else {
					this.read(session);
				}
				this.refused = false;
			} catch (Refused e) {
				// Happens while an app closes or a song changes.
				if (!this.refused) {
					this.refused = true;
					LOGGER.debug("Banana Client: no song right now", e);
				} else {
					song = null;
				}
			} finally {
				this.clean(this.manager);
			}
		}

		/** The app that plays: Spotify first, and otherwise the one Windows shows, if that is wanted. */
		private Pointer session() {
			Pointer all = this.keep(get(this.manager, 7));
			IntByReference size = new IntByReference();
			check(call(all, 7, size));
			for (int i = 0; i < size.getValue(); i++) {
				PointerByReference each = new PointerByReference();
				check(call(all, 6, i, each));
				Pointer session = this.keep(each.getValue());
				if (session != null && this.string(session, 6).toLowerCase(Locale.ROOT).contains("spotify")) {
					return session;
				}
			}
			return onlySpotify ? null : this.keep(get(this.manager, 6));
		}

		private void read(Pointer session) throws InterruptedException {
			String app = this.string(session, 6);
			Pointer about = this.wait(get(session, 7));
			if (about == null) {
				return;
			}
			String title = this.string(about, 6).strip();
			String artist = this.string(about, 9).strip();
			if (artist.isEmpty()) {
				artist = this.string(about, 8).strip();
			}
			String album = this.string(about, 10).strip();
			Pointer state = this.keep(get(session, 9));
			IntByReference status = new IntByReference();
			check(call(state, 7, status));
			boolean playing = status.getValue() == 4;
			if (title.isEmpty() || !playing && status.getValue() != 5) {
				song = null;
				return;
			}
			Pointer times = this.keep(get(session, 8));
			double length = (number(times, 7) - number(times, 6)) / 1.0E7;
			double position = (number(times, 10) - number(times, 6)) / 1.0E7;
			// Counted in 100 nanoseconds since 1601.
			long at = number(times, 11) / 10_000 - 11_644_473_600_000L;
			long now = System.currentTimeMillis();
			Song before = song;
			Song found = new Song(app, title, artist, album, Math.max(0, length), Math.max(0, position), at, playing);
			if (at > now + 2000 || now - at > 6 * 3_600_000 || length > 0 && playing && position + (now - at) / 1000.0 > length + 5) {
				// Some apps never say when that was, so it is counted from when it was seen first.
				boolean moved = before == null || !before.same(found) || before.playing != playing;
				found = new Song(app, title, artist, album, Math.max(0, length), moved ? Math.max(0, position) : before.now(), now, playing);
			}
			song = found;
			this.readCover(about, title + "\n" + artist + "\n" + album);
		}

		// --- the picture ---

		private void readCover(Pointer about, String which) throws InterruptedException {
			long now = System.currentTimeMillis();
			if (!which.equals(this.coverFor)) {
				this.coverFor = which;
				this.coverTries = 0;
				this.coverAt = now;
				cover = null;
			}
			// It often comes a moment after the title, and at first it may still be the one of the song before.
			if (this.coverTries >= 6 || now < this.coverAt) {
				return;
			}
			this.coverTries++;
			this.coverAt = now + 900;
			try {
				byte[] file = this.file(this.keep(get(about, 15)));
				if (file.length > 0 && !(cover != null && Arrays.equals(file, this.lastCover))) {
					this.lastCover = file;
					cover = picture(file);
				}
			} catch (Refused | java.io.IOException e) {
				LOGGER.debug("Banana Client: no cover", e);
			}
		}

		private byte[] file(Pointer reference) throws InterruptedException {
			if (reference == null) {
				return new byte[0];
			}
			Pointer opened = this.wait(get(reference, 6));
			if (opened == null) {
				return new byte[0];
			}
			PointerByReference result = new PointerByReference();
			check(this.shcore.getFunction("CreateStreamOverRandomAccessStream").invokeInt(new Object[] {opened, id(STREAM), result}));
			Pointer stream = this.keep(result.getValue());
			java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
			Memory part = new Memory(65536);
			IntByReference count = new IntByReference();
			while (all.size() < BIGGEST_COVER) {
				int code = call(stream, 3, part, (int) part.size(), count);
				check(code);
				if (count.getValue() <= 0) {
					break;
				}
				all.write(part.getByteArray(0, count.getValue()), 0, count.getValue());
			}
			return all.toByteArray();
		}

		// --- buttons ---

		void send(Command command) throws InterruptedException {
			try {
				Pointer session = this.session();
				if (session != null) {
					this.wait(get(session, command == Command.NEXT ? 16 : command == Command.PREVIOUS ? 17 : 20), false);
				}
			} catch (Refused e) {
				LOGGER.debug("Banana Client: the player didn't listen", e);
			} finally {
				this.clean(this.manager);
			}
		}

		// --- talking to Windows ---

		private static int call(Pointer object, int number, Object... with) {
			Object[] all = new Object[with.length + 1];
			all[0] = object;
			System.arraycopy(with, 0, all, 1, with.length);
			return Function.getFunction(object.getPointer(0).getPointer((long) number * Native.POINTER_SIZE)).invokeInt(all);
		}

		private static void check(int code) {
			if (code < 0) {
				throw new Refused(code);
			}
		}

		private static Pointer get(Pointer object, int number) {
			if (object == null) {
				return null;
			}
			PointerByReference result = new PointerByReference();
			check(call(object, number, result));
			return result.getValue();
		}

		private static long number(Pointer object, int number) {
			com.sun.jna.ptr.LongByReference result = new com.sun.jna.ptr.LongByReference();
			check(call(object, number, result));
			return result.getValue();
		}

		private String string(Pointer object, int number) {
			Pointer text = get(object, number);
			if (text == null) {
				return "";
			}
			try {
				IntByReference length = new IntByReference();
				Pointer letters = this.combase.getFunction("WindowsGetStringRawBuffer").invokePointer(new Object[] {text, length});
				return letters == null ? "" : new String(letters.getCharArray(0, Math.min(400, length.getValue())));
			} finally {
				this.combase.getFunction("WindowsDeleteString").invokeInt(new Object[] {text});
			}
		}

		private Pointer text(String text) {
			PointerByReference result = new PointerByReference();
			check(this.combase.getFunction("WindowsCreateString").invokeInt(new Object[] {new WString(text), text.length(), result}));
			return result.getValue();
		}

		private static Memory id(UUID id) {
			Memory memory = new Memory(16);
			memory.setInt(0, (int) (id.getMostSignificantBits() >>> 32));
			memory.setShort(4, (short) (id.getMostSignificantBits() >>> 16));
			memory.setShort(6, (short) id.getMostSignificantBits());
			for (int i = 0; i < 8; i++) {
				memory.setByte(8 + i, (byte) (id.getLeastSignificantBits() >>> 56 - 8 * i));
			}
			return memory;
		}

		private Pointer wait(Pointer operation) throws InterruptedException {
			return this.wait(operation, true);
		}

		/** Waits until something that takes a moment is done, and gives back what came out of it. */
		private Pointer wait(Pointer operation, boolean result) throws InterruptedException {
			this.keep(operation);
			PointerByReference info = new PointerByReference();
			check(call(operation, 0, id(ASYNC_INFO), info));
			this.keep(info.getValue());
			IntByReference status = new IntByReference();
			for (int waited = 0; waited < 2000; waited += 5) {
				check(call(info.getValue(), 7, status));
				if (status.getValue() != 0) {
					break;
				}
				Thread.sleep(5);
			}
			if (status.getValue() != 1) {
				throw new Refused(status.getValue());
			}
			return result ? this.keep(get(operation, 8)) : null;
		}

		private Pointer keep(Pointer object) {
			if (object != null) {
				this.used.push(object);
			}
			return object;
		}

		private void clean(Pointer except) {
			while (!this.used.isEmpty()) {
				Pointer each = this.used.pop();
				if (!each.equals(except)) {
					release(each);
				}
			}
		}

		private static void release(Pointer object) {
			call(object, RELEASE);
		}
	}

	/** Cuts the picture to a square and picks a color from it that is easy to see. */
	private static Cover picture(byte[] file) throws java.io.IOException {
		BufferedImage image = ImageIO.read(new ByteArrayInputStream(file));
		if (image == null) {
			return null;
		}
		int side = Math.min(image.getWidth(), image.getHeight());
		int left = (image.getWidth() - side) / 2;
		int top = (image.getHeight() - side) / 2;
		BufferedImage small = new BufferedImage(COVER, COVER, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = small.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		// In steps of a half, or it looks grainy.
		BufferedImage from = image.getSubimage(left, top, side, side);
		while (from.getWidth() > COVER * 2) {
			BufferedImage half = new BufferedImage(from.getWidth() / 2, from.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
			Graphics2D each = half.createGraphics();
			each.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			each.drawImage(from, 0, 0, half.getWidth(), half.getHeight(), null);
			each.dispose();
			from = half;
		}
		graphics.drawImage(from, 0, 0, COVER, COVER, null);
		graphics.dispose();
		int[] pixels = small.getRGB(0, 0, COVER, COVER, null, 0, COVER);
		return new Cover(pixels, strongest(pixels));
	}

	/** The color there is most of, where strong ones count more, made bright enough for white text on top. */
	static int strongest(int[] pixels) {
		float[] weights = new float[12];
		float[][] sums = new float[12][3];
		float[] hsb = new float[3];
		for (int i = 0; i < pixels.length; i += 3) {
			java.awt.Color.RGBtoHSB(pixels[i] >> 16 & 0xFF, pixels[i] >> 8 & 0xFF, pixels[i] & 0xFF, hsb);
			float weight = hsb[1] * hsb[1] * hsb[2];
			int slot = Math.min(11, (int) (hsb[0] * 12));
			weights[slot] += weight;
			sums[slot][0] += hsb[0] * weight;
			sums[slot][1] += hsb[1] * weight;
		}
		int best = 0;
		float all = 0;
		for (int i = 0; i < 12; i++) {
			all += weights[i];
			best = weights[i] > weights[best] ? i : best;
		}
		if (all < pixels.length / 3F * 0.02F) {
			// A gray picture.
			return 0xFF8A5CF6;
		}
		return 0xFF000000 | java.awt.Color.HSBtoRGB(sums[best][0] / weights[best], Math.max(0.45F, Math.min(0.75F, sums[best][1] / weights[best])), 0.92F);
	}
}

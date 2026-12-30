package com.bananaos.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The words of the song that plays, and when each of them is sung. They come from lrclib.net, a free collection anyone can
 * use. It is only asked while something shows them, and only gets the title, artist, album and length of the song.
 */
public final class Lyrics {
	private static final Logger LOGGER = LoggerFactory.getLogger("bananaos");

	/** Seconds from the start of the song. */
	public record Word(String text, double from, double to) {
	}

	public record Line(double from, double to, List<Word> words) {
		/** The word that is sung at that moment; the last one stays until the end. */
		public int word(double time) {
			int found = -1;
			for (int i = 0; i < this.words.size() && this.words.get(i).from <= time; i++) {
				found = i;
			}
			return found;
		}
	}

	public enum State {
		NONE, LOADING, FOUND, MISSING, FAILED
	}

	private static final String SITE = "https://lrclib.net/api/";
	private static final int LONGEST = 600_000;
	private static final int MOST_LINES = 1000;
	private static final int REMEMBERED = 40;
	private static final long WAIT = 700;
	private static final long AGAIN = 30_000;
	private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2}(?:[.:]\\d{1,3})?)]");
	private static final Pattern WORD_TIME = Pattern.compile("<(\\d{1,3}):(\\d{1,2}(?:[.:]\\d{1,3})?)>");
	private static final Pattern OFFSET = Pattern.compile("(?i)\\[offset:\\s*([+-]?\\d{1,6})\\s*]");
	private static final Pattern VOWELS = Pattern.compile("[aeiouy\u00e0-\u00ff]+");
	/** What comes after the real title, like "- Remastered 2011" or "(feat. Someone)". */
	private static final Pattern EXTRA = Pattern.compile("(?i)\\s+-\\s+.*(remaster|version|edit|mix|live|mono|stereo|single|radio).*$|\\s*[(\\[](feat|ft|with|remaster|from|prod)\\b[^)\\]]*[)\\]]");

	private static final Map<String, List<Line>> KNOWN = new LinkedHashMap<>();
	private static HttpClient client;
	private static NowPlaying.Song song;
	private static long since;
	private static boolean asked;
	private static int number;
	private static volatile State state = State.NONE;
	private static volatile List<Line> lines = List.of();

	private Lyrics() {
	}

	public static State state() {
		return state;
	}

	public static List<Line> lines() {
		return lines;
	}

	/** The line that is sung at that moment, or -1 before the first one and in longer breaks. */
	public static int line(List<Line> lines, double time) {
		int found = -1;
		for (int i = 0; i < lines.size() && lines.get(i).from <= time; i++) {
			found = i;
		}
		return found < 0 || time > lines.get(found).to ? -1 : found;
	}

	/** Every tick while something shows them. */
	static synchronized void follow(NowPlaying.Song now, long time) {
		if (now == null) {
			forget();
			return;
		}
		if (song == null || !song.same(now)) {
			song = now;
			since = time;
			asked = false;
			number++;
			lines = List.of();
			state = State.LOADING;
			List<Line> known = KNOWN.get(key(now));
			if (known != null) {
				asked = true;
				lines = known;
				state = known.isEmpty() ? State.MISSING : State.FOUND;
			}
		}
		// Not for every song that is skipped, and the length often comes a moment after the title.
		if (!asked && time - since > WAIT) {
			asked = true;
			ask(now, number);
		} else if (state == State.FAILED && time - since > AGAIN) {
			since = time;
			asked = false;
			state = State.LOADING;
		}
	}

	static synchronized void forget() {
		if (song != null) {
			song = null;
			number++;
			lines = List.of();
			state = State.NONE;
		}
	}

	private static String key(NowPlaying.Song song) {
		return song.title() + "\n" + song.artist();
	}

	private static void ask(NowPlaying.Song wanted, int which) {
		if (client == null) {
			client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
		}
		HttpClient with = client;
		Thread thread = new Thread(() -> {
			List<Line> found = null;
			try {
				found = find(with, wanted);
			} catch (java.io.IOException | RuntimeException e) {
				LOGGER.debug("Banana Client: no answer about the lyrics", e);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			answered(wanted, which, found);
		}, "Banana Client lyrics");
		thread.setDaemon(true);
		thread.start();
	}

	private static synchronized void answered(NowPlaying.Song wanted, int which, List<Line> found) {
		if (found != null) {
			KNOWN.put(key(wanted), found);
			if (KNOWN.size() > REMEMBERED) {
				KNOWN.remove(KNOWN.keySet().iterator().next());
			}
		}
		if (which == number) {
			lines = found == null ? List.of() : found;
			state = found == null ? State.FAILED : found.isEmpty() ? State.MISSING : State.FOUND;
			since = System.currentTimeMillis();
		}
	}

	/** First the song exactly as it is, then the best match for its plain title. Empty when there is none with times. */
	private static List<Line> find(HttpClient client, NowPlaying.Song song) throws java.io.IOException, InterruptedException {
		String artist = song.artist().split("\\s*[,;]\\s*")[0];
		if (!artist.isEmpty()) {
			String exact = "get?artist_name=" + url(song.artist()) + "&track_name=" + url(song.title()) + (song.album().isEmpty() ? "" : "&album_name=" + url(song.album())) + (song.length() > 0 ? "&duration=" + Math.round(song.length()) : "");
			JsonElement answer = load(client, exact);
			if (answer != null && answer.isJsonObject()) {
				List<Line> lines = parse(synced(answer.getAsJsonObject()), song.length());
				if (!lines.isEmpty()) {
					return lines;
				}
			}
		}
		String title = plain(song.title());
		JsonElement answer = load(client, "search?track_name=" + url(title) + (artist.isEmpty() ? "" : "&artist_name=" + url(artist)));
		return answer == null || !answer.isJsonArray() ? List.of() : parse(best(answer.getAsJsonArray(), song.length()), song.length());
	}

	static String plain(String title) {
		String plain = EXTRA.matcher(title).replaceAll("").strip();
		return plain.isEmpty() ? title : plain;
	}

	/** The one whose length is closest, as the words of another version come at other times. */
	static String best(JsonArray all, double length) {
		String best = "";
		double closest = length > 0 ? 6 : Double.MAX_VALUE;
		for (JsonElement each : all) {
			if (!each.isJsonObject() || synced(each.getAsJsonObject()).isEmpty()) {
				continue;
			}
			JsonElement time = each.getAsJsonObject().get("duration");
			double off = length > 0 && time != null && time.isJsonPrimitive() ? Math.abs(time.getAsDouble() - length) : 5;
			if (off < closest) {
				closest = off;
				best = synced(each.getAsJsonObject());
			}
		}
		return best;
	}

	private static String synced(JsonObject json) {
		JsonElement text = json.get("syncedLyrics");
		return text == null || !text.isJsonPrimitive() ? "" : text.getAsString();
	}

	private static String url(String text) {
		return URLEncoder.encode(text, StandardCharsets.UTF_8);
	}

	/** Null when it isn't there. */
	private static JsonElement load(HttpClient client, String what) throws java.io.IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(SITE + what)).timeout(Duration.ofSeconds(15)).header("User-Agent", "lyrics-viewer").header("Accept", "application/json").build();
		HttpResponse<java.io.InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
		try (java.io.InputStream body = response.body()) {
			if (response.statusCode() == 404) {
				return null;
			}
			if (response.statusCode() != 200) {
				throw new java.io.IOException("Answered with " + response.statusCode());
			}
			byte[] all = body.readNBytes(LONGEST + 1);
			if (all.length > LONGEST) {
				return null;
			}
			return JsonParser.parseString(new String(all, StandardCharsets.UTF_8));
		}
	}

	// --- reading them ---

	private static double seconds(Matcher time) {
		return Integer.parseInt(time.group(1)) * 60 + Double.parseDouble(time.group(2).replace(':', '.'));
	}

	/** Only what can be shown on one line. */
	private static String clean(String text) {
		return text.replace('\u2019', '\'').replace('\u2018', '\'').replace('\u201c', '"').replace('\u201d', '"').replace('\u2013', '-').replace('\u2014', '-').replace("\u2026", "...").replace("\u00a7", "").replaceAll("\\p{C}", "").replaceAll("\\s+", " ").strip();
	}

	private record Raw(double from, String text) {
	}

	/** Reads lines like "[01:23.45] words". */
	static List<Line> parse(String text, double length) {
		List<Raw> raw = new ArrayList<>();
		Matcher offset = OFFSET.matcher(text);
		double later = offset.find() ? -Integer.parseInt(offset.group(1)) / 1000.0 : 0;
		for (String each : text.split("\\R")) {
			Matcher time = TIME.matcher(each);
			List<Double> starts = new ArrayList<>();
			int end = 0;
			while (time.find() && time.start() == end) {
				starts.add(Math.max(0, seconds(time) + later));
				end = time.end();
			}
			for (double start : starts) {
				if (raw.size() < MOST_LINES) {
					raw.add(new Raw(start, each.substring(end)));
				}
			}
		}
		raw.sort(Comparator.comparingDouble(Raw::from));
		List<Line> lines = new ArrayList<>();
		for (int i = 0; i < raw.size(); i++) {
			double next = i + 1 < raw.size() ? raw.get(i + 1).from : length > raw.get(i).from ? length : raw.get(i).from + 6;
			Line line = line(raw.get(i).text, raw.get(i).from, next);
			if (line != null) {
				lines.add(line);
			}
		}
		return List.copyOf(lines);
	}

	private static Line line(String text, double from, double next) {
		if (next - from < 0.05) {
			return null;
		}
		List<Word> words = new ArrayList<>();
		if (WORD_TIME.matcher(text).find()) {
			// Some songs say when every single word is sung.
			Matcher time = WORD_TIME.matcher(text);
			List<Double> starts = new ArrayList<>();
			List<String> parts = new ArrayList<>();
			int end = 0;
			while (time.find()) {
				parts.add(text.substring(end, time.start()));
				starts.add(seconds(time));
				end = time.end();
			}
			parts.add(text.substring(end));
			for (int i = 0; i < starts.size(); i++) {
				String word = clean(parts.get(i + 1));
				if (!word.isEmpty()) {
					words.add(new Word(word, starts.get(i), i + 1 < starts.size() ? starts.get(i + 1) : next));
				}
			}
			return words.isEmpty() ? null : new Line(from, Math.min(next, words.get(words.size() - 1).to + 0.6), List.copyOf(words));
		}
		String plain = clean(text);
		// Notes only say that nobody sings.
		if (plain.isEmpty() || plain.codePoints().noneMatch(Character::isLetterOrDigit)) {
			return null;
		}
		String[] each = plain.split(" ");
		double[] weights = new double[each.length];
		double all = 0;
		for (int i = 0; i < each.length; i++) {
			weights[i] = weight(each[i]);
			all += weights[i];
		}
		double gap = next - from;
		// Lines are rarely held until the very next one, but slow songs do take their time.
		double usual = all * 0.27;
		double sung = Math.min(gap * 0.96, Math.max(usual * 0.8, Math.min(usual * 1.7, gap * 0.86)));
		double at = from;
		for (int i = 0; i < each.length; i++) {
			double takes = sung * weights[i] / all;
			words.add(new Word(each[i], at, at + takes));
			at += takes;
		}
		return new Line(from, Math.min(next, at + 0.9), List.copyOf(words));
	}

	/** Roughly how long a word takes to sing: by its syllables, and a bit longer at the end of a part. */
	private static double weight(String word) {
		Matcher vowels = VOWELS.matcher(word.toLowerCase(Locale.ROOT));
		int count = 0;
		while (vowels.find()) {
			count++;
		}
		int letters = (int) word.codePoints().filter(Character::isLetterOrDigit).count();
		if (count > 1 && word.toLowerCase(Locale.ROOT).matches(".*[^aeiouy]e[,.!?]?")) {
			count--;
		}
		// Scripts without our vowels, like Japanese, have about one syllable per letter or two.
		double syllables = Math.max(count, word.codePoints().anyMatch(letter -> letter > 0x24F) ? letters / 1.6 : letters > 0 ? 1 : 0.3);
		return syllables + 0.25 + (word.endsWith(",") || word.endsWith(".") || word.endsWith("!") || word.endsWith("?") ? 0.5 : 0);
	}
}

package com.bananaos.client;

import com.bananaos.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import org.jetbrains.annotations.Nullable;

/** The song that plays, over the game: a card with its picture, and a bar with the words. */
public final class SongHud {
	private static final int BACK = 0xC4101013;
	private static final int SOFT = 0xFFB9B9BF;
	private static final int TRACK = 0x33FFFFFF;

	private SongHud() {
	}

	/** The picture of the song, or a note while there is none. */
	public static void cover(float x, float y, float size, float radius) {
		ResourceLocation cover = Music.cover();
		if (cover == null) {
			Ui.gradient(x, y, size, size, radius, HudRenderer.YELLOW, HudRenderer.ORANGE);
			Ui.symbol("music", x + size * 0.25F, y + size * 0.25F, size * 0.5F, 0xFF2B2410);
		} else {
			Ui.photo(cover, x, y, size, size, radius);
			Ui.stroke(x, y, size, size, radius, 0x26FFFFFF);
		}
	}

	/** Small bars that dance while the song plays. */
	static void bars(float x, float y, float h, int count, float playing, int color) {
		double t = Util.getMillis() / 1000.0;
		for (int i = 0; i < count; i++) {
			double wave = 0.5 + 0.5 * Math.sin(t * (7.1 + i * 1.7) + i * 2.1) * Math.sin(t * (3.3 + i * 0.6) + i);
			float high = Math.max(3F, h * (0.18F + 0.82F * (float) wave * playing));
			Ui.round(x + i * 5, y - high / 2, 3, high, 1.5F, color);
		}
	}

	/** Title, artist, picture and how far it is. */
	public static final class Card extends Module.Hud {
		private final Module.Label title = new Module.Label("");
		private final Module.Label artist = new Module.Label("");
		private final Module.Label now = new Module.Label("0:00");
		private final Module.Label end = new Module.Label("0:00");
		private final Anim playing = new Anim(0);
		private float share;

		Card() {
			super("song", "music", "Spotify", "The song that plays, with its picture");
		}

		@Override
		protected void update() {
			NowPlaying.Song song = NowPlaying.song();
			this.title.set(song == null ? NowPlaying.works() ? "Nothing is playing" : "Only works on Windows" : song.title());
			this.artist.set(song == null ? "Start a song in Spotify" : song.artist());
			double time = song == null ? 0 : song.now();
			this.now.set(HudWidgets.duration((long) time));
			this.end.set(song == null || song.length() <= 0 ? "" : HudWidgets.duration((long) song.length()));
		}

		@Override
		public boolean hasContent() {
			return NowPlaying.song() != null;
		}

		@Override
		public float width() {
			return 236;
		}

		@Override
		public float height() {
			return 68;
		}

		@Override
		protected void draw(float w) {
			NowPlaying.Song song = NowPlaying.song();
			int color = Music.coverColor();
			Ui.glow(0, 3, w, 68, 14, 12, 0x50000000);
			Ui.glow(0, 0, w, 68, 14, 16, Ui.alpha(color, 0.18F));
			Ui.card(0, 0, w, 68, 14, BACK, 0x24FFFFFF);
			cover(9, 9, 50, 9);
			float play = this.playing.to(song != null && song.playing() ? 1F : 0F, 120F);
			Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, this.title.get(), w - 104), 69, 19, Ui.WHITE);
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, this.artist.get(), w - 82), 69, 35, SOFT);
			bars(w - 28, 19, 14, 4, play, Ui.mix(color, 0xFFFFFFFF, 0.25F));
			float from = 69;
			float wide = w - from - 12;
			this.share = song == null || song.length() <= 0 ? 0F : (float) (song.now() / song.length());
			Ui.round(from, 46, wide, 4, 2, TRACK);
			if (wide * this.share >= 4) {
				Ui.gradient(from, 46, wide * this.share, 4, 2, color, Ui.mix(color, 0xFFFFFFFF, 0.35F));
			}
			Ui.text(Ui.Type.CAPTION, this.now.get(), from, 58, SOFT);
			Ui.right(Ui.Type.CAPTION, this.end.get(), w - 12, 58, SOFT);
		}
	}

	/** A dark pill with the line that is sung. The word you hear right now sits on a colored box. */
	public static final class Bar extends Module.Hud {
		private static final float MOST = 420;
		private static final float SPACE = 9;

		/** Words that fit next to each other. */
		private record Part(List<Component> words, float[] at, float width, int first) {
		}

		private List<Lyrics.Line> made = List.of();
		private boolean caps;
		private int line = -2;
		private List<Part> parts = List.of();
		private Component waiting = Component.empty();
		private String waitingFor = "";
		private final Anim left = new Anim();
		private final Anim wide = new Anim();
		private final Anim fresh = new Anim(0);
		private final Anim playing = new Anim(0);
		private float shown = 180;

		Bar() {
			super("lyrics_bar", "subtitles", "Lyrics Bar", "The line that is sung. Words from lrclib.net");
		}

		@Override
		protected void update() {
			NowPlaying.Song song = NowPlaying.song();
			String text = song == null ? "Lyrics" : switch (Lyrics.state()) {
				case LOADING -> "Looking for the lyrics...";
				case MISSING -> "No lyrics for this song";
				case FAILED -> "The lyrics can't be loaded right now";
				default -> song.title() + (song.artist().isEmpty() ? "" : "  -  " + song.artist());
			};
			if (!text.equals(this.waitingFor)) {
				this.waitingFor = text;
				this.waiting = Component.literal(text);
			}
		}

		@Override
		public boolean hasContent() {
			return NowPlaying.song() != null;
		}

		@Override
		protected float[] home() {
			return new float[] {0.5F, 0.03F};
		}

		@Override
		public float width() {
			return this.shown;
		}

		@Override
		public float height() {
			return 38;
		}

		/** Breaks a line into parts that fit. */
		private static List<Part> parts(Lyrics.Line line) {
			List<Part> parts = new ArrayList<>();
			List<Component> words = new ArrayList<>();
			List<Float> at = new ArrayList<>();
			float x = 0;
			int first = 0;
			for (int i = 0; i < line.words().size(); i++) {
				Component word = Ui.fit(Ui.Type.STRONG, Component.literal(Music.letters(line.words().get(i).text())), MOST);
				float w = Ui.textWidth(Ui.Type.STRONG, word);
				if (!words.isEmpty() && x + w > MOST) {
					parts.add(part(words, at, x, first));
					words = new ArrayList<>();
					at = new ArrayList<>();
					x = 0;
					first = i;
				}
				words.add(word);
				at.add(x);
				x += w + SPACE;
			}
			parts.add(part(words, at, x, first));
			return parts;
		}

		private static Part part(List<Component> words, List<Float> at, float x, int first) {
			float[] places = new float[at.size()];
			for (int i = 0; i < places.length; i++) {
				places[i] = at.get(i);
			}
			return new Part(List.copyOf(words), places, x - SPACE, first);
		}

		@Override
		protected void draw(float w) {
			NowPlaying.Song song = NowPlaying.song();
			int color = Music.coverColor();
			List<Lyrics.Line> lines = Lyrics.lines();
			double time = song == null ? 0 : Music.time(song);
			int at = song == null ? -1 : Lyrics.line(lines, time);
			if (lines != this.made || at != this.line || this.caps != (Music.LETTERS.chosen() == 1)) {
				this.made = lines;
				this.caps = Music.LETTERS.chosen() == 1;
				this.line = at;
				this.parts = at < 0 ? List.of() : parts(lines.get(at));
				this.fresh.jump(0F);
				this.left.jump(Float.NaN);
			}
			int word = at < 0 ? -1 : Math.max(0, lines.get(at).word(time));
			Part part = null;
			for (Part each : this.parts) {
				part = part == null || each.first <= word ? each : part;
			}
			Component text = at < 0 ? Ui.fit(Ui.Type.STRONG, this.waiting, MOST) : null;
			float content = part == null ? text == null ? 0 : Ui.textWidth(Ui.Type.STRONG, text) : part.width;
			this.shown = 44 + content + 42;

			Ui.glow(0, 3, w, 38, 19, 12, 0x58000000);
			Ui.card(0, 0, w, 38, 19, 0xD6101013, 0x22FFFFFF);
			cover(6, 6, 26, 8);
			float play = this.playing.to(song != null && song.playing() ? 1F : 0F, 120F);
			bars(w - 30, 19, 16, 4, play, Ui.mix(color, 0xFFFFFFFF, 0.3F));
			// The bar grows a moment after the words change, so they may not stick out of it.
			Ui.clip(36, 0, Math.max(0, w - 36 - 36), 38);
			float in = this.fresh.to(1F, 70F);
			if (part == null) {
				if (text != null) {
					Ui.text(Ui.Type.STRONG, text, 44, 19 + (1F - in) * 6, Ui.fade(SOFT, in));
				}
			} else {
				int which = Math.max(0, Math.min(part.words.size() - 1, word - part.first));
				float boxX = 44 + part.at[which] - 5;
				float boxW = Ui.textWidth(Ui.Type.STRONG, part.words.get(which)) + 10;
				boxX = this.left.to(boxX, 42F);
				boxW = this.wide.to(boxW, 42F);
				float lift = (1F - in) * 6;
				Ui.glow(boxX, 8 + lift, boxW, 22, 7, 7, Ui.alpha(color, 0.4F * in));
				Ui.gradient(boxX, 8 + lift, boxW, 22, 7, Ui.alpha(color, in), Ui.alpha(Ui.mix(color, 0xFF3A1D8F, 0.22F), in));
				for (int i = 0; i < part.words.size(); i++) {
					int tint = i == which ? Ui.WHITE : i < which ? 0xFFE4E4E8 : 0xFF96969E;
					Ui.text(Ui.Type.STRONG, part.words.get(i), 44 + part.at[i], 19 + lift, Ui.fade(tint, in));
				}
			}
			Ui.unclip();
		}
	}
}

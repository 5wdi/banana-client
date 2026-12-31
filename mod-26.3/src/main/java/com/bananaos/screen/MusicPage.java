package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.Lyrics;
import com.bananaos.client.Music;
import com.bananaos.client.NowPlaying;
import com.bananaos.client.SongHud;
import com.bananaos.client.Toasts;
import java.util.List;
import net.minecraft.network.chat.Component;

/** The song that plays, and everything about how its words look. */
final class MusicPage extends Page {
	private static final Component PLAY = Component.literal("Play or pause");
	private static final Component NEXT = Component.literal("Next song");
	private static final Component PREVIOUS = Component.literal("Song before");
	private static final float BAR = 74;

	private final Rows rows;
	private String lineText = "";
	private float lineFor;
	private List<Component> line = List.of();

	MusicPage(BananaClientScreen screen) {
		super(screen);
		this.rows = new Rows(screen)
			.module(Music.LYRICS)
			.module(Music.BAR)
			.module(Music.CARD)
			.note("The words come from lrclib.net, a free collection. It gets the title, artist and length of the song, and only while the words are on. Not every song is in there.")
			.heading("music", "Song")
			.options(Music.FROM, Music.LATER)
			.heading("sparkle", "Words in the sky")
			.options(Music.COPIES, Music.SIZE, Music.FAR, Music.SHOWS, Music.HIGH, Music.SPREAD, Music.STAY, Music.FOLLOW, Music.WALLS)
			.heading("brush", "How they look")
			.options(Music.COLOR, Music.CHANGE, Music.CLEAR, Music.LETTERS, Music.STYLE, Music.TILT, Music.OUTLINE, Music.DEPTH, Music.DEEP)
			.heading("refresh", "How they move")
			.options(Music.COMES, Music.MOVES, Music.GOES);
	}

	@Override
	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		Music.look();
		boolean wide = w > 520 && h > 300;
		float side = wide ? Math.min(250, w * 0.38F) : 0;
		this.rows.draw(wide ? x + side + 12 : x, wide ? y : y + BAR, wide ? w - side - 12 : w, wide ? h : h - BAR, c, now);
		float appeared = this.screen.appeared(now, 1);
		Ui.opacity(this.screen.opacity * appeared);
		NowPlaying.Song song = NowPlaying.song();
		if (wide) {
			this.drawSong(song, x + 12, y + 12 + (1F - appeared) * 16, side, h - 24, c);
		} else {
			this.drawBar(song, x + 12, y + 10, w - 24, c);
		}
		Ui.opacity(this.screen.opacity);
	}

	private static Component title(NowPlaying.Song song) {
		return Component.literal(song != null ? song.title() : NowPlaying.works() ? "Nothing is playing" : "Only works on Windows");
	}

	private static Component artist(NowPlaying.Song song) {
		return Component.literal(song != null ? song.artist() : !NowPlaying.works() ? "Windows tells the mod which song plays" : Music.FROM.chosen() == 0 ? "Start a song in Spotify" : "Start a song in any app");
	}

	private static String status(NowPlaying.Song song) {
		if (song == null || !Music.LYRICS.isOn() && !Music.BAR.isOn()) {
			return "Words are off";
		}
		return switch (Lyrics.state()) {
			case FOUND -> "Synced lyrics";
			case MISSING -> "No lyrics for this one";
			case FAILED -> "Can't load the lyrics";
			default -> "Looking for lyrics...";
		};
	}

	private void drawSong(NowPlaying.Song song, float x, float y, float w, float h, BananaClientScreen.Colors c) {
		int color = Music.coverColor();
		Ui.glow(x, y, w, h, 14, 18, Ui.alpha(color, 0.16F));
		Ui.card(x, y, w, h, 14, c.card(), Ui.alpha(color, 0.4F));
		float size = Math.min(w - 32, h - 176);
		float left = x + (w - size) / 2;
		Ui.glow(left, y + 18, size, size, 14, 22, Ui.alpha(color, 0.35F));
		SongHud.cover(left, y + 16, size, 14);
		this.drawLine(song, left, y + 16, size);

		float textY = y + size + 34;
		Ui.centered(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, title(song), w - 24), x + w / 2, textY, c.text());
		Ui.centered(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, artist(song), w - 24), x + w / 2, textY + 18, c.muted());
		this.drawTime(song, x + 18, textY + 36, w - 36, color, c);
		this.drawButtons(song, x + w / 2, textY + 76, c);
		Component status = Component.literal(status(song));
		boolean good = song != null && (Music.LYRICS.isOn() || Music.BAR.isOn()) && Lyrics.state() == Lyrics.State.FOUND;
		float pill = Ui.textWidth(Ui.Type.CAPTION, status) + 30;
		float pillY = y + h - 30;
		Ui.round(x + (w - pill) / 2, pillY, pill, 20, 10, c.tile());
		Ui.round(x + (w - pill) / 2 + 9, pillY + 7, 6, 6, 3, good ? 0xFF2FBF5B : c.muted());
		Ui.text(Ui.Type.CAPTION, status, x + (w - pill) / 2 + 20, pillY + 10, c.muted());
	}

	/** The line that is sung, at the bottom of the picture. */
	private void drawLine(NowPlaying.Song song, float x, float y, float size) {
		List<Lyrics.Line> lines = Lyrics.lines();
		int at = song == null ? -1 : Lyrics.line(lines, Music.time(song));
		if (at < 0 || size < 110) {
			return;
		}
		String text = String.join(" ", lines.get(at).words().stream().map(Lyrics.Word::text).toList());
		if (!text.equals(this.lineText) || this.lineFor != size) {
			this.lineText = text;
			this.lineFor = size;
			this.line = Toasts.wrap(Ui.Type.STRONG, text, size - 28, 3);
		}
		float high = this.line.size() * 19 + 14;
		Ui.round(x + 6, y + size - high - 6, size - 12, high, 10, 0xB8101013);
		for (int i = 0; i < this.line.size(); i++) {
			Ui.centered(Ui.Type.STRONG, this.line.get(i), x + size / 2, y + size - high - 6 + 16.5F + i * 19, Ui.WHITE);
		}
	}

	private void drawTime(NowPlaying.Song song, float x, float y, float w, int color, BananaClientScreen.Colors c) {
		double now = song == null ? 0 : song.now();
		float share = song == null || song.length() <= 0 ? 0 : (float) (now / song.length());
		Ui.round(x, y, w, 5, 2.5F, c.tile());
		if (w * share >= 5) {
			Ui.gradient(x, y, w * share, 5, 2.5F, color, Ui.mix(color, 0xFFFFFFFF, 0.3F));
		}
		Ui.text(Ui.Type.CAPTION, time(now), x, y + 15, c.muted());
		if (song != null && song.length() > 0) {
			Ui.right(Ui.Type.CAPTION, time(song.length()), x + w, y + 15, c.muted());
		}
	}

	private static Component time(double seconds) {
		return Component.literal(String.format(java.util.Locale.ROOT, "%d:%02d", (int) seconds / 60, (int) seconds % 60));
	}

	private void drawButtons(NowPlaying.Song song, float middle, float y, BananaClientScreen.Colors c) {
		this.drawButton("client.music.previous", PREVIOUS, "previous", middle - 50, y, 32, false, song, NowPlaying::previous, c);
		this.drawButton("client.music.play", PLAY, song != null && song.playing() ? "pause" : "play", middle, y, 42, true, song, NowPlaying::toggle, c);
		this.drawButton("client.music.next", NEXT, "next", middle + 50, y, 32, false, song, NowPlaying::next, c);
	}

	private void drawButton(String id, Component name, String symbol, float middle, float y, float size, boolean big, NowPlaying.Song song, Runnable click, BananaClientScreen.Colors c) {
		float glow = this.screen.button(id, name, middle - size / 2, y - size / 2, size, size, song == null ? null : click);
		float off = song == null ? 0.4F : 1F;
		Ui.pushScale(middle, y, 1F + 0.07F * glow);
		if (big) {
			int color = Music.coverColor();
			Ui.glow(middle - size / 2, y - size / 2, size, size, size / 2, 10, Ui.alpha(color, (0.25F + 0.25F * glow) * off));
			Ui.round(middle - size / 2, y - size / 2, size, size, size / 2, Ui.fade(Ui.WHITE, off));
			Ui.symbol(symbol, middle - 10, y - 10, 20, 0xFF16161A);
		} else {
			Ui.round(middle - size / 2, y - size / 2, size, size, size / 2, Ui.alpha(c.text(), 0.1F * glow));
			Ui.symbol(symbol, middle - 10, y - 10, 20, Ui.fade(c.text(), off * (0.75F + 0.25F * glow)));
		}
		Ui.pop();
	}

	/** The same in one line, for a small window. */
	private void drawBar(NowPlaying.Song song, float x, float y, float w, BananaClientScreen.Colors c) {
		Ui.card(x, y, w, BAR - 14, 12, c.card(), c.line());
		SongHud.cover(x + 8, y + 8, BAR - 30, 9);
		float text = w - 60 - 160;
		if (text > 40) {
			Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, title(song), text), x + 62, y + 21, c.text());
			Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, artist(song), text), x + 62, y + 40, c.muted());
		}
		this.drawButtons(song, x + w - 78, y + (BAR - 14) / 2, c);
	}
}

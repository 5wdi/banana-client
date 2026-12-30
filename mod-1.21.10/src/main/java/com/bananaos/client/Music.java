package com.bananaos.client;

import com.bananaos.BananaOs;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Everything in the Music tab: the song that plays and its words, on the screen and in the sky. */
public final class Music {
	public static final Module LYRICS = new Module(Module.Tab.MUSIC, "lyrics_flow", "music", "Lyrics Flow", "The words you hear, big in the sky around you");
	public static final SongHud.Card CARD = new SongHud.Card();
	public static final SongHud.Bar BAR = new SongHud.Bar();

	public static final Option FROM = Option.choice("music_from", "Music from", 0, "Spotify", "Any app");
	public static final Option LATER = Option.number("lyrics_later", "Words come later or sooner", -3, 3, 0.1F, 0, " s");
	public static final Option COPIES = Option.choice("lyrics_copies", "Words around you", 1, "One", "Two", "Four");
	public static final Option SIZE = Option.number("lyrics_size", "How big they are", 40, 250, 10, 100, "%");
	public static final Option FAR = Option.number("lyrics_far", "How far away they are", 6, 40, 1, 14, "");
	public static final Option LETTERS = Option.choice("lyrics_letters", "Letters", 1, "As written", "ALL CAPS");
	public static final Option STYLE = Option.choice("lyrics_style", "Style", 1, "Straight", "Slanted");
	public static final Option DEPTH = Option.choice("lyrics_depth", "3D", 2, "Flat", "Thin", "Thick");
	public static final Option COLOR = Option.choice("lyrics_color", "Color", 0, "White", "Purple", "Banana", "Cover", "Rainbow");
	public static final Option STAY = Option.choice("lyrics_stay", "Words stay", 1, "Short", "Normal", "Long");

	static final int PURPLE = 0xFF8A5CF6;
	private static final ResourceLocation COVER = BananaOs.id("song_cover");
	private static NowPlaying.@Nullable Cover shown;
	private static long lookedAt;
	private static boolean broken;

	static {
		LYRICS.options.addAll(List.of(FROM, LATER, COPIES, SIZE, FAR, LETTERS, STYLE, DEPTH, COLOR, STAY));
	}

	private Music() {
	}

	/** Has to be called again and again while a menu shows the song. */
	public static void look() {
		lookedAt = System.currentTimeMillis();
	}

	static void tick() {
		long now = System.currentTimeMillis();
		boolean words = LYRICS.isOn() || BAR.isOn();
		if (words || CARD.isOn() || now - lookedAt < 1500) {
			NowPlaying.want(FROM.chosen() == 0);
		}
		if (words) {
			Lyrics.follow(NowPlaying.song(), now);
		} else {
			Lyrics.forget();
		}
	}

	/** How far the words of the song are, in seconds. */
	public static double time(NowPlaying.Song song) {
		return song.now() - LATER.get();
	}

	/** The picture of the song, ready for drawing, or null. Only call it while drawing. */
	@Nullable
	public static ResourceLocation cover() {
		NowPlaying.Cover cover = NowPlaying.cover();
		if (cover == null || broken) {
			return null;
		}
		if (cover != shown) {
			try {
				NativeImage image = new NativeImage(NowPlaying.COVER, NowPlaying.COVER, false);
				for (int i = 0; i < cover.pixels().length; i++) {
					image.setPixel(i % NowPlaying.COVER, i / NowPlaying.COVER, 0xFF000000 | cover.pixels()[i]);
				}
				// Takes the place of the one before, which is thrown away.
				Minecraft.getInstance().getTextureManager().register(COVER, new DynamicTexture(() -> "Banana Client song", image));
				shown = cover;
			} catch (RuntimeException e) {
				broken = true;
				ClientSettings.LOGGER.warn("Banana Client: can't show the picture of the song", e);
				return null;
			}
		}
		return COVER;
	}

	/** The color that goes with the song. */
	public static int coverColor() {
		NowPlaying.Cover cover = NowPlaying.cover();
		return cover == null ? PURPLE : cover.color();
	}

	/** The color of the words. {@code count} goes up with every word, for the rainbow. */
	static int color(int count) {
		return switch (COLOR.chosen()) {
			case 1 -> 0xFFB79BFF;
			case 2 -> HudRenderer.YELLOW;
			case 3 -> com.bananaos.Ui.mix(coverColor(), 0xFFFFFFFF, 0.3F);
			case 4 -> 0xFF000000 | net.minecraft.util.Mth.hsvToRgb(count * 0.13F % 1F, 0.5F, 1F);
			default -> 0xFFFFFFFF;
		};
	}

	/** The words the way they were chosen to look. */
	static String letters(String text) {
		return LETTERS.chosen() == 1 ? text.toUpperCase(java.util.Locale.ROOT) : text;
	}
}

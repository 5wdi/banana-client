package com.bananaos.client;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Lyrics Flow: every word pops up big in the sky around you at the moment it is sung, and drifts away again. */
public final class LyricsSky {
	private static final FontDescription BIG = new FontDescription.Resource(BananaOs.id("clock"));
	private static final int FULL_BRIGHT = 0xF000F0;
	/** How high a capital letter is, in the units of a text: in our own big font and in the game's. */
	private static final float BIG_CAPS = 75F;
	private static final float GAME_CAPS = 7F;
	private static final int MOST = 32;
	private static final float RAD = Mth.DEG_TO_RAD;
	private static final RandomSource RANDOM = RandomSource.create();

	/** One word in the sky. It keeps its place in the world. */
	private static final class Flying {
		FormattedCharSequence text;
		float width;
		float caps;
		Vec3 at = Vec3.ZERO;
		float yaw;
		float pitch;
		float roll;
		/** How much bigger one unit of the text is, in blocks. */
		float scale;
		int color;
		/** Counts the words, so not all of them do the same at once. */
		int number;
		/** Where you were, when it comes along with you. */
		Vec3 from = Vec3.ZERO;
		long born;
		/** When it begins to go, in milliseconds since it came. */
		float stays;
	}

	private static final List<Flying> WORDS = new ArrayList<>();
	private static List<Lyrics.Line> lines = List.of();
	private static int line = -1;
	private static int word = -1;
	/** Counts the words, for the rainbow and for where they go. */
	private static int count;
	/** The direction the line that is sung goes along the sky. */
	private static float around;
	private static boolean broken;

	private LyricsSky() {
	}

	static void left() {
		WORDS.clear();
		line = -1;
		word = -1;
	}

	/** Called for every frame, with a pose that starts at the camera. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera, Quaternionf turned) {
		if (broken || !Music.LYRICS.isOn() && WORDS.isEmpty()) {
			return;
		}
		try {
			long now = Util.getMillis();
			if (Music.LYRICS.isOn()) {
				// The way the camera looks, which isn't always the way the player does.
				Vector3f ahead = turned.transform(new Vector3f(0F, 0F, -1F));
				follow(camera, (float) Math.toDegrees(Mth.atan2(-ahead.x, ahead.z)), now);
			}
			float leaves = leaves();
			WORDS.removeIf(each -> now - each.born > each.stays + leaves);
			for (Flying each : WORDS) {
				draw(each, pose, collector, camera, now, leaves);
			}
		} catch (RuntimeException e) {
			broken = true;
			WORDS.clear();
			ClientSettings.LOGGER.error("Banana Client: Lyrics Flow is off until the next start", e);
		}
	}

	/** How long a word takes to go away. */
	private static float leaves() {
		return Music.STAY.chosen() == 0 ? 260F : Music.STAY.chosen() == 1 ? 520F : 950F;
	}

	/** Finds out which word is sung, and lets it fly. */
	private static void follow(Vec3 camera, float yaw, long now) {
		NowPlaying.Song song = NowPlaying.song();
		if (song == null) {
			line = -1;
			word = -1;
			return;
		}
		if (lines != Lyrics.lines()) {
			lines = Lyrics.lines();
			line = -1;
			word = -1;
		}
		double time = Music.time(song);
		int at = Lyrics.line(lines, time);
		int which = at < 0 ? -1 : lines.get(at).word(time);
		// More than one word at a time: the first of them stands for all.
		int together = Music.SHOWS.chosen() == 3 ? Integer.MAX_VALUE : Music.SHOWS.chosen() + 1;
		which = which < 0 ? which : which / together * together;
		if (at == line && which == word || !song.playing()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (at != line) {
			around = yaw + (RANDOM.nextFloat() - 0.5F) * 14F;
		}
		line = at;
		word = which;
		if (which >= 0 && minecraft.player != null) {
			List<Lyrics.Word> words = lines.get(at).words();
			List<Lyrics.Word> sung = words.subList(which, (int) Math.min(words.size(), (long) which + together));
			String text = String.join(" ", sung.stream().map(Lyrics.Word::text).toList());
			fly(Music.letters(text), (float) (sung.getLast().to() - sung.getFirst().from()) * 1000F, minecraft.player, camera, now);
		}
	}

	private static void fly(String text, float sung, LocalPlayer player, Vec3 camera, long now) {
		count++;
		// Our big font only has the letters of western languages. For others the game's own ones are blown up.
		boolean known = text.chars().allMatch(letter -> letter < 0x100);
		Component styled = known ? Component.literal(text).withStyle(style -> style.withFont(BIG)) : Component.literal(text);
		float caps = known ? BIG_CAPS : GAME_CAPS;
		float width = Math.max(1F, Minecraft.getInstance().font.width(styled));
		float far = Music.FAR.get();
		// As big in your view from any distance.
		float tall = far * 0.115F * Music.SIZE.get() / 100F;
		// A long word may not go all around you.
		tall = Math.min(tall, far * 0.95F * caps / width);
		int copies = Music.COPIES.chosen() == 0 ? 1 : Music.COPIES.chosen() == 1 ? 2 : 4;
		float spread = Music.SPREAD.get() / 100F;
		float side = ((count % 3 - 1) * 19F + (RANDOM.nextFloat() - 0.5F) * 7F) * spread;
		// Long words stay nearer to the middle, or their ends would be out of sight.
		side *= Math.min(1F, 26F * RAD * far / Math.max(0.01F, tall / caps * width));
		float high = Music.HIGH.get() + (count % 2 * 9F + RANDOM.nextFloat() * 6F) * spread;
		float tilt = Music.TILT.get() / 100F;
		float roll = (RANDOM.nextFloat() - 0.5F) * 13F * tilt;
		float turned = (RANDOM.nextFloat() - 0.5F) * 26F * tilt;
		for (int i = 0; i < copies; i++) {
			Flying each = new Flying();
			each.text = styled.getVisualOrderText();
			each.width = width;
			each.caps = caps;
			float yaw = around + side + i * 360F / copies;
			Vec3 direction = Vec3.directionFromRotation(-high, yaw);
			// Under a roof it comes closer, and just as much smaller, so it looks the same.
			double free = free(player, camera, direction, far);
			each.at = camera.add(direction.scale(free));
			each.scale = (float) (tall / caps * free / far);
			each.yaw = yaw + turned;
			each.pitch = -high * 0.75F;
			each.roll = roll;
			each.color = Music.color(Music.CHANGE.chosen() == 1 ? line : count);
			each.number = count;
			each.from = camera;
			each.born = now;
			each.stays = Mth.clamp(sung, 180F, Music.SHOWS.chosen() == 0 ? 2600F : 9000F) + (Music.STAY.chosen() == 2 ? 500F : 60F);
			WORDS.add(each);
		}
		while (WORDS.size() > MOST) {
			WORDS.remove(0);
		}
	}

	private static double free(LocalPlayer player, Vec3 camera, Vec3 direction, float far) {
		HitResult hit = player.level().clip(new ClipContext(camera, camera.add(direction.scale(far + 1)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS ? far : Math.max(1.6, Math.min(far, hit.getLocation().distanceTo(camera) * 0.82));
	}

	private static void draw(Flying each, PoseStack pose, SubmitNodeCollector collector, Vec3 camera, long now, float leaves) {
		float age = now - each.born;
		float in = Mth.clamp(age / 150F, 0F, 1F);
		float out = Mth.clamp((age - each.stays) / leaves, 0F, 1F);
		int comes = Music.COMES.chosen();
		if (comes > 0) {
			// The others take a bit longer than a pop.
			in = Cosmetics.ease(age, 0F, 340F);
		}
		float clear = Music.CLEAR.get() / 100F;
		float strength = in * (1F - out * out) * clear;
		if (strength < 0.03F) {
			return;
		}
		// Pops up a bit too big, settles, and grows again slowly while it goes.
		float left = 1F - in;
		int goes = Music.GOES.chosen();
		float size = 1F + 0.03F * Math.min(1F, age / 1500F);
		if (comes == 0) {
			size += 0.22F * Mth.sin(in * Mth.PI) - 0.45F * left * left;
		} else if (comes == 3) {
			size -= 0.6F * left;
		}
		size += goes == 0 ? 0.12F * out : goes == 1 ? -0.9F * out * out : goes == 3 ? 0.9F * out * out : goes == 4 ? -0.5F * out : 0F;
		float unit = each.scale * each.caps;
		float time = age / 1000F + each.number * 0.7F;
		int moves = Music.MOVES.chosen();
		float sway = moves == 2 ? 6F * Mth.sin(time * 2.2F) : 0F;
		if (moves == 3) {
			float beat = 1F - time * 2F % 1F;
			size *= 1F + 0.07F * beat * beat;
		}
		float spin = (comes == 3 ? -200F * left * left : 0F) + (goes == 4 ? 220F * out * out : 0F);
		float rise = unit * (0.1F * age / 1000F + (goes == 0 ? 0.5F : goes == 2 ? -2.2F : 0F) * out * out);
		rise += comes == 4 ? unit * 1.6F * left * left : comes == 5 ? -unit * 0.25F * left : 0F;
		rise += moves == 1 ? unit * 0.13F * Mth.sin(time * 1.8F) : 0F;
		if (Music.FOLLOW.chosen() == 1) {
			camera = each.from;
		}
		Matrix4f place = new Matrix4f().translation((float) (each.at.x - camera.x), (float) (each.at.y - camera.y) + rise, (float) (each.at.z - camera.z));
		place.rotateYXZ((180F - each.yaw) * RAD, -each.pitch * RAD, (each.roll + sway + spin) * RAD);
		if (comes == 2) {
			// From the side, one word from the left and the next from the right.
			place.translate((each.number % 2 == 0 ? -1F : 1F) * unit * 3.2F * left * left, 0F, 0F);
		}
		place.scale(each.scale * size, -each.scale * size, each.scale * size);
		if (Music.STYLE.chosen() == 1) {
			// The top of the letters goes to the right.
			place.mul(new Matrix4f().m10(-0.22F));
		}
		int layers = Music.DEPTH.chosen() * 3;
		float deep = each.caps * 0.045F;
		float x = -each.width / 2F;
		// The game puts the bottom of the letters 7 below the start, whatever the size of the font.
		float y = each.caps / 2F - 7F;
		int front = Music.CHANGE.chosen() == 2 && Music.COLOR.chosen() == 4 ? 0xFF000000 | Mth.hsvToRgb((now % 6000 / 6000F + each.number * 0.05F) % 1F, 0.5F, 1F) : each.color;
		int deepColor = switch (Music.DEEP.chosen()) {
			case 1 -> front;
			case 2 -> 0xFF000000;
			case 3 -> HudRenderer.ORANGE;
			default -> 0xFF1E1533;
		};
		int outline = switch (Music.OUTLINE.chosen()) {
			case 1 -> 0x101018;
			case 2 -> 0xFFFFFF;
			case 3 -> HudRenderer.ORANGE;
			default -> 0;
		};
		Font.DisplayMode mode = Music.WALLS.chosen() == 1 ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL;
		for (int i = layers; i >= 0; i--) {
			int color = i == 0 ? front : Ui.mix(front, deepColor, Music.DEEP.chosen() == 0 ? 0.42F + 0.36F * i / layers : 0.7F + 0.3F * i / layers);
			float seen = i == 0 ? strength : strength * strength * 0.9F;
			if (seen < 0.03F) {
				continue;
			}
			PoseStack layer = new PoseStack();
			layer.last().set(pose.last());
			layer.mulPose(place);
			layer.translate(deep * 0.35F * i, deep * 0.35F * i, -deep * i);
			collector.submitText(layer, x, y, each.text, false, mode, FULL_BRIGHT, Ui.alpha(color, seen), 0, i == 0 && Music.OUTLINE.chosen() > 0 ? Ui.alpha(outline, seen) : 0);
		}
	}
}

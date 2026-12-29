package com.bananaos;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Drawing helpers. All positions are in Windows "effective pixels", the unit Windows 11's own sizes are given in, and
 * are independent of Minecraft's GUI scale. Shapes land on whole screen pixels so edges stay crisp.
 *
 * <p>Call {@link #begin} before drawing and {@link #end} after; in between everything goes to that frame's graphics.
 */
public final class Ui {
	/** The Windows 11 text sizes. */
	public enum Type {
		CAPTION("caption", 12), BODY("body", 14), STRONG("strong", 14), SUBTITLE("subtitle", 20), TITLE("title", 28), CLOCK("clock", 104);

		private final FontDescription font;
		private final float size;

		Type(String name, float size) {
			this.font = font(name);
			this.size = size;
		}
	}

	public static final FontDescription MENU_FONT = font("menu");

	public static final int WHITE = 0xFFFFFFFF;
	public static final int MUTED = 0xFFABABAB;
	public static final int ACCENT = 0xFF4CC2FF;
	public static final int ON_ACCENT = 0xFF06202E;

	private static final Identifier WALLPAPER = BananaOs.gui("background");
	private static final Identifier WALLPAPER_BLUR = BananaOs.gui("background_blur");
	private static final Identifier SPINNER = BananaOs.gui("spinner");
	private static final float WALLPAPER_ASPECT = 16F / 9F;
	private static final int BASELINE = 7;

	private static GuiGraphicsExtractor graphics;
	private static float scale = 1F;
	private static int screenWidth;
	private static int screenHeight;
	private static Supplier<PlayerSkin> skin;
	@Nullable
	private static ScreenRectangle clipped;
	private static final ArrayDeque<ScreenRectangle> CLIPS = new ArrayDeque<>();
	private static float opacity = 1F;

	private record TextKey(Type type, Component text) {
	}

	private record FitKey(Type type, Component text, int width) {
	}

	private record Line(FormattedCharSequence text, float width) {
	}

	/** Texts as they were last measured. Working that out again for every frame is slow. */
	private static final Map<TextKey, Line> LINES = new HashMap<>();
	private static final Map<FitKey, Component> FITTED = new HashMap<>();
	private static final int MOST_LINES = 800;
	private static final long KEEP_LINES = 10_000;
	private static long linesSince;
	private static Language linesLanguage;

	private Ui() {
	}

	private static FontDescription font(String name) {
		return new FontDescription.Resource(BananaOs.id(name));
	}

	// --- frame and units ---

	/** Works out the scale: 100% on small windows, 125% at 1080p and more on bigger screens. */
	public static void measure() {
		var window = Minecraft.getInstance().getWindow();
		screenWidth = window.getWidth();
		screenHeight = window.getHeight();
		float wanted = Math.min(screenHeight / 864F, screenWidth / 1200F);
		scale = Math.max(1F, Math.round(wanted * 8F) / 8F);
	}

	public static void begin(GuiGraphicsExtractor target) {
		measure();
		forgetOldLines();
		graphics = target;
		clipped = null;
		CLIPS.clear();
		opacity = 1F;
		int guiScale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		graphics.pose().pushMatrix();
		graphics.pose().scale(1F / guiScale, 1F / guiScale);
	}

	public static void end() {
		graphics.pose().popMatrix();
	}

	/** Blurs everything drawn so far, the game included. Works once per frame. */
	public static void blurBehind() {
		graphics.nextStratum();
		graphics.blurBeforeThisStratum();
	}

	public static float width() {
		return screenWidth / scale;
	}

	public static float height() {
		return screenHeight / scale;
	}

	public static float scale() {
		return scale;
	}

	private static int px(float value) {
		return Math.round(value * scale);
	}

	/** Moves everything drawn until {@link #pop}. */
	public static void push(float x, float y) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(px(x), px(y));
	}

	public static void pop() {
		graphics.pose().popMatrix();
	}

	public static void clip(float x, float y, float w, float h) {
		graphics.enableScissor(px(x), px(y), px(x + w), px(y + h));
		ScreenRectangle area = new ScreenRectangle(px(x), px(y), px(x + w) - px(x), px(y + h) - px(y)).transformAxisAligned(graphics.pose());
		if (clipped != null) {
			CLIPS.push(clipped);
			ScreenRectangle both = clipped.intersection(area);
			area = both == null ? ScreenRectangle.empty() : both;
		}
		clipped = area;
	}

	public static void unclip() {
		graphics.disableScissor();
		clipped = CLIPS.poll();
	}

	// --- wallpaper ---

	/** Fills the screen with the wallpaper, cropping instead of stretching. {@code blur} fades to the frosted copy. */
	public static void wallpaper(float blur) {
		if (blur < 1F) {
			cover(WALLPAPER, WHITE);
		}
		if (blur > 0.01F) {
			cover(WALLPAPER_BLUR, alpha(0xFFFFFF, blur));
		}
	}

	private static void cover(Identifier texture, int color) {
		int w = coverWidth();
		int h = coverHeight();
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, (screenWidth - w) / 2, (screenHeight - h) / 2, 0, 0, w, h, w, h, color);
	}

	private static int coverWidth() {
		return Math.max(screenWidth, Mth.ceil(screenHeight * WALLPAPER_ASPECT));
	}

	private static int coverHeight() {
		return Math.max(screenHeight, Mth.ceil(screenWidth / WALLPAPER_ASPECT));
	}

	// --- shapes ---

	public static void rect(float x, float y, float w, float h, int color) {
		graphics.fill(px(x), px(y), px(x + w), px(y + h), seen(color));
	}

	/** Line one screen pixel thick. */
	public static void line(float x, float y, float w, int color) {
		graphics.fill(px(x), px(y), px(x + w), px(y) + 1, seen(color));
	}

	public static void round(float x, float y, float w, float h, float radius, int color) {
		fillRound(px(x), px(y), px(x + w), px(y + h), px(radius), color, true, true);
	}

	/** Rounded only at the top or the bottom, for the header and footer strips of a panel. */
	public static void roundTop(float x, float y, float w, float h, float radius, int color) {
		fillRound(px(x), px(y), px(x + w), px(y + h), px(radius), color, true, false);
	}

	public static void roundBottom(float x, float y, float w, float h, float radius, int color) {
		fillRound(px(x), px(y), px(x + w), px(y + h), px(radius), color, false, true);
	}

	private static void fillRound(int l, int t, int r, int b, int radius, int color, boolean top, boolean bottom) {
		color = seen(color);
		if (color >>> 24 > 0) {
			new Shapes.Round(graphics, clipped, l, t, r, b, radius, color, 0, top, bottom).draw(graphics);
		}
	}

	/** Thin rounded outline just inside the given area. */
	public static void stroke(float x, float y, float w, float h, float radius, int color) {
		card(x, y, w, h, radius, 0, color);
	}

	/** Rounded area with a thin outline. */
	public static void card(float x, float y, float w, float h, float radius, int fill, int outline) {
		new Shapes.Round(graphics, clipped, px(x), px(y), px(x + w), px(y + h), px(radius), seen(fill), seen(outline), true, true).draw(graphics);
	}

	/** Light coming in from the edges of the screen; {@code step} is a twelfth of how far it reaches. */
	public static void edgeGlow(float step, int color) {
		new Shapes.Glow(graphics, clipped, screenWidth, screenHeight, px(step), color).draw(graphics);
	}

	/** Floating panel: soft shadow, frosted wallpaper, tint and a thin edge. */
	public static void panel(float x, float y, float w, float h, float radius, int tint) {
		int l = px(x), t = px(y), r = px(x + w), b = px(y + h), rad = px(radius);
		for (int i = 7; i > 0; i--) {
			int grow = px(i * 2.5F);
			fillRound(l - grow, t - grow / 2, r + grow, b + grow + px(4), rad + grow, 0x09000000, true, true);
		}
		float pictureW = coverWidth();
		float pictureH = coverHeight();
		new Shapes.Cutout(graphics, clipped, WALLPAPER_BLUR, l, t, r, b, rad, (screenWidth - pictureW) / 2F, (screenHeight - pictureH) / 2F, pictureW, pictureH).draw(graphics);
		fillRound(l, t, r, b, rad, tint, true, true);
	}

	/** Copies the part of the blurred wallpaper that lies behind the given pixels. */
	private static void frost(int l, int t, int r, int b) {
		float w = coverWidth();
		float h = coverHeight();
		float left = (screenWidth - w) / 2F;
		float top = (screenHeight - h) / 2F;
		graphics.blit(WALLPAPER_BLUR, l, t, r, b, (l - left) / w, (r - left) / w, (t - top) / h, (b - top) / h);
	}

	/** Frosted bar across the bottom of the screen. */
	public static void taskbar(float height) {
		int top = screenHeight - px(height);
		frost(0, top, screenWidth, screenHeight);
		graphics.fill(0, top, screenWidth, screenHeight, 0xD91C1F24);
		graphics.fill(0, top, screenWidth, top + 1, 0x24FFFFFF);
	}

	// --- pictures ---

	private static void picture(Identifier texture, float x, float y, float size, int color) {
		int s = px(size);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, px(x), px(y), 0, 0, s, s, s, s, seen(color));
	}

	/** Full-colour app icon, using the drawn size that is closest to what is needed. */
	public static void icon(String name, float x, float y, float size, float alpha) {
		int needed = px(size);
		int drawn = needed <= 34 ? 32 : needed <= 70 ? 64 : 128;
		picture(BananaOs.id("textures/icons/" + name + "_" + drawn + ".png"), x, y, size, alpha(0xFFFFFF, alpha));
	}

	/** Thin single-colour system symbol. */
	public static void symbol(String name, float x, float y, float size, int color) {
		picture(BananaOs.id("textures/symbols/" + name + "_" + (px(size) <= 26 ? 24 : 48) + ".png"), x, y, size, color);
	}

	public static void logo(float x, float y, float size, float alpha) {
		picture(BananaOs.gui("logo"), x, y, size, alpha(0xFFFFFF, alpha));
	}

	/** Turning loading ring that speeds up and slows down once per turn. */
	public static void spinner(float centerX, float centerY, float size, long time, float alpha) {
		double turn = time / 1100.0 * Math.PI * 2;
		int s = px(size);
		graphics.pose().pushMatrix();
		graphics.pose().translate(px(centerX), px(centerY));
		graphics.pose().rotate((float) (turn + 0.6 * Math.sin(turn)));
		graphics.blit(RenderPipelines.GUI_TEXTURED, SPINNER, -s / 2, -s / 2, 0, 0, s, s, s, s, alpha(0xFFFFFF, alpha));
		graphics.pose().popMatrix();
	}

	/** The player's head cut to a circle, like a Windows account picture. */
	public static void avatar(float x, float y, float size) {
		if (skin == null) {
			Minecraft minecraft = Minecraft.getInstance();
			skin = minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false);
		}
		Identifier texture = skin.get().body().texturePath();
		int l = px(x), t = px(y), d = px(size);
		int ring = Math.max(1, d / 64);
		fillRound(l - ring, t - ring, l + d + ring, t + d + ring, d / 2 + ring, 0xD0FFFFFF, true, true);
		Shapes.Head head = new Shapes.Head(graphics, clipped, texture, l, t, d);
		head.tint = seen(WHITE);
		head.draw(graphics);
	}

	/** An item the way it looks in a slot, but without count and durability. */
	public static void item(ItemStack stack, float x, float y, float size) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(px(x), px(y));
		graphics.pose().scale(px(size) / 16F, px(size) / 16F);
		graphics.item(stack, 0, 0);
		graphics.pose().popMatrix();
	}

	/** An item as in a slot, with count and durability. */
	public static void slotItem(LivingEntity owner, ItemStack stack, float x, float y, float size, int seed) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(px(x), px(y));
		graphics.pose().scale(px(size) / 16F, px(size) / 16F);
		graphics.item(owner, stack, 0, 0, seed);
		graphics.itemDecorations(Minecraft.getInstance().font, stack, 0, 0);
		graphics.pose().popMatrix();
	}

	public static Component username() {
		return Component.literal(Minecraft.getInstance().getUser().getName());
	}

	// --- text ---

	private static Component styled(Type type, Component text) {
		return text.copy().withStyle(style -> style.withFont(type.font));
	}

	private static void forgetOldLines() {
		long now = Util.getMillis();
		if (LINES.size() > MOST_LINES || now - linesSince > KEEP_LINES || linesLanguage != Language.getInstance()) {
			LINES.clear();
			FITTED.clear();
			linesSince = now;
			linesLanguage = Language.getInstance();
		}
	}

	private static Line line(Type type, Component text) {
		TextKey key = new TextKey(type, text);
		Line line = LINES.get(key);
		if (line == null) {
			Component styled = styled(type, text);
			line = new Line(styled.getVisualOrderText(), Minecraft.getInstance().font.width(styled));
			LINES.put(key, line);
		}
		return line;
	}

	public static float textWidth(Type type, Component text) {
		return line(type, text).width;
	}

	/** Draws text vertically centred on {@code centerY}. */
	public static void text(Type type, Component text, float x, float centerY, int color) {
		color = seen(color);
		if (color >>> 24 < 4) {
			return;
		}
		// The game puts the baseline a fixed distance below y whatever the font size; capitals are about 0.72 of the size.
		graphics.pose().pushMatrix();
		graphics.pose().translate(px(x), Math.round((centerY + type.size * 0.36F) * scale));
		graphics.pose().scale(scale, scale);
		graphics.text(Minecraft.getInstance().font, line(type, text).text, 0, -BASELINE, color, false);
		graphics.pose().popMatrix();
	}

	public static void centered(Type type, Component text, float centerX, float centerY, int color) {
		text(type, text, centerX - textWidth(type, text) / 2F, centerY, color);
	}

	public static void right(Type type, Component text, float rightX, float centerY, int color) {
		text(type, text, rightX - textWidth(type, text), centerY, color);
	}

	/** Shortens text that is too long, ending it with dots. */
	public static Component fit(Type type, Component text, float width) {
		return textWidth(type, text) <= width ? text : FITTED.computeIfAbsent(new FitKey(type, text, (int) width), key -> shorten(type, text.getString(), width));
	}

	private static Component shorten(Type type, String text, float width) {
		while (!text.isEmpty() && Minecraft.getInstance().font.width(styled(type, Component.literal(text + "..."))) > width) {
			text = text.substring(0, text.length() - 1);
		}
		return Component.literal(text.stripTrailing() + "...");
	}

	// --- effects ---

	/** Strength of everything drawn from now on, from 0 to 1. */
	public static void opacity(float strength) {
		opacity = Mth.clamp(strength, 0F, 1F);
	}

	private static int seen(int color) {
		return opacity >= 1F ? color : fade(color, opacity);
	}

	/** Grows or shrinks everything drawn until {@link #pop} around a point. */
	public static void pushScale(float centerX, float centerY, float size) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(px(centerX), px(centerY));
		graphics.pose().scale(size, size);
		graphics.pose().translate(-px(centerX), -px(centerY));
	}

	/** Soft light or shadow around a rounded area, reaching {@code spread} further out. */
	public static void glow(float x, float y, float w, float h, float radius, float spread, int color) {
		if (seen(color) >>> 24 > 0) {
			new Shapes.Soft(graphics, clipped, px(x), px(y), px(x + w), px(y + h), px(radius), Math.max(1, px(spread)), seen(color)).draw(graphics);
		}
	}

	/** Rounded area that changes colour from left to right. */
	public static void gradient(float x, float y, float w, float h, float radius, int left, int right) {
		if ((seen(left) | seen(right)) >>> 24 > 0) {
			new Shapes.Gradient(graphics, clipped, px(x), px(y), px(x + w), px(y + h), px(radius), seen(left), seen(right)).draw(graphics);
		}
	}

	/** Small lights floating up over the whole screen. */
	public static void sparks(long time, int count, int color) {
		float[] spots = new float[count * 4];
		for (int i = 0; i < count; i++) {
			// Every light has its own fixed place, speed and size.
			double seed = i * 0.6180339887 % 1;
			double other = i * 0.7548776662 % 1;
			double climbed = (time / (9000.0 + 11000 * other) + seed * 7) % 1;
			spots[i * 4] = (float) ((seed + 0.02 * Math.sin(time / 1700.0 + i)) * screenWidth);
			spots[i * 4 + 1] = (float) (1.05 - 1.1 * climbed) * screenHeight;
			spots[i * 4 + 2] = (float) (2 + 5 * other) * scale;
			spots[i * 4 + 3] = (float) (Math.sin(climbed * Math.PI) * (0.45 + 0.55 * Math.sin(time / 600.0 + i * 2.4)));
		}
		new Shapes.Sparks(graphics, clipped, screenWidth, screenHeight, spots, seen(color)).draw(graphics);
	}

	public static void graph(float x, float y, float w, float h, float[] values, int color) {
		new Shapes.Graph(graphics, clipped, px(x), px(y), px(x + w), px(y + h), values, seen(color), Math.max(1F, 1.5F * scale)).draw(graphics);
	}

	/** The player, looking at the mouse. Always drawn at full size and strength. */
	public static void player(float x, float y, float w, float h, float mouseX, float mouseY, LivingEntity player) {
		float gui = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		int top = Math.round(px(y) / gui);
		int bottom = Math.round(px(y + h) / gui);
		graphics.pose().pushMatrix();
		graphics.pose().identity();
		// Moved down a little to leave room for what is on the head.
		InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, Math.round(px(x) / gui), top, Math.round(px(x + w) / gui), bottom, Math.round((bottom - top) / 2.8F), 0.22F, px(mouseX) / gui, px(mouseY) / gui, player);
		graphics.pose().popMatrix();
	}

	// --- colours and movement ---

	/** A colour between two others, with its alpha. */
	public static int mix(int a, int b, float amount) {
		float t = Mth.clamp(amount, 0F, 1F);
		int color = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			color |= Math.round((a >>> shift & 0xFF) * (1F - t) + (b >>> shift & 0xFF) * t) << shift;
		}
		return color;
	}

	/** Replaces the alpha of a colour. */
	public static int alpha(int rgb, float alpha) {
		return Math.round(Mth.clamp(alpha, 0F, 1F) * 255F) << 24 | rgb & 0xFFFFFF;
	}

	/** Multiplies the alpha a colour already has. */
	public static int fade(int argb, float amount) {
		return alpha(argb, (argb >>> 24) / 255F * amount);
	}

	/** Puts a colour on top of a solid one. */
	public static int over(int below, int above) {
		float a = (above >>> 24) / 255F;
		int color = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) {
			color |= Math.round((below >> shift & 0xFF) * (1F - a) + (above >> shift & 0xFF) * a) << shift;
		}
		return color;
	}

	/** How much of the way to go in a frame of this length, so movement looks the same at any frame rate. */
	public static float approach(float frameMillis, float speedMillis) {
		return 1F - (float) Math.exp(-frameMillis / speedMillis);
	}

	public static float easeOut(float t) {
		float inv = 1F - Mth.clamp(t, 0F, 1F);
		return 1F - inv * inv * inv;
	}
}

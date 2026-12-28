package com.bananaos;

import com.bananaos.mixin.GuiGraphicsExtractorAccessor;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Shapes made of many small rectangles that reach the game as one piece. Minecraft compares every piece of the interface
 * with the ones before it, so drawing the rows of rounded corners separately gets slow very quickly.
 */
final class Shapes {
	private Shapes() {
	}

	private abstract static class Shape implements GuiElementRenderState {
		private final Matrix3x2fc pose;
		@Nullable
		private final ScreenRectangle scissor;
		@Nullable
		private final ScreenRectangle bounds;
		/** Put over pictures. */
		int tint = -1;

		Shape(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, int l, int t, int r, int b) {
			this.pose = new Matrix3x2f(graphics.pose());
			this.scissor = scissor;
			ScreenRectangle area = new ScreenRectangle(l, t, Math.max(0, r - l), Math.max(0, b - t)).transformMaxBounds(this.pose);
			this.bounds = scissor == null ? area : scissor.intersection(area);
		}

		void draw(GuiGraphicsExtractor graphics) {
			((GuiGraphicsExtractorAccessor) graphics).bananaos$state().addGuiElement(this);
		}

		void point(VertexConsumer out, float x, float y, int color) {
			out.addVertexWith2DPose(this.pose, x, y).setColor(color);
		}

		void quad(VertexConsumer out, int l, int t, int r, int b, int color) {
			if (l < r && t < b) {
				out.addVertexWith2DPose(this.pose, l, t).setColor(color);
				out.addVertexWith2DPose(this.pose, l, b).setColor(color);
				out.addVertexWith2DPose(this.pose, r, b).setColor(color);
				out.addVertexWith2DPose(this.pose, r, t).setColor(color);
			}
		}

		void quad(VertexConsumer out, int l, int t, int r, int b, float u0, float u1, float v0, float v1) {
			out.addVertexWith2DPose(this.pose, l, t).setUv(u0, v0).setColor(this.tint);
			out.addVertexWith2DPose(this.pose, l, b).setUv(u0, v1).setColor(this.tint);
			out.addVertexWith2DPose(this.pose, r, b).setUv(u1, v1).setColor(this.tint);
			out.addVertexWith2DPose(this.pose, r, t).setUv(u1, v0).setColor(this.tint);
		}

		@Override
		public RenderPipeline pipeline() {
			return RenderPipelines.GUI;
		}

		@Override
		public TextureSetup textureSetup() {
			return TextureSetup.noTexture();
		}

		@Override
		@Nullable
		public ScreenRectangle scissorArea() {
			return this.scissor;
		}

		@Override
		@Nullable
		public ScreenRectangle bounds() {
			return this.bounds;
		}
	}

	/** How far each row of a rounded corner is moved in, worked out once per size. */
	private record Corner(int[] inset, float[] edge, int[] from) {
		private static final Corner[] KNOWN = new Corner[512];

		static Corner of(int radius) {
			if (radius >= KNOWN.length) {
				return create(radius);
			}
			Corner corner = KNOWN[radius];
			if (corner == null) {
				KNOWN[radius] = corner = create(radius);
			}
			return corner;
		}

		private static Corner create(int radius) {
			int[] inset = new int[radius];
			float[] edge = new float[radius];
			int[] from = new int[radius];
			for (int i = 0; i < radius; i++) {
				double dy = radius - i - 0.5;
				double exact = radius - Math.sqrt(radius * radius - dy * dy);
				inset[i] = Mth.ceil(exact);
				edge[i] = (float) (inset[i] - exact);
				from[i] = (int) Math.floor(exact);
			}
			return new Corner(inset, edge, from);
		}
	}

	/** Rounded rectangle, filled and then outlined; either colour may be 0 for none. */
	static class Round extends Shape {
		private final int l;
		private final int t;
		private final int r;
		private final int b;
		private final int radius;
		private final int fill;
		private final int outline;
		private final boolean top;
		private final boolean bottom;

		Round(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, int l, int t, int r, int b, int radius, int fill, int outline, boolean top, boolean bottom) {
			super(graphics, scissor, l, t, r, b);
			this.l = l;
			this.t = t;
			this.r = r;
			this.b = b;
			this.radius = Math.max(0, Math.min(radius, Math.min(r - l, b - t) / 2));
			this.fill = fill;
			this.outline = outline;
			this.top = top;
			this.bottom = bottom;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			Corner corner = Corner.of(this.radius);
			if (this.fill >>> 24 > 0) {
				this.fill(out, corner);
			}
			if (this.outline >>> 24 > 0) {
				this.outline(out, corner);
			}
		}

		private void fill(VertexConsumer out, Corner corner) {
			for (int i = 0; i < this.radius; ) {
				int inset = corner.inset[i];
				int end = i + 1;
				while (end < this.radius && corner.inset[end] == inset) {
					end++;
				}
				this.rows(out, this.l + inset, this.r - inset, i, end, this.fill);
				for (; i < end; i++) {
					int edge = Ui.fade(this.fill, corner.edge[i]);
					if (inset > 0 && edge >>> 24 > 3) {
						this.rows(out, this.l + inset - 1, this.l + inset, i, i + 1, edge);
						this.rows(out, this.r - inset, this.r - inset + 1, i, i + 1, edge);
					}
				}
			}
			this.quad(out, this.l, this.top ? this.t + this.radius : this.t, this.r, this.bottom ? this.b - this.radius : this.b, this.fill);
		}

		/** The same rows counted from the top and from the bottom. */
		private void rows(VertexConsumer out, int l, int r, int from, int to, int color) {
			if (this.top) {
				this.quad(out, l, this.t + from, r, this.t + to, color);
			}
			if (this.bottom) {
				this.quad(out, l, this.b - to, r, this.b - from, color);
			}
		}

		private void outline(VertexConsumer out, Corner corner) {
			for (int i = 0; i < this.radius; i++) {
				int from = corner.from[i];
				int to = i == 0 ? this.radius : Math.max(from + 1, corner.from[i - 1]);
				this.rows(out, this.l + from, this.l + to, i, i + 1, this.outline);
				this.rows(out, this.r - to, this.r - from, i, i + 1, this.outline);
			}
			this.rows(out, this.l + this.radius, this.r - this.radius, 0, 1, this.outline);
			this.quad(out, this.l, this.t + this.radius, this.l + 1, this.b - this.radius, this.outline);
			this.quad(out, this.r - 1, this.t + this.radius, this.r, this.b - this.radius, this.outline);
		}
	}

	/** Light coming in from the edges of the screen, strongest at the border. */
	static final class Glow extends Shape {
		private static final int STEPS = 12;
		private final int w;
		private final int h;
		private final int step;
		private final int color;

		Glow(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, int w, int h, int step, int color) {
			super(graphics, scissor, 0, 0, w, h);
			this.w = w;
			this.h = h;
			this.step = step;
			this.color = color;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			for (int i = 0; i < STEPS; i++) {
				int shade = Ui.fade(this.color, (STEPS - i) * (STEPS - i) / (float) (STEPS * STEPS));
				int from = i * this.step;
				int to = from + this.step;
				this.quad(out, from, from, this.w - from, to, shade);
				this.quad(out, from, this.h - to, this.w - from, this.h - from, shade);
				this.quad(out, from, to, to, this.h - to, shade);
				this.quad(out, this.w - to, to, this.w - from, this.h - to, shade);
			}
		}
	}

	private abstract static class Picture extends Shape {
		private final TextureSetup texture;

		Picture(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, Identifier picture, int l, int t, int r, int b) {
			super(graphics, scissor, l, t, r, b);
			var loaded = Minecraft.getInstance().getTextureManager().getTexture(picture);
			this.texture = TextureSetup.singleTexture(loaded.getTextureView(), loaded.getSampler());
		}

		@Override
		public RenderPipeline pipeline() {
			return RenderPipelines.GUI_TEXTURED;
		}

		@Override
		public TextureSetup textureSetup() {
			return this.texture;
		}
	}

	/** The face and hat of a skin, cut to a circle. */
	static final class Head extends Picture {
		private final int x;
		private final int y;
		private final int size;

		Head(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, Identifier skin, int x, int y, int size) {
			super(graphics, scissor, skin, x, y, x + size, y + size);
			this.x = x;
			this.y = y;
			this.size = size;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			this.layer(out, 8);
			this.layer(out, 40);
		}

		private void layer(VertexConsumer out, int skinX) {
			int d = this.size;
			for (int row = 0; row < d; ) {
				int inset = this.inset(row);
				int end = row + 1;
				while (end < d && this.inset(end) == inset) {
					end++;
				}
				this.quad(out, this.x + inset, this.y + row, this.x + d - inset, this.y + end,
					(skinX + 8F * inset / d) / 64F, (skinX + 8F * (d - inset) / d) / 64F, (8 + 8F * row / d) / 64F, (8 + 8F * end / d) / 64F);
				row = end;
			}
		}

		private int inset(int row) {
			double dy = this.size / 2.0 - row - 0.5;
			return Mth.ceil(this.size / 2.0 - Math.sqrt(this.size * this.size / 4.0 - dy * dy));
		}
	}

	/** Rounded piece of a picture that covers the area from {@code left}, {@code top} with the given size. */
	static final class Cutout extends Picture {
		private final int l;
		private final int t;
		private final int r;
		private final int b;
		private final int radius;
		private final float left;
		private final float top;
		private final float w;
		private final float h;

		Cutout(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, Identifier picture, int l, int t, int r, int b, int radius, float left, float top, float w, float h) {
			super(graphics, scissor, picture, l, t, r, b);
			this.l = l;
			this.t = t;
			this.r = r;
			this.b = b;
			this.radius = radius;
			this.left = left;
			this.top = top;
			this.w = w;
			this.h = h;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			Corner corner = Corner.of(this.radius);
			for (int i = 0; i < this.radius; ) {
				int inset = corner.inset[i];
				int end = i + 1;
				while (end < this.radius && corner.inset[end] == inset) {
					end++;
				}
				this.part(out, this.l + inset, this.t + i, this.r - inset, this.t + end);
				this.part(out, this.l + inset, this.b - end, this.r - inset, this.b - i);
				i = end;
			}
			this.part(out, this.l, this.t + this.radius, this.r, this.b - this.radius);
		}

		private void part(VertexConsumer out, int l, int t, int r, int b) {
			if (l < r && t < b) {
				this.quad(out, l, t, r, b, (l - this.left) / this.w, (r - this.left) / this.w, (t - this.top) / this.h, (b - this.top) / this.h);
			}
		}
	}

	/** Light or shadow around a rounded area, and under it, that fades out softly. */
	static final class Soft extends Shape {
		private static final int BANDS = 4;
		private static final int TURNS = 6;
		private final float l;
		private final float t;
		private final float r;
		private final float b;
		private final float radius;
		private final float spread;
		private final int color;

		Soft(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, int l, int t, int r, int b, int radius, int spread, int color) {
			super(graphics, scissor, l - spread, t - spread, r + spread, b + spread);
			this.l = l;
			this.t = t;
			this.r = r;
			this.b = b;
			this.radius = Math.max(0, Math.min(radius, Math.min(r - l, b - t) / 2F));
			this.spread = spread;
			this.color = color;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			float x0 = this.l + this.radius;
			float x1 = this.r - this.radius;
			float y0 = this.t + this.radius;
			float y1 = this.b - this.radius;
			for (int band = this.radius > 0 ? -1 : 0; band < BANDS; band++) {
				float near = band < 0 ? 0 : this.radius + this.spread * band / BANDS;
				float far = this.radius + this.spread * (band + 1) / BANDS;
				int inner = this.shade(Math.max(0, band));
				int outer = this.shade(band + 1);
				this.side(out, x0, x1, y0 - far, y0 - near, outer, inner);
				this.side(out, x0, x1, y1 + near, y1 + far, inner, outer);
				this.upright(out, x0 - far, x0 - near, y0, y1, outer, inner);
				this.upright(out, x1 + near, x1 + far, y0, y1, inner, outer);
				for (int corner = 0; corner < 4; corner++) {
					float cx = corner == 0 || corner == 3 ? x1 : x0;
					float cy = corner < 2 ? y1 : y0;
					for (int i = 0; i < TURNS; i++) {
						double a = (corner + i / (double) TURNS) * Math.PI / 2;
						double z = (corner + (i + 1) / (double) TURNS) * Math.PI / 2;
						this.point(out, cx + near * (float) Math.cos(z), cy + near * (float) Math.sin(z), inner);
						this.point(out, cx + far * (float) Math.cos(z), cy + far * (float) Math.sin(z), outer);
						this.point(out, cx + far * (float) Math.cos(a), cy + far * (float) Math.sin(a), outer);
						this.point(out, cx + near * (float) Math.cos(a), cy + near * (float) Math.sin(a), inner);
					}
				}
			}
			this.side(out, x0, x1, y0, y1, this.color, this.color);
		}

		private int shade(int band) {
			float left = 1F - band / (float) BANDS;
			return Ui.fade(this.color, left * left);
		}

		private void side(VertexConsumer out, float l, float r, float t, float b, int above, int below) {
			if (l < r && t < b) {
				this.point(out, l, t, above);
				this.point(out, l, b, below);
				this.point(out, r, b, below);
				this.point(out, r, t, above);
			}
		}

		private void upright(VertexConsumer out, float l, float r, float t, float b, int left, int right) {
			if (l < r && t < b) {
				this.point(out, l, t, left);
				this.point(out, l, b, left);
				this.point(out, r, b, right);
				this.point(out, r, t, right);
			}
		}
	}

	/** Rounded rectangle that changes colour from left to right. */
	static final class Gradient extends Round {
		private final int left;
		private final int right;
		private final int from;
		private final int to;

		Gradient(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, int l, int t, int r, int b, int radius, int left, int right) {
			super(graphics, scissor, l, t, r, b, radius, Ui.WHITE, 0, true, true);
			this.left = left;
			this.right = right;
			this.from = l;
			this.to = Math.max(l + 1, r);
		}

		@Override
		void quad(VertexConsumer out, int l, int t, int r, int b, int color) {
			if (l < r && t < b) {
				int start = this.at(l, color);
				int end = this.at(r, color);
				this.point(out, l, t, start);
				this.point(out, l, b, start);
				this.point(out, r, b, end);
				this.point(out, r, t, end);
			}
		}

		private int at(int x, int color) {
			return Ui.fade(Ui.mix(this.left, this.right, (x - this.from) / (float) (this.to - this.from)), (color >>> 24) / 255F);
		}
	}

	/** Many small round lights. */
	static final class Sparks extends Shape {
		private final float[] spots;
		private final int color;

		/** @param spots x, y, size and strength of each */
		Sparks(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, int w, int h, float[] spots, int color) {
			super(graphics, scissor, 0, 0, w, h);
			this.spots = spots;
			this.color = color;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			for (int i = 0; i < this.spots.length; i += 4) {
				float x = this.spots[i];
				float y = this.spots[i + 1];
				float size = this.spots[i + 2];
				int middle = Ui.fade(this.color, this.spots[i + 3]);
				int edge = Ui.fade(this.color, 0);
				for (int part = 0; part < 4; part++) {
					double a = part * Math.PI / 2;
					this.point(out, x, y, middle);
					for (int step = 2; step >= 0; step--) {
						this.point(out, x + size * (float) Math.cos(a + step * Math.PI / 4), y + size * (float) Math.sin(a + step * Math.PI / 4), edge);
					}
				}
			}
		}
	}

	/** Line through values with the colour fading out below it. */
	static final class Graph extends Shape {
		private final int l;
		private final int t;
		private final int r;
		private final int b;
		private final float[] values;
		private final int color;
		private final float thick;

		Graph(GuiGraphicsExtractor graphics, @Nullable ScreenRectangle scissor, int l, int t, int r, int b, float[] values, int color, float thick) {
			super(graphics, scissor, l, t - 2, r, b + 2);
			this.l = l;
			this.t = t;
			this.r = r;
			this.b = b;
			this.values = values;
			this.color = color;
			this.thick = thick;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			float most = 1;
			for (float value : this.values) {
				most = Math.max(most, value);
			}
			int top = Ui.fade(this.color, 0.4F);
			int none = Ui.fade(this.color, 0);
			for (int i = 1; i < this.values.length; i++) {
				float x0 = this.l + (this.r - this.l) * (i - 1F) / (this.values.length - 1);
				float x1 = this.l + (this.r - this.l) * (float) i / (this.values.length - 1);
				float y0 = this.b - (this.b - this.t) * this.values[i - 1] / most;
				float y1 = this.b - (this.b - this.t) * this.values[i] / most;
				this.point(out, x0, y0, top);
				this.point(out, x0, this.b, none);
				this.point(out, x1, this.b, none);
				this.point(out, x1, y1, top);
				this.point(out, x0, y0 - this.thick, this.color);
				this.point(out, x0, y0, this.color);
				this.point(out, x1, y1, this.color);
				this.point(out, x1, y1 - this.thick, this.color);
			}
		}
	}
}

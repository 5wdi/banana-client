package com.bananaos.client;

import java.util.ArrayList;
import java.util.List;

/** Small solid things made of flat sides, about one block big: x to the side, y up. Made once and drawn by {@link EffectMesh}. */
final class EffectShape {
	private static final int YELLOW = 0xFFFFD83A;
	private static final int RIPE = 0xFFF2BC1E;
	private static final int PALE = 0xFFFFEC8A;
	private static final int TIP = 0xFF5E3E18;

	static final EffectShape BANANA = banana(9, 6);
	static final EffectShape SMALL_BANANA = banana(5, 5);
	static final EffectShape PEEL = peel();
	static final EffectShape HEART = heart(28, false);
	static final EffectShape SMALL_HEART = heart(14, true);
	static final EffectShape CRYSTAL = crystal();
	static final EffectShape CUBE = cube();
	static final EffectShape BALL = ball();
	static final EffectShape ROCKET = rocket();
	static final EffectShape[] LEAVES = {leaf(1), leaf(2), leaf(3)};

	/** The corners of every side, 4 times x, y, z. */
	final float[] points;
	final int[] colors;
	/** Seen from both sides, like a leaf. */
	final boolean flat;
	/** Which picture of the texture is on it: 0 for plain, or one of the leaves. */
	final int picture;

	private EffectShape(Builder builder, boolean flat, int picture) {
		this.points = new float[builder.sides.size() * 12];
		this.colors = new int[builder.sides.size()];
		for (int i = 0; i < this.colors.length; i++) {
			System.arraycopy(builder.sides.get(i), 0, this.points, i * 12, 12);
			this.colors[i] = builder.colors.get(i);
		}
		this.flat = flat;
		this.picture = picture;
	}

	/** Collects sides and turns them the right way round: away from a point inside. */
	private static final class Builder {
		private final List<float[]> sides = new ArrayList<>();
		private final List<Integer> colors = new ArrayList<>();

		private void add(int color, float[] a, float[] b, float[] c, float[] d, float insideX, float insideY, float insideZ) {
			float ux = c[0] - a[0];
			float uy = c[1] - a[1];
			float uz = c[2] - a[2];
			float vx = d[0] - b[0];
			float vy = d[1] - b[1];
			float vz = d[2] - b[2];
			float out = (uy * vz - uz * vy) * ((a[0] + c[0]) / 2 - insideX) + (uz * vx - ux * vz) * ((a[1] + c[1]) / 2 - insideY) + (ux * vy - uy * vx) * ((a[2] + c[2]) / 2 - insideZ);
			float[] second = out < 0 ? d : b;
			float[] fourth = out < 0 ? b : d;
			this.sides.add(new float[] {a[0], a[1], a[2], second[0], second[1], second[2], c[0], c[1], c[2], fourth[0], fourth[1], fourth[2]});
			this.colors.add(color);
		}
	}

	private static float[] at(double x, double y, double z) {
		return new float[] {(float) x, (float) y, (float) z};
	}

	/** Bent like a smile, with a stem on the right end. */
	private static EffectShape banana(int segments, int around) {
		Builder builder = new Builder();
		float[][][] rings = new float[segments + 1][around][];
		double[][] middle = new double[segments + 1][];
		for (int i = 0; i <= segments; i++) {
			double along = i / (double) segments;
			double angle = (along - 0.5) * 2.1;
			double thick = 0.145 * Math.pow(Math.sin(Math.PI * (0.1 + 0.8 * along)), 0.7);
			if (i == 0) {
				thick = 0.045;
			} else if (i == segments) {
				thick = 0.05;
			}
			middle[i] = new double[] {Math.sin(angle) * 0.5, 0.36 - Math.cos(angle) * 0.5};
			for (int j = 0; j < around; j++) {
				double turn = (j + 0.5) * Math.PI * 2 / around;
				double out = 0.5 + Math.cos(turn) * thick;
				rings[i][j] = at(Math.sin(angle) * out, 0.36 - Math.cos(angle) * out, Math.sin(turn) * thick);
			}
		}
		for (int i = 0; i < segments; i++) {
			float x = (float) (middle[i][0] + middle[i + 1][0]) / 2;
			float y = (float) (middle[i][1] + middle[i + 1][1]) / 2;
			for (int j = 0; j < around; j++) {
				int next = (j + 1) % around;
				int color = i == segments - 1 ? 0xFFB9A53A : j % 2 == 0 ? YELLOW : j == around / 2 ? PALE : RIPE;
				builder.add(color, rings[i][j], rings[i][next], rings[i + 1][next], rings[i + 1][j], x, y, 0);
			}
		}
		for (int end = 0; end <= segments; end += segments) {
			// The dark ends: a short stub each.
			double angle = (end / (double) segments - 0.5) * 2.1;
			double side = end == 0 ? -1 : 1;
			double longer = end == 0 ? 0.03 : 0.13;
			float[] tip = at(middle[end][0] + side * Math.cos(angle) * longer, middle[end][1] + side * Math.sin(angle) * longer, 0);
			for (int j = 0; j < around; j++) {
				builder.add(TIP, rings[end][j], rings[end][(j + 1) % around], tip, tip, (float) middle[end][0], (float) middle[end][1], 0);
			}
		}
		return new EffectShape(builder, false, 0);
	}

	/** An empty peel lying on its four flaps. */
	private static EffectShape peel() {
		Builder builder = new Builder();
		float[] top = at(0, 0.34, 0);
		for (int i = 0; i < 4; i++) {
			double angle = i * Math.PI / 2 + 0.3;
			double x = Math.cos(angle);
			double z = Math.sin(angle);
			float[] left = at(x * 0.24 - z * 0.12, 0.24, z * 0.24 + x * 0.12);
			float[] right = at(x * 0.24 + z * 0.12, 0.24, z * 0.24 - x * 0.12);
			float[] end = at(x * 0.62, 0.02, z * 0.62);
			builder.add(RIPE, top, left, right, right, 0, 0, 0);
			builder.add(YELLOW, left, right, end, end, 0, 0, 0);
			builder.add(TIP, top, at(x * 0.05, 0.36, z * 0.05), at(0, 0.5, 0), at(0, 0.5, 0), 0, 0, 0);
		}
		return new EffectShape(builder, true, 0);
	}

	/** A point on the edge of a heart about one block wide; {@code turn} goes once round from 0 to 1. */
	static double heartX(double turn) {
		double sin = Math.sin(turn * Math.PI * 2);
		return 0.5 * sin * sin * sin;
	}

	static double heartY(double turn) {
		double angle = turn * Math.PI * 2;
		return (13 * Math.cos(angle) - 5 * Math.cos(2 * angle) - 2 * Math.cos(3 * angle) - Math.cos(4 * angle)) / 32 + 0.06;
	}

	/** A pillow in the shape of a heart, looking along z. A plain one gets its color later. */
	private static EffectShape heart(int around, boolean plain) {
		Builder builder = new Builder();
		for (int side = -1; side <= 1; side += 2) {
			float[] middle = at(0, 0.05, side * 0.24);
			for (int i = 0; i < around; i++) {
				double turn = i / (double) around;
				double next = (i + 1) / (double) around;
				float[] a = at(heartX(turn), heartY(turn), 0);
				float[] b = at(heartX(next), heartY(next), 0);
				float[] c = at(heartX(next) * 0.68, heartY(next) * 0.68, side * 0.19);
				float[] d = at(heartX(turn) * 0.68, heartY(turn) * 0.68, side * 0.19);
				// Lighter at the top left, as if light fell on it.
				boolean shiny = turn > 0.78 && turn < 0.93;
				builder.add(plain ? 0xFFDDC4CC : 0xFFE2285E, a, b, c, d, 0, 0.05F, 0);
				builder.add(shiny ? 0xFFFFC2D6 : plain ? 0xFFF4EAEE : 0xFFFF4B7E, d, c, middle, middle, 0, 0.05F, 0);
			}
		}
		return new EffectShape(builder, false, 0);
	}

	/** An icicle that stands on 0 and is one block high. */
	private static EffectShape crystal() {
		Builder builder = new Builder();
		int around = 5;
		float[] top = at(0.08, 1, 0.03);
		for (int i = 0; i < around; i++) {
			double angle = i * Math.PI * 2 / around;
			double next = (i + 1) * Math.PI * 2 / around;
			float[] a = at(Math.cos(angle) * 0.11, 0, Math.sin(angle) * 0.11);
			float[] b = at(Math.cos(next) * 0.11, 0, Math.sin(next) * 0.11);
			float[] c = at(Math.cos(next) * 0.16, 0.6, Math.sin(next) * 0.16);
			float[] d = at(Math.cos(angle) * 0.16, 0.6, Math.sin(angle) * 0.16);
			builder.add(i % 2 == 0 ? 0xFF7CC8F5 : 0xFFA6E2FF, a, b, c, d, 0, 0.4F, 0);
			builder.add(i % 2 == 0 ? 0xFFD9F5FF : 0xFFFFFFFF, d, c, top, top, 0, 0.6F, 0);
		}
		return new EffectShape(builder, false, 0);
	}

	private static EffectShape cube() {
		Builder builder = new Builder();
		box(builder, 0xFFFFFFFF, -0.5, -0.5, 0.5, 0.5);
		return new EffectShape(builder, false, 0);
	}

	private static void box(Builder builder, int color, double from, double bottom, double to, double top) {
		float[][] corners = new float[8][];
		for (int i = 0; i < 8; i++) {
			corners[i] = at((i & 1) == 0 ? from : to, (i & 2) == 0 ? bottom : top, (i & 4) == 0 ? from : to);
		}
		int[][] sides = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
		float middle = (float) (from + to) / 2;
		for (int[] side : sides) {
			builder.add(color, corners[side[0]], corners[side[1]], corners[side[2]], corners[side[3]], middle, (float) (bottom + top) / 2, middle);
		}
	}

	private static EffectShape ball() {
		Builder builder = new Builder();
		int rows = 7;
		int around = 12;
		for (int row = 0; row < rows; row++) {
			for (int i = 0; i < around; i++) {
				builder.add(0xFFFFFFFF, onBall(row, i, rows, around), onBall(row, i + 1, rows, around), onBall(row + 1, i + 1, rows, around), onBall(row + 1, i, rows, around), 0, 0, 0);
			}
		}
		return new EffectShape(builder, false, 0);
	}

	private static float[] onBall(int row, int i, int rows, int around) {
		double down = Math.PI * row / rows;
		double angle = Math.PI * 2 * i / around;
		return at(Math.sin(down) * Math.cos(angle) * 0.5, Math.cos(down) * 0.5, Math.sin(down) * Math.sin(angle) * 0.5);
	}

	/** Points up; one block high. */
	private static EffectShape rocket() {
		Builder builder = new Builder();
		box(builder, 0xFFFFFFFF, -0.15, -0.3, 0.15, -0.1);
		box(builder, 0xFFFFD83A, -0.15, -0.1, 0.15, 0.1);
		box(builder, 0xFFFFFFFF, -0.15, 0.1, 0.15, 0.24);
		float[] top = at(0, 0.56, 0);
		double wide = 0.21;
		for (int i = 0; i < 4; i++) {
			double angle = (i + 0.5) * Math.PI / 2;
			double next = angle + Math.PI / 2;
			double out = wide * Math.sqrt(2);
			builder.add(0xFFFF7A2A, at(Math.cos(angle) * out, 0.22, Math.sin(angle) * out), at(Math.cos(next) * out, 0.22, Math.sin(next) * out), top, top, 0, 0.23F, 0);
		}
		box(builder, 0xFF8A5A2E, -0.035, -0.75, 0.035, -0.3);
		return new EffectShape(builder, false, 0);
	}

	/** Lies flat, a bit bent along the middle. */
	private static EffectShape leaf(int picture) {
		Builder builder = new Builder();
		builder.add(0xFFFFFFFF, at(-0.5, 0.1, -0.5), at(-0.5, 0.1, 0.5), at(0, 0, 0.5), at(0, 0, -0.5), 0, -9, 0);
		builder.add(0xFFE8E8E8, at(0, 0, -0.5), at(0, 0, 0.5), at(0.5, 0.1, 0.5), at(0.5, 0.1, -0.5), 0, -9, 0);
		return new EffectShape(builder, true, picture);
	}
}

package com.bananaos.client;

import com.bananaos.BananaOs;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Collects everything the effects draw in one frame, so the game only has to draw two things: the solid ones and the
 * ones that glow. All places are blocks away from the camera, which is at 0. The memory is used again every frame.
 */
final class EffectMesh {
	static final int FULL_BRIGHT = 0xF000F0;
	private static final ResourceLocation PIECES = BananaOs.id("textures/effects/pieces.png");
	private static final ResourceLocation GLOW = BananaOs.id("textures/effects/glow.png");
	/** The four pictures in the glow texture. */
	static final int DOT = 0;
	static final int SPARKLE = 1;
	static final int PLAIN = 2;
	static final int FLAKE = 3;
	private static final int MOST = 60000;

	final Part solid = new Part();
	final Part glow = new Part();
	private final Vector3f[] corners = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
	/** Where the player looks, while an effect is around themselves. Nothing is drawn there. */
	private float lookX;
	private float lookY;
	private float lookZ;
	private boolean looking;

	/** Corners that wait to be drawn. Always whole sides, so nothing can go wrong once the game asks for them. */
	static final class Part implements SubmitNodeCollector.CustomGeometryRenderer {
		/** x, y, z, u, v and which way it faces. */
		float[] numbers = new float[8 * 2048];
		int[] colors = new int[2048];
		int[] lights = new int[2048];
		int count;

		private boolean room() {
			if (this.count + 4 > MOST) {
				return false;
			}
			if (this.count + 4 > this.colors.length) {
				this.numbers = java.util.Arrays.copyOf(this.numbers, this.numbers.length * 2);
				this.colors = java.util.Arrays.copyOf(this.colors, this.colors.length * 2);
				this.lights = java.util.Arrays.copyOf(this.lights, this.lights.length * 2);
			}
			return true;
		}

		private void add(float x, float y, float z, float u, float v, float outX, float outY, float outZ, int color, int light) {
			int at = this.count * 8;
			this.numbers[at] = x;
			this.numbers[at + 1] = y;
			this.numbers[at + 2] = z;
			this.numbers[at + 3] = u;
			this.numbers[at + 4] = v;
			this.numbers[at + 5] = outX;
			this.numbers[at + 6] = outY;
			this.numbers[at + 7] = outZ;
			this.colors[this.count] = color;
			this.lights[this.count++] = light;
		}

		@Override
		public void render(PoseStack.Pose pose, VertexConsumer buffer) {
			for (int i = 0; i < this.count; i++) {
				int at = i * 8;
				buffer.addVertex(pose, this.numbers[at], this.numbers[at + 1], this.numbers[at + 2]).setColor(this.colors[i]).setUv(this.numbers[at + 3], this.numbers[at + 4])
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(this.lights[i]).setNormal(pose, this.numbers[at + 5], this.numbers[at + 6], this.numbers[at + 7]);
			}
		}
	}

	void clear() {
		this.solid.count = 0;
		this.glow.count = 0;
	}

	void submit(PoseStack pose, SubmitNodeCollector collector) {
		if (this.solid.count > 0) {
			collector.submitCustomGeometry(pose, RenderType.entityCutout(PIECES), this.solid);
		}
		if (this.glow.count > 0) {
			// Bright in the dark, see-through, and it hides nothing behind it.
			collector.submitCustomGeometry(pose, RenderType.eyes(GLOW), this.glow);
		}
	}

	void look(boolean looking, float x, float y, float z) {
		this.looking = looking;
		this.lookX = x;
		this.lookY = y;
		this.lookZ = z;
	}

	/** From 0 to 1: how much of something may be seen there. Nothing sits right in front of your eyes. */
	float seen(float x, float y, float z) {
		float far = (float) Math.sqrt(x * x + y * y + z * z);
		float seen = smooth(0.5F, 1.4F, far);
		if (this.looking && seen > 0) {
			seen *= 1 - smooth(0.9F, 0.97F, (x * this.lookX + y * this.lookY + z * this.lookZ) / far);
		}
		return seen;
	}

	static float smooth(float from, float to, float value) {
		float part = Math.max(0, Math.min(1, (value - from) / (to - from)));
		return part * part * (3 - 2 * part);
	}

	static int mix(int from, int to, float part) {
		part = Math.max(0, Math.min(1, part));
		int color = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int a = from >>> shift & 255;
			int b = to >>> shift & 255;
			color |= Math.round(a + (b - a) * part) << shift;
		}
		return color;
	}

	/** The same color, less or more see-through: 0 can't be seen, 1 is all of it. */
	static int fade(int color, float part) {
		return color & 0xFFFFFF | Math.round((color >>> 24) * Math.max(0, Math.min(1, part))) << 24;
	}

	private static int times(int a, int b) {
		return 0xFF000000 | (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
	}

	void shape(EffectShape shape, float x, float y, float z, Quaternionf turned, float size, int color, int light) {
		this.shape(shape, x, y, z, turned, size, size, size, color, light);
	}

	/** Draws something solid. Sides that look away are left out. */
	void shape(EffectShape shape, float x, float y, float z, Quaternionf turned, float sizeX, float sizeY, float sizeZ, int color, int light) {
		float seen = this.seen(x, y, z);
		sizeX *= seen;
		sizeY *= seen;
		sizeZ *= seen;
		if (Math.abs(sizeX) < 0.005F || Math.abs(sizeY) < 0.005F) {
			return;
		}
		float lift = light == FULL_BRIGHT ? 1.3F : shape.flat || (light & 0xF0) >= 0xE0 ? 0.65F : 0;
		Vector3f a = this.corners[0];
		Vector3f b = this.corners[1];
		Vector3f c = this.corners[2];
		Vector3f d = this.corners[3];
		for (int side = 0; side < shape.colors.length; side++) {
			for (int i = 0; i < 4; i++) {
				int at = side * 12 + i * 3;
				turned.transform(this.corners[i].set(shape.points[at] * sizeX, shape.points[at + 1] * sizeY, shape.points[at + 2] * sizeZ)).add(x, y, z);
			}
			float ux = c.x - a.x;
			float uy = c.y - a.y;
			float uz = c.z - a.z;
			float vx = d.x - b.x;
			float vy = d.y - b.y;
			float vz = d.z - b.z;
			float outX = uy * vz - uz * vy;
			float outY = uz * vx - ux * vz;
			float outZ = ux * vy - uy * vx;
			float length = (float) Math.sqrt(outX * outX + outY * outY + outZ * outZ);
			boolean away = outX * (a.x + c.x) + outY * (a.y + c.y) + outZ * (a.z + c.z) > 0;
			if (length < 1.0E-9F || away && !shape.flat) {
				continue;
			}
			if (!this.solid.room()) {
				return;
			}
			length = away ? -length : length;
			outX /= length;
			outY /= length;
			outZ /= length;
			if (lift > 0) {
				// As if it was lit from above on all sides, so what glows isn't dark below.
				outY += lift;
				length = (float) Math.sqrt(outX * outX + outY * outY + outZ * outZ);
				outX /= length;
				outY /= length;
				outZ /= length;
			}
			int tinted = times(shape.colors[side], color);
			// A leaf is one picture over both halves; anything else gets a small piece of the grain.
			float u0 = shape.picture == 0 ? (side * 3 % 4 * 4 + 0.02F) / 64F : shape.picture * 0.25F + (side == 0 ? 0 : 0.125F);
			float u1 = u0 + (shape.picture == 0 ? 3.96F / 64F : 0.125F);
			float v0 = shape.picture == 0 ? (side * 5 % 4 * 4 + 0.02F) / 32F : 0F;
			float v1 = v0 + (shape.picture == 0 ? 3.96F / 32F : 0.5F);
			for (int i = 0; i < 4; i++) {
				int from = away ? 3 - i : i;
				Vector3f corner = this.corners[from];
				this.solid.add(corner.x, corner.y, corner.z, from < 2 ? u0 : u1, from == 0 || from == 3 ? v0 : v1, outX, outY, outZ, tinted, light);
			}
		}
	}

	private void corner(float x, float y, float z, float u, float v, int color) {
		this.glow.add(x, y, z, u, v, 0, 1, 0, fade(color, this.seen(x, y, z)), FULL_BRIGHT);
	}

	/** Something that glows with four corners and one of the pictures, turned to the camera by itself. */
	private void side(int picture, float ax, float ay, float az, int a, float bx, float by, float bz, int b, float cx, float cy, float cz, int c, float dx, float dy, float dz, int d) {
		if (((a | b | c | d) & 0xFF000000) == 0 || !this.glow.room()) {
			return;
		}
		float u0 = (picture & 1) * 0.5F + 0.002F;
		float v0 = (picture >> 1) * 0.5F + 0.002F;
		float u1 = u0 + 0.496F;
		float v1 = v0 + 0.496F;
		float ux = cx - ax;
		float uy = cy - ay;
		float uz = cz - az;
		float vx = dx - bx;
		float vy = dy - by;
		float vz = dz - bz;
		boolean away = (uy * vz - uz * vy) * (ax + cx) + (uz * vx - ux * vz) * (ay + cy) + (ux * vy - uy * vx) * (az + cz) > 0;
		if (away) {
			this.corner(dx, dy, dz, u1, v0, d);
			this.corner(cx, cy, cz, u1, v1, c);
			this.corner(bx, by, bz, u0, v1, b);
			this.corner(ax, ay, az, u0, v0, a);
		} else {
			this.corner(ax, ay, az, u0, v0, a);
			this.corner(bx, by, bz, u0, v1, b);
			this.corner(cx, cy, cz, u1, v1, c);
			this.corner(dx, dy, dz, u1, v0, d);
		}
	}

	/** A picture that always faces the camera. */
	void dot(int picture, float x, float y, float z, float size, float turned, int color) {
		float flat = (float) Math.sqrt(x * x + z * z);
		float far = (float) Math.sqrt(flat * flat + y * y);
		if (size < 0.005F || far < 0.01F) {
			return;
		}
		// To the right and up, as seen from the camera.
		float rightX = flat < 0.001F ? 1 : -z / flat;
		float rightZ = flat < 0.001F ? 0 : x / flat;
		float upX = -rightZ * y / far;
		float upY = (rightZ * x - rightX * z) / far;
		float upZ = rightX * y / far;
		float cos = (float) Math.cos(turned) * size / 2;
		float sin = (float) Math.sin(turned) * size / 2;
		float ax = rightX * cos + upX * sin;
		float ay = upY * sin;
		float az = rightZ * cos + upZ * sin;
		float bx = upX * cos - rightX * sin;
		float by = upY * cos;
		float bz = upZ * cos - rightZ * sin;
		this.side(picture, x - ax + bx, y - ay + by, z - az + bz, color, x - ax - bx, y - ay - by, z - az - bz, color, x + ax - bx, y + ay - by, z + az - bz, color, x + ax + bx, y + ay + by, z + az + bz, color);
	}

	/** A picture that lies on the ground. */
	void floor(int picture, float x, float y, float z, float size, float turned, int color) {
		float cos = (float) Math.cos(turned) * size / 2;
		float sin = (float) Math.sin(turned) * size / 2;
		this.side(picture, x - cos + sin, y, z - sin - cos, color, x - cos - sin, y, z - sin + cos, color, x + cos - sin, y, z + sin + cos, color, x + cos + sin, y, z + sin - cos, color);
	}

	/** A line of light from one point to another that faces the camera, soft on both sides. */
	void line(float ax, float ay, float az, float bx, float by, float bz, float wideA, float wideB, int colorA, int colorB) {
		float alongX = bx - ax;
		float alongY = by - ay;
		float alongZ = bz - az;
		float sideX = alongY * az - alongZ * ay;
		float sideY = alongZ * ax - alongX * az;
		float sideZ = alongX * ay - alongY * ax;
		float length = (float) Math.sqrt(sideX * sideX + sideY * sideY + sideZ * sideZ);
		if (length < 1.0E-6F) {
			return;
		}
		sideX /= length;
		sideY /= length;
		sideZ /= length;
		int noneA = colorA & 0xFFFFFF;
		int noneB = colorB & 0xFFFFFF;
		for (int way = -1; way <= 1; way += 2) {
			float a = wideA * way / 2;
			float b = wideB * way / 2;
			this.side(PLAIN, ax, ay, az, colorA, ax + sideX * a, ay + sideY * a, az + sideZ * a, noneA, bx + sideX * b, by + sideY * b, bz + sideZ * b, noneB, bx, by, bz, colorB);
		}
	}

	/** A flat ring that is brightest at {@code radius}. The two directions say how it lies; both are one block long. */
	void ring(float x, float y, float z, Vector3f one, Vector3f other, float radius, float inwards, float outwards, int parts, int color) {
		int none = color & 0xFFFFFF;
		float inside = Math.max(0, radius - inwards);
		float outside = radius + outwards;
		float cos = 1;
		float sin = 0;
		for (int i = 1; i <= parts; i++) {
			double angle = Math.PI * 2 * i / parts;
			float nextCos = (float) Math.cos(angle);
			float nextSin = (float) Math.sin(angle);
			float ax = one.x * cos + other.x * sin;
			float ay = one.y * cos + other.y * sin;
			float az = one.z * cos + other.z * sin;
			float bx = one.x * nextCos + other.x * nextSin;
			float by = one.y * nextCos + other.y * nextSin;
			float bz = one.z * nextCos + other.z * nextSin;
			this.side(PLAIN, x + ax * inside, y + ay * inside, z + az * inside, none, x + ax * radius, y + ay * radius, z + az * radius, color, x + bx * radius, y + by * radius, z + bz * radius, color, x + bx * inside, y + by * inside, z + bz * inside, none);
			this.side(PLAIN, x + ax * radius, y + ay * radius, z + az * radius, color, x + ax * outside, y + ay * outside, z + az * outside, none, x + bx * outside, y + by * outside, z + bz * outside, none, x + bx * radius, y + by * radius, z + bz * radius, color);
			cos = nextCos;
			sin = nextSin;
		}
	}

	/** A round wall of light that fades upwards. */
	void wall(float x, float y, float z, float radius, float height, int parts, int color) {
		int none = color & 0xFFFFFF;
		float ax = radius;
		float az = 0;
		for (int i = 1; i <= parts; i++) {
			double angle = Math.PI * 2 * i / parts;
			float bx = (float) Math.cos(angle) * radius;
			float bz = (float) Math.sin(angle) * radius;
			this.side(PLAIN, x + ax, y, z + az, color, x + ax * 1.06F, y + height, z + az * 1.06F, none, x + bx * 1.06F, y + height, z + bz * 1.06F, none, x + bx, y, z + bz, color);
			ax = bx;
			az = bz;
		}
	}
}

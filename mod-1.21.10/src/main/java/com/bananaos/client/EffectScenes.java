package com.bananaos.client;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/** What each effect looks like. All of them start with a punch, have a middle and an ending, and last 2.5 to 4 seconds. */
final class EffectScenes {
	static final int WHITE = 0xFFFFFFFF;

	private EffectScenes() {
	}

	/** The names are saved and sent to others, so they never change. */
	@Nullable
	static EffectShow of(String name) {
		return switch (name) {
			case "Leaves" -> new EffectLeaves();
			case "Explosion" -> new EffectExplosion();
			case "Bananas" -> new EffectBananas();
			case "Hearts" -> new EffectHearts();
			case "Fireworks" -> new EffectFireworks();
			case "Snow" -> new EffectSnow();
			case "Lightning" -> new EffectLightning();
			case "Black Hole" -> new EffectBlackHole();
			default -> null;
		};
	}

	/** A short flash. Smaller and softer for those who don't want any. */
	static void flash(EffectShow show, EffectMesh mesh, float x, float y, float z, float size, float time, float length, int color) {
		if (time < 0 || time >= length) {
			return;
		}
		float left = 1 - time / length;
		float strong = show.calm ? 0.35F : 1;
		mesh.dot(EffectMesh.DOT, x, y, z, size * (0.7F + 0.5F * EffectShow.out(time / length)), 0, EffectShow.fade(color, left * strong));
		mesh.dot(EffectMesh.DOT, x, y, z, size * 0.5F, 0, EffectShow.fade(WHITE, left * strong));
		mesh.dot(EffectMesh.SPARKLE, x, y, z, size * 1.5F * (0.6F + 0.4F * left), show.turned + time * 0.05F, EffectShow.fade(color | 0x404040, left * strong));
	}

	/** A ring that runs outwards over the floor and gets thinner. */
	static void wave(EffectShow show, EffectMesh mesh, float x, float ground, float z, float far, float time, float length, int color) {
		if (time < 0 || time >= length) {
			return;
		}
		float done = time / length;
		float radius = show.width * 0.6F + show.room + far * EffectShow.out(done);
		float left = 1 - done * done;
		mesh.ring(x, ground, z, EffectShow.EAST, EffectShow.SOUTH, radius, (0.75F - 0.5F * done) * show.size, 0.13F * show.size, 40, EffectShow.fade(color, left));
		mesh.ring(x, ground + 0.01F, z, EffectShow.EAST, EffectShow.SOUTH, radius, 0.07F * show.size, 0.05F * show.size, 40, EffectShow.fade(WHITE, left * 0.9F));
	}

	/** Soft light in layers around something bright: wide and faint outside, small and white inside. */
	static void bloom(EffectShow show, EffectMesh mesh, float x, float y, float z, float size, float strong, int color) {
		if (strong <= 0.01F) {
			return;
		}
		float much = Math.min(1, strong) * (show.calm ? 0.5F : 1);
		mesh.dot(EffectMesh.DOT, x, y, z, size * 2.4F, 0, EffectShow.fade(color, much * 0.22F));
		mesh.dot(EffectMesh.DOT, x, y, z, size * 1.4F, 0, EffectShow.fade(color, much * 0.45F));
		mesh.dot(EffectMesh.DOT, x, y, z, size * 0.7F, 0, EffectShow.fade(EffectMesh.mix(color, WHITE, 0.6F), much * 0.8F));
	}

	/** Light that lies on the floor below something bright. */
	static void floorLight(EffectMesh mesh, float x, float ground, float z, float size, float strong, int color) {
		if (strong > 0.01F) {
			mesh.floor(EffectMesh.DOT, x, ground + 0.02F, z, size, 0, EffectShow.fade(color, Math.min(1, strong)));
		}
	}

	/** What was beaten breaks into glowing cubes that rise and get smaller. Nothing for a totem, as that player is still there. */
	static void breakUp(EffectShow show, EffectMesh mesh, float x, float ground, float z, float time, float from, float length, int... colors) {
		if (show.follow || time < from || time >= from + length) {
			return;
		}
		int count = show.few ? 18 : 40;
		for (int i = 0; i < count; i++) {
			float own = (time - from - show.fixed(i * 7 + 900) * length * 0.35F) / (length * 0.65F);
			if (own <= 0 || own >= 1) {
				continue;
			}
			float angle = show.fixed(i * 7 + 901) * EffectShow.TURN + own * 1.6F;
			float out = show.width * 0.5F * show.fixed(i * 7 + 902) + own * own * 1.1F * show.size;
			float high = show.height * show.fixed(i * 7 + 903) + EffectShow.out(own) * 1.5F * show.size;
			float big = (0.09F + 0.1F * show.fixed(i * 7 + 904)) * show.size * (1 - own * own);
			int color = colors[i % colors.length];
			float cubeX = x + (float) Math.cos(angle) * out;
			float cubeZ = z + (float) Math.sin(angle) * out;
			show.rotation.rotationYXZ(angle * 2, own * 5 + i, own * 3);
			mesh.shape(EffectShape.CUBE, cubeX, ground + high, cubeZ, show.rotation, big, color, EffectMesh.FULL_BRIGHT);
			mesh.dot(EffectMesh.DOT, cubeX, ground + high, cubeZ, big * 3, 0, EffectShow.fade(color, 0.4F * (1 - own)));
		}
	}
}

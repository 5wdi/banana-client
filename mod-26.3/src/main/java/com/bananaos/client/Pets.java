package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

/** Stub: the pets helper fills this in. */
public final class Pets {
	private Pets() {
	}

	/** The size chosen for your own pet, compared to the biggest it may be: 0.2 to 1. */
	public static float size() {
		return 1F;
	}

	/** Every game tick while in a world. */
	static void tick() {
	}

	/** Called when you left the world. */
	static void left() {
	}

	/** Draws every pet, yours and those of others. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
	}
}

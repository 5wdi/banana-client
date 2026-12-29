package com.bananaos.client;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Stub: the emotes helper fills this in. */
public final class Emotes {
	private Emotes() {
	}

	/** Id of the emote you are doing, or empty. */
	public static String current() {
		return "";
	}

	/** Goes up with every emote you start. */
	public static int number() {
		return 0;
	}

	static void tick() {
	}

	static void left() {
	}

	/** A key went down while playing with no screen open. */
	static void pressed(int key) {
	}

	/** Moves the player's body, after the game and the cat did. */
	public static void pose(PlayerModel model, AvatarRenderState state) {
	}
}

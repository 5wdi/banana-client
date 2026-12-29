package com.bananaos.client;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Stub: the online helper fills this in. */
public final class Online {
	private Online() {
	}

	/** What a player wears who is online with Banana Client, or null. */
	@Nullable
	public static Looks looks(UUID player) {
		return null;
	}

	/** Whether that player is using Banana Client right now, as far as we know. True for yourself. */
	public static boolean uses(UUID player) {
		return Looks.isYou(player);
	}

	/** Whether others can see your cosmetics right now. */
	public static boolean connected() {
		return false;
	}

	/** Every game tick, also in the main menu. */
	static void tick() {
	}
}

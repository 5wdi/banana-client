package com.bananaos.screen;

/** Stub: the online helper fills this in. Asks once whether to go online, on top of the menu. */
final class OnlineAsk {
	private OnlineAsk() {
	}

	/** Whether it still has to be asked. */
	static boolean needed() {
		return false;
	}

	/** Draws the question in the middle of the window. Everything under it is already covered. */
	static void draw(BananaClientScreen screen, float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
	}
}

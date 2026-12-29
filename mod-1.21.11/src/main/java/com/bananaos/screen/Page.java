package com.bananaos.screen;

/** One page of the Banana Client menu that isn't just a list of modules. A new one is made every time the menu opens. */
abstract class Page {
	protected final BananaClientScreen screen;

	Page(BananaClientScreen screen) {
		this.screen = screen;
	}

	/** Draws everything between the title and the footer. The background is already there. */
	abstract void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now);

	/** A right click on one of the page's own buttons. */
	void clickedRight(String id) {
	}

	/** Text the player can type into, drawn with {@link BananaClientScreen#drawField}. */
	static final class Field {
		final String id;
		final int longest;
		String text = "";
		/** What Enter does, or null. */
		Runnable enter;

		Field(String id, int longest) {
			this.id = id;
			this.longest = longest;
		}
	}
}

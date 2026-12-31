package com.bananaos.client;

import com.bananaos.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** One entry of the Banana Client menu that can be turned on and off. */
public class Module {
	public enum Tab {
		UI("UI", "layout", "Things you see while you play"),
		VISUALS("Visuals", "sparkle", "New looks for your game"),
		PVP("PvP", "swords", "Fair helpers for fights"),
		COSMETICS("Cosmetics", "cat", "Dress up your player"),
		PETS("Pets", "paw", "A small friend that follows you"),
		TEXTURES("Texture Packs", "brush", "Banana looks for your items"),
		MUSIC("Music", "music", "Your song and its words"),
		CHAT("Live Chat", "chat", "Talk to everyone with Banana Client"),
		FRIENDS("Friends", "people", "See who is online"),
		GIVEAWAYS("Giveaways", "gift", "Win something, for free"),
		SETTINGS("Settings", "gear", "Make it look, sound and feel the way you like");

		public final Component title;
		public final String symbol;
		public final Component description;

		Tab(String title, String symbol, String description) {
			this.title = Component.literal(title);
			this.symbol = symbol;
			this.description = Component.literal(description);
		}
	}

	public final Tab tab;
	public final String id;
	public final String symbol;
	public final Component name;
	/** The heading it stands under on its page, or empty. */
	public String section = "";
	/** The rank in our Discord it takes to see this at all, or null for everyone. */
	@Nullable
	public Rank needs;
	public final Component description;
	/** What can be set about it with a right click. */
	public final List<Option> options = new ArrayList<>();
	/** The key that turns it on and off, or 0 for none. */
	public int key;
	/** Whether it is on for everyone who never turned it off. */
	public boolean startsOn;
	/** Whether it only does something while its key is held down. */
	public boolean holdsKey;
	boolean on;

	protected Module(Tab tab, String id, String symbol, String name, String description) {
		this.tab = tab;
		this.id = id;
		this.symbol = symbol;
		this.name = Component.literal(name);
		this.description = Component.literal(description);
	}

	public boolean isOn() {
		return this.on && !this.isHidden();
	}

	/** Whether it is for others only. */
	public boolean isHidden() {
		return this.needs != null && !Rank.yours().has(this.needs);
	}

	/** The heading it stands under in a tab. What the PvP tab puts on the screen is in the UI tab as well. */
	public String heading(Tab where) {
		return where == this.tab || where != Tab.UI ? this.section : "PvP";
	}

	/** Whether a tab has it. */
	public boolean isIn(Tab where) {
		return where == this.tab || where == Tab.UI && this instanceof Hud;
	}

	public void set(boolean on) {
		this.on = on;
		ClientSettings.save();
	}

	/** Something drawn on the screen while playing. */
	public abstract static class Hud extends Module {
		/** Where it is right now; it glides when it is moved. */
		final Anim x = new Anim();
		final Anim y = new Anim();
		final Anim visible = new Anim(0);
		final Anim lifted = new Anim(0);
		final Anim size = new Anim();
		private final Anim width = new Anim();
		private boolean failed;

		protected Hud(String id, String symbol, String name, String description) {
			this(Tab.UI, id, symbol, name, description);
		}

		protected Hud(Tab tab, String id, String symbol, String name, String description) {
			super(tab, id, symbol, name, description);
		}

		/** Reads what to show, every tick while playing. */
		protected abstract void update();

		/** Draws it at 0, 0 with the given width. */
		protected abstract void draw(float w);

		public abstract float width();

		public abstract float height();

		/** Where it belongs when it wasn't moved, as in {@link ClientSettings#PLACES}, or null to line up with the others. */
		protected float @Nullable [] home() {
			return null;
		}

		/** Whether there is anything to show right now, e.g. no armor. */
		public boolean hasContent() {
			return true;
		}

		final void tick() {
			if (this.failed) {
				return;
			}
			try {
				this.update();
			} catch (RuntimeException e) {
				// One broken part must not take the whole game down.
				this.failed = true;
				ClientSettings.LOGGER.error("Banana Client: {} stopped working", this.id, e);
			}
		}

		final boolean works() {
			return !this.failed;
		}

		final float smoothWidth() {
			return this.width.to(this.width(), 60F);
		}
	}

	/** Text that is only made again when it changes. */
	static final class Label {
		private String text;
		private Component shown = Component.empty();

		Label(String text) {
			this.set(text);
		}

		void set(String text) {
			if (!text.equals(this.text)) {
				this.text = text;
				this.shown = Component.literal(text);
			}
		}

		Component get() {
			return this.shown;
		}

		float width(Ui.Type type) {
			return Ui.textWidth(type, this.shown);
		}
	}
}

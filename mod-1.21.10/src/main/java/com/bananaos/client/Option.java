package com.bananaos.client;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Something to set about a module, shown when it is right-clicked: a number to slide, one of a few choices, or a key. */
public final class Option {
	public final String id;
	public final Component name;
	public final float min;
	public final float max;
	private final float step;
	private final float normal;
	private final String unit;
	/** Empty for a number. */
	public final Component[] choices;
	/** Whether it is a key, which is kept as a whole number of its own. */
	public final boolean isKey;
	private final int normalKey;
	private int key;
	private float value;
	/** For a choice between colors: the two of each one. */
	public int @Nullable [][] colors;
	/** The rank in our Discord that each choice takes, null for everyone. */
	public Rank @Nullable [] needs;
	/** What else has to happen when it changes. */
	Runnable changed = () -> {
	};

	private Option(String id, String name, int key) {
		this(id, name, true, key, 0, 0, 1, 0, "");
	}

	private Option(String id, String name, boolean isKey, int key, float min, float max, float step, float normal, String unit, String... choices) {
		this.id = id;
		this.isKey = isKey;
		this.normalKey = key;
		this.key = key;
		this.name = Component.literal(name);
		this.min = min;
		this.max = max;
		this.step = step;
		this.normal = normal;
		this.unit = unit;
		this.value = normal;
		this.choices = new Component[choices.length];
		for (int i = 0; i < choices.length; i++) {
			this.choices[i] = Component.literal(choices[i]);
		}
	}

	static Option number(String id, String name, float min, float max, float step, float normal, String unit) {
		return new Option(id, name, false, 0, min, max, step, normal, unit);
	}

	static Option key(String id, String name, int normal) {
		return new Option(id, name, normal);
	}

	static Option choice(String id, String name, int normal, String... choices) {
		return new Option(id, name, false, 0, 0, choices.length - 1, 1, normal, "", choices);
	}

	public float get() {
		return this.value;
	}

	/** The number of the key, or 0 for none. */
	public int key() {
		return this.key;
	}

	public void setKey(int key) {
		this.key = Math.max(0, key);
	}

	public int chosen() {
		int chosen = Math.round(this.value);
		// It stays picked for when the rank comes back.
		return this.isLocked(chosen) ? Math.round(this.normal) : chosen;
	}

	/** Whether a choice is only for others. */
	public boolean isLocked(int choice) {
		return this.needs != null && this.needs[choice] != null && !Rank.yours().has(this.needs[choice]);
	}

	/** Keeps it within its limits, so a damaged settings file can't do any harm. */
	public void set(float value) {
		if (Float.isFinite(value)) {
			this.value = Math.max(this.min, Math.min(this.max, Math.round(value / this.step) * this.step));
			this.changed.run();
		}
	}

	public void reset() {
		this.value = this.normal;
		this.key = this.normalKey;
		this.changed.run();
	}

	boolean isNormal() {
		return this.value == this.normal && this.key == this.normalKey;
	}

	public Component shown() {
		if (this.choices.length > 0) {
			return this.choices[this.chosen()];
		}
		String number = this.step >= 1 ? Integer.toString(Math.round(this.value)) : String.format(java.util.Locale.ROOT, "%.1f", this.value);
		return Component.literal(number + this.unit);
	}
}

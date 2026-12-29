package com.bananaos.client;

import net.minecraft.network.chat.Component;

/** Something to set about a module, shown when it is right-clicked: a number to slide, or one of a few choices. */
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
	private float value;

	private Option(String id, String name, float min, float max, float step, float normal, String unit, String... choices) {
		this.id = id;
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
		return new Option(id, name, min, max, step, normal, unit);
	}

	static Option choice(String id, String name, int normal, String... choices) {
		return new Option(id, name, 0, choices.length - 1, 1, normal, "", choices);
	}

	public float get() {
		return this.value;
	}

	public int chosen() {
		return Math.round(this.value);
	}

	/** Keeps it within its limits, so a damaged settings file can't do any harm. */
	public void set(float value) {
		if (Float.isFinite(value)) {
			this.value = Math.max(this.min, Math.min(this.max, Math.round(value / this.step) * this.step));
		}
	}

	public void reset() {
		this.value = this.normal;
	}

	boolean isNormal() {
		return this.value == this.normal;
	}

	public Component shown() {
		if (this.choices.length > 0) {
			return this.choices[this.chosen()];
		}
		String number = this.step >= 1 ? Integer.toString(Math.round(this.value)) : String.format(java.util.Locale.ROOT, "%.1f", this.value);
		return Component.literal(number + this.unit);
	}
}

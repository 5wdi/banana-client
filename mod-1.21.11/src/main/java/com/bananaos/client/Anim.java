package com.bananaos.client;

import com.bananaos.Ui;
import net.minecraft.util.Util;

/** A number that moves smoothly. It goes by the time that passed, so it looks the same at any frame rate. */
public final class Anim {
	private static final float STIFFNESS = 420F;
	private static final float DAMPING = 27F;

	private float value = Float.NaN;
	private float velocity;
	private long last;

	public Anim() {
	}

	public Anim(float start) {
		this.value = start;
	}

	private float passed() {
		long now = Util.getNanos();
		float millis = this.last == 0 ? 0 : Math.min(100F, (now - this.last) / 1_000_000F);
		this.last = now;
		return millis;
	}

	/** Slows down towards the target; starts out there when first used. */
	public float to(float target, float speedMillis) {
		float millis = this.passed();
		if (Float.isNaN(this.value)) {
			this.value = target;
		}
		this.value += (target - this.value) * Ui.approach(millis, speedMillis);
		if (Math.abs(target - this.value) < 0.002F) {
			this.value = target;
		}
		return this.value;
	}

	/** Goes a little too far and bounces back. */
	public float spring(float target) {
		float seconds = this.passed() / 1000F;
		if (Float.isNaN(this.value)) {
			this.value = target;
		}
		while (seconds > 0) {
			float step = Math.min(seconds, 0.004F);
			this.velocity += ((target - this.value) * STIFFNESS - this.velocity * DAMPING) * step;
			this.value += this.velocity * step;
			seconds -= step;
		}
		if (Math.abs(target - this.value) < 0.001F && Math.abs(this.velocity) < 0.01F) {
			this.value = target;
			this.velocity = 0;
		}
		return this.value;
	}

	public float get() {
		return Float.isNaN(this.value) ? 0 : this.value;
	}

	public void jump(float value) {
		this.value = value;
		this.velocity = 0;
	}
}

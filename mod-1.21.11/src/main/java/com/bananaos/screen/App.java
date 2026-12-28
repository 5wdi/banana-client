package com.bananaos.screen;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Something that can be opened from the desktop; the id is also the name of its icon. */
record App(String id, Component name, @Nullable Component disabledReason, Runnable open) {
	boolean enabled() {
		return this.disabledReason == null;
	}

	float alpha() {
		return this.enabled() ? 1F : 0.4F;
	}
}

package com.bananaos.client;

import com.bananaos.BananaOs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;

/** Soft sounds for everything you click on. */
public final class Clicks {
	private static final SoundEvent[] SOUNDS = {sound("click_soft"), sound("click_bubble"), sound("click_key")};
	private static final RandomSource RANDOM = RandomSource.create();
	private static final int MENU = 1;
	private static final int EVERYWHERE = 2;

	private Clicks() {
	}

	private static SoundEvent sound(String name) {
		return SoundEvent.createVariableRangeEvent(BananaOs.id(name));
	}

	private static SoundInstance soft() {
		// Never quite the same twice, like a real button.
		return SimpleSoundInstance.forUI(SOUNDS[Settings.CLICK_SOUND.chosen()], 0.95F + 0.1F * RANDOM.nextFloat(), Settings.CLICK_VOLUME.get() / 100F);
	}

	/** A click in our own menus. */
	public static void play() {
		if (Settings.CLICKS.chosen() >= MENU) {
			Minecraft.getInstance().getSoundManager().play(soft());
		}
	}

	/** Takes the place of the game's own click, and leaves every other sound as it is. */
	public static SoundInstance soften(SoundInstance sound) {
		return sound != null && Settings.CLICKS.chosen() == EVERYWHERE && Compat.isClick(sound) ? soft() : sound;
	}
}

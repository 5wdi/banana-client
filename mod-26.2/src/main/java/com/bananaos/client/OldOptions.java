package com.bananaos.client;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.function.Function;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundSource;

/** Banana OS 1.4 had modules that changed Minecraft's options. They are gone, so this puts the player's own options back once. */
final class OldOptions {
	private final JsonObject before;
	private boolean changed;

	private OldOptions(JsonObject before) {
		this.before = before;
	}

	/** @param before what the options were, by module */
	static boolean restore(JsonObject before) {
		OldOptions old = new OldOptions(before);
		old.put("no_bobbing", Options::bobView, false);
		old.put("no_hurt_shake", Options::damageTiltStrength, 0.0);
		old.put("no_distortion", Options::screenEffectScale, 0.0);
		old.put("steady_fov", Options::fovEffectScale, 0.0);
		old.put("no_shadows", Options::entityShadows, false);
		old.put("no_clouds", Options::cloudStatus, CloudStatus.OFF);
		old.put("less_particles", Options::particles, ParticleStatus.MINIMAL);
		old.put("no_lightning_flash", Options::hideLightningFlash, true);
		old.put("no_vignette", Options::vignette, false);
		old.put("no_glint", Options::glintStrength, 0.0);
		old.put("still_glint", Options::glintSpeed, 0.0);
		old.put("bold_outline", Options::highContrastBlockOutline, true);
		old.put("calm_darkness", Options::darknessEffectScale, 0.0);
		old.put("clear_chat", Options::textBackgroundOpacity, 0.0);
		old.put("instant_chunks", Options::chunkSectionFadeInTime, 0.0);
		old.put("light_weather", Options::weatherRadius, 3);
		old.put("solid_leaves", Options::cutoutLeaves, false);
		old.put("toggle_sprint", Options::toggleSprint, true);
		old.put("toggle_sneak", Options::toggleCrouch, true);
		old.put("no_auto_jump", Options::autoJump, false);
		old.put("subtitles", Options::showSubtitles, true);
		old.put("directional_audio", Options::directionalAudio, true);
		old.put("mute_music", options -> options.getSoundSourceOptionInstance(SoundSource.MUSIC), 0.0);
		old.put("mute_weather", options -> options.getSoundSourceOptionInstance(SoundSource.WEATHER), 0.0);
		old.put("mute_ambient", options -> options.getSoundSourceOptionInstance(SoundSource.AMBIENT), 0.0);
		old.put("small_chat", Options::chatScale, 0.75);
		old.put("keep_chat_drafts", Options::saveChatDrafts, true);
		old.put("no_narrator_key", Options::narratorHotkey, false);
		old.put("hide_autosave", Options::showAutosaveIndicator, false);
		return old.changed;
	}

	private <T> void put(String module, Function<Options, OptionInstance<T>> find, T set) {
		if (!this.before.has(module)) {
			return;
		}
		OptionInstance<T> option = find.apply(Minecraft.getInstance().options);
		T now = option.get();
		// The player may have changed it by hand since then; that stays.
		if (now instanceof Double a && set instanceof Double b ? Math.abs(a - b) < 0.005 : now.equals(set)) {
			option.codec().parse(JsonOps.INSTANCE, this.before.get(module)).result().ifPresent(value -> {
				option.set(value);
				this.changed = true;
			});
		}
	}
}

package com.bananaos.mixin;

import com.bananaos.client.Clicks;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A soft click for every button in the game, see {@link Clicks}. */
@Mixin(SoundManager.class)
abstract class ClickSoundMixin {
	@ModifyVariable(method = "play", at = @At("HEAD"), argsOnly = true)
	private SoundInstance bananaos$soft(SoundInstance sound) {
		return Clicks.soften(sound);
	}
}

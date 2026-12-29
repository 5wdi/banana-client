package com.bananaos.mixin;

import com.bananaos.client.Effects;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swaps the particles of a totem for a chosen effect, and hears when something dies. */
@Mixin(ClientPacketListener.class)
abstract class TotemMixin {
	@Shadow
	private ClientLevel level;

	/** Only the particles; the sound and the totem on the screen stay. */
	@WrapWithCondition(method = "handleEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;I)V"))
	private boolean bananaos$popped(ParticleEngine engine, Entity entity, ParticleOptions particle, int time) {
		return !Effects.popped(entity);
	}

	@Inject(method = "handleEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;handleEntityEvent(B)V"))
	private void bananaos$died(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		if (packet.getEventId() == 3) {
			Effects.died(packet.getEntity(this.level));
		}
	}
}

package com.bananaos.mixin;

import com.bananaos.client.ChatTweaks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Lets {@link ChatTweaks} change messages on their way into the chat. */
@Mixin(ChatComponent.class)
abstract class ChatMixin {
	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	/** The same, cut into lines; the newest one comes first. */
	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	@WrapMethod(method = "addMessage")
	private void bananaos$tweak(Component message, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, Operation<Void> original) {
		if (ChatTweaks.repeats(message, this.allMessages.isEmpty() ? null : this.allMessages.getFirst().content())) {
			this.allMessages.removeFirst();
			if (!this.trimmedMessages.isEmpty()) {
				this.trimmedMessages.removeFirst();
				while (!this.trimmedMessages.isEmpty() && !this.trimmedMessages.getFirst().endOfEntry()) {
					this.trimmedMessages.removeFirst();
				}
			}
		}
		original.call(ChatTweaks.change(message), signature, source, tag);
	}

	@ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100))
	private int bananaos$history(int most) {
		return ChatTweaks.history(most);
	}
}

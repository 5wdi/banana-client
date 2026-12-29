package com.bananaos.client;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Small helpers for the chat: the time, repeated messages, your name, a longer history and smooth new lines. */
public final class ChatTweaks {
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
	private static final DateTimeFormatter HALF_DAY = DateTimeFormatter.ofPattern("h:mm a", Locale.ROOT);
	private static final int LONG_HISTORY = 2000;

	private static String last = "";
	private static int times;
	/** How the last message ended up in the chat. */
	@Nullable
	private static Component lastShown;
	private static long movedAt;

	private ChatTweaks() {
	}

	private static boolean on(Option option) {
		return Modules.CHAT_TWEAKS.isOn() && option.chosen() > 0;
	}

	/** Whether this message says the same as the newest one in the chat, which can go then. */
	public static boolean repeats(Component message, @Nullable Component newest) {
		String text = message.getString();
		boolean same = on(Modules.CHAT_STACK) && newest != null && newest == lastShown && !text.isBlank() && text.equals(last);
		times = same ? times + 1 : 1;
		last = text;
		return same;
	}

	/** The message as it goes into the chat. Call {@link #repeats} first. */
	public static Component change(Component message) {
		lastShown = message;
		if (!Modules.CHAT_TWEAKS.isOn()) {
			return message;
		}
		movedAt = Util.getMillis();
		String text = message.getString();
		if (text.isBlank()) {
			return message;
		}
		MutableComponent result = Component.empty();
		if (on(Modules.CHAT_TIME)) {
			String time = LocalTime.now().format(Modules.CHAT_TIME.chosen() == 1 ? DAY : HALF_DAY);
			result.append(Component.literal("[" + time + "] ").withStyle(ChatFormatting.GRAY));
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (on(Modules.CHAT_NAME) && minecraft.player != null && mentions(text, minecraft.player.getGameProfile().name())) {
			// Parts with a color of their own keep it.
			result.append(Component.empty().withStyle(style -> style.withColor(0xFFD23F)).append(message));
			if (times == 1) {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F, 0.35F));
			}
		} else {
			result.append(message);
		}
		if (times > 1) {
			result.append(Component.literal(" (x" + times + ")").withStyle(ChatFormatting.GRAY));
		}
		lastShown = result;
		return result;
	}

	/** Whether someone else says a name, so not only as the one who wrote the message. */
	static boolean mentions(String text, String name) {
		String all = text.toLowerCase(Locale.ROOT);
		String wanted = name.toLowerCase(Locale.ROOT);
		// "<Name> hello" or "[Rank] Name: hello"
		int said = all.startsWith("<") ? all.indexOf('>') : all.indexOf(": ");
		for (int at = all.indexOf(wanted, Math.max(0, said)); at >= 0; at = all.indexOf(wanted, at + 1)) {
			boolean starts = at == 0 || !letter(all.charAt(at - 1));
			int end = at + wanted.length();
			if (starts && (end >= all.length() || !letter(all.charAt(end)))) {
				return said >= 0;
			}
		}
		return false;
	}

	private static boolean letter(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** How many messages the chat remembers. */
	public static int history(int normal) {
		return on(Modules.CHAT_HISTORY) ? LONG_HISTORY : normal;
	}

	/** How far below their place the messages are, in the pixels of the interface. */
	public static float slide() {
		return on(Modules.CHAT_SMOOTH) ? 9F * (1F - Cosmetics.ease((Util.getMillis() - movedAt) / 1000F, -0.18F, 0.18F)) * 2F : 0F;
	}
}

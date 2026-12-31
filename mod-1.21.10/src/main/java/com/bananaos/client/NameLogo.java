package com.bananaos.client;

import com.bananaos.BananaOs;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Avatar;

/** The small banana next to everyone who plays with Banana Client, in the player list and above their head. */
public final class NameLogo {
	/** A letter of our own font that looks like a banana, and a narrow space. White, so it keeps its colors next to a colored name. */
	private static final Map<Rank, Component> LOGOS = new EnumMap<>(Rank.class);

	static {
		for (Rank rank : Rank.values()) {
			LOGOS.put(rank, Component.literal(rank.banana + " ").withStyle(style -> style.withFont(new FontDescription.Resource(BananaOs.id("logo"))).withColor(0xFFFFFF)));
		}
	}

	private static boolean broken;

	private NameLogo() {
	}

	/** The banana of a rank, with a small space after it. */
	static Component of(Rank rank) {
		return LOGOS.get(rank);
	}

	/** The same banana as a picture. */
	public static ResourceLocation picture(Rank rank) {
		return BananaOs.id("textures/font/logo" + switch (rank) {
			case OWNER -> "_gold";
			case STAFF -> "_cool";
			case BOOSTER -> "_purple";
			case TESTER -> "_green";
			default -> "";
		} + ".png");
	}

	/** The name in the player list. */
	public static Component inTab(UUID player, Component name) {
		return Modules.LOGO_WHERE.chosen() == 2 ? name : with(player, name);
	}

	/** The name with a banana in front of it, if that player uses Banana Client. */
	private static Component with(UUID player, Component name) {
		if (broken || !Modules.NAME_LOGO.isOn()) {
			return name;
		}
		try {
			// Next to each other instead of inside, so neither takes over the color of the other.
			return Online.uses(player) ? Component.empty().append(LOGOS.get(rank(player))).append(name) : name;
		} catch (RuntimeException e) {
			broken = true;
			ClientSettings.LOGGER.warn("Banana Client: the logo next to names is off until the next start", e);
			return name;
		}
	}

	/** Gold for the owners, purple for boosters and so on. */
	private static Rank rank(UUID player) {
		Looks looks = Looks.isYou(player) ? null : Online.looks(player);
		return looks == null ? Looks.isYou(player) ? Rank.yours() : Rank.NONE : looks.rank();
	}

	/** The name above the head. When the game hides it, it stays hidden. */
	public static void tag(Avatar player, AvatarRenderState state) {
		if (state.nameTag != null && Modules.LOGO_WHERE.chosen() != 1) {
			state.nameTag = with(player.getUUID(), state.nameTag);
		}
	}
}

package com.bananaos.client;

import com.bananaos.BananaOs;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;

/** The banana capes: yellow for everyone, purple for boosters and gold for the staff. They also go on an elytra. */
public final class Capes {
	private static final String MEMBER = "MEMBER";
	private static final String BOOSTER = "BOOSTER";
	private static final String GOLD = "GOLD";
	private static final ClientAsset.ResourceTexture YELLOW_CAPE = new ClientAsset.ResourceTexture(BananaOs.id("cosmetics/cape_member"));
	private static final ClientAsset.ResourceTexture PURPLE_CAPE = new ClientAsset.ResourceTexture(BananaOs.id("cosmetics/cape_booster"));
	private static final ClientAsset.ResourceTexture GOLD_CAPE = new ClientAsset.ResourceTexture(BananaOs.id("cosmetics/cape_gold"));

	private Capes() {
	}

	/** The cape you wear, or empty for none. */
	static String mine() {
		if (!Modules.CAPE.isOn()) {
			return "";
		}
		return switch (Modules.CAPE_LOOK.chosen()) {
			case 1 -> MEMBER;
			case 2 -> BOOSTER;
			case 3 -> GOLD;
			default -> best(Rank.yours());
		};
	}

	private static String best(Rank rank) {
		return rank.has(Rank.STAFF) ? GOLD : rank == Rank.BOOSTER ? BOOSTER : MEMBER;
	}

	/** Puts it on a player who is about to be drawn. */
	public static void wear(Avatar player, AvatarRenderState state) {
		boolean you = Looks.isYou(player.getUUID());
		Looks looks = you || Settings.OTHER_CAPES.chosen() == 0 ? null : Online.looks(player.getUUID());
		String cape = you ? mine() : looks == null ? "" : looks.cape();
		Rank rank = you ? Rank.yours() : looks == null ? Rank.NONE : looks.rank();
		// The server checks it as well.
		ClientAsset.ResourceTexture texture = cape.equals(GOLD) && rank.has(Rank.STAFF) ? GOLD_CAPE : cape.equals(BOOSTER) && rank.has(Rank.BOOSTER) ? PURPLE_CAPE : cape.isEmpty() ? null : YELLOW_CAPE;
		if (texture != null && state.skin != null) {
			PlayerSkin skin = state.skin;
			state.skin = new PlayerSkin(skin.body(), texture, texture, skin.model(), skin.secure());
			state.showCape = true;
		}
	}
}

package com.bananaos.client;

import com.bananaos.BananaOs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** Banana Client's own capes. The game draws them like any other cape, and an elytra gets the same look. */
public final class Capes {
	/** The pictures are made by art/capes.py. */
	public record Cape(String id, Component name, ClientAsset.Texture texture) {
	}

	/** A skin with a cape put on it, kept so it isn't made again for every frame. */
	private record Worn(PlayerSkin from, Cape cape, PlayerSkin skin) {
	}

	public static final List<Cape> ALL = new ArrayList<>();
	private static final Map<String, Cape> BY_ID = new HashMap<>();
	private static final Map<UUID, Worn> WORN = new HashMap<>();
	private static final int MOST_WORN = 300;

	/** The cape to show in the menu instead of the picked one, or null while the menu isn't drawing you. */
	@Nullable
	private static String trying;
	/** How far you are turned around in the menu, in degrees. */
	private static float turned;
	private static boolean broken;

	static {
		add("banana", "Banana");
		add("party", "Banana Party");
		add("golden", "Golden");
		add("moon", "Banana Moon");
		add("bananas", "Bananas");
		add("jakes_cat", "Jakes Cat");
		add("5wdis_cat", "5wdis Cat");
		add("sunset", "Sunset");
		add("ocean", "Ocean");
		add("galaxy", "Galaxy");
		add("christmas", "Christmas");
		add("blossom", "Blossom");
	}

	private Capes() {
	}

	private static void add(String id, String name) {
		// The game adds "textures/" and ".png" by itself.
		Cape cape = new Cape(id, Component.literal(name), new ClientAsset.ResourceTexture(BananaOs.id("capes/" + id)));
		ALL.add(cape);
		BY_ID.put(id, cape);
	}

	/** Called after the game collected what to draw of a player. Puts the cape on, and the logo next to the name. */
	public static void wear(Avatar player, AvatarRenderState state) {
		NameLogo.tag(player, state);
		if (broken) {
			return;
		}
		try {
			Cape cape = of(player.getUUID());
			if (cape != null) {
				state.skin = with(player.getUUID(), state.skin, cape);
				state.showCape = true;
			}
		} catch (RuntimeException e) {
			broken = true;
			ClientSettings.LOGGER.warn("Banana Client: capes are off until the next start", e);
		}
	}

	/** The cape somebody wears, or null for none and for one this version doesn't have. */
	@Nullable
	private static Cape of(UUID player) {
		if (Looks.isYou(player)) {
			return BY_ID.get(trying != null ? trying : ClientSettings.pick("cape"));
		}
		Looks looks = Looks.of(player);
		return looks == null ? null : BY_ID.get(looks.cape());
	}

	private static PlayerSkin with(UUID player, PlayerSkin skin, Cape cape) {
		Worn worn = WORN.get(player);
		if (worn == null || worn.cape != cape || worn.from != skin) {
			if (WORN.size() >= MOST_WORN) {
				WORN.clear();
			}
			worn = new Worn(skin, cape, new PlayerSkin(skin.body(), cape.texture, cape.texture, skin.model(), skin.secure()));
			WORN.put(player, worn);
		}
		return worn.skin;
	}

	/** Draws you in the menu, turned around and with a cape you may not have picked. */
	public static void preview(String cape, float angle, Runnable draw) {
		trying = cape;
		turned = angle;
		try {
			draw.run();
		} finally {
			trying = null;
			turned = 0F;
		}
	}

	/** Turns the player the game is about to draw in a menu. */
	public static EntityRenderState turn(EntityRenderState state) {
		if (turned != 0F && state instanceof AvatarRenderState player) {
			player.bodyRot += turned;
		}
		return state;
	}
}

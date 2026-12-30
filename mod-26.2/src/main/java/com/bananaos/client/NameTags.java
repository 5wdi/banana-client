package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The names of cats and pets: what they are called, and the small text next to them. */
public final class NameTags {
	public static final int LONGEST = 20;
	private static final float SIZE = 0.017F;
	private static final double SEEN = 24;
	private static final int BACK = 0x50000000;
	private static final int MOST_TEXTS = 200;
	private static final Map<String, Component> TEXTS = new HashMap<>();
	private static boolean broken;

	private NameTags() {
	}

	/** The name you gave a cat or a pet, or empty. {@code what} is "cat" or "pet". */
	public static String given(String what, String id) {
		return id.isEmpty() ? "" : clean(ClientSettings.pick("name." + what + "." + id));
	}

	public static void give(String what, String id, String name) {
		ClientSettings.pick("name." + what + "." + id, clean(name));
	}

	/** Names come from other players too, so only what fits on one short line is left. */
	static String clean(String name) {
		return Online.clean(name, LONGEST);
	}

	/** What to show for a cat: its own name, or what this kind of cat is called. */
	static String cat(String id, String given) {
		if (!given.isEmpty()) {
			return given;
		}
		for (Module module : Modules.ALL) {
			if (module.id.equals(id)) {
				return module.name.getString();
			}
		}
		return "";
	}

	/** Your own cat, by the id of its module, or empty. */
	public static String yourCat() {
		return Modules.BANANAS.isOn() ? Modules.BANANAS.id : Modules.JAKES_CAT.isOn() ? Modules.JAKES_CAT.id : Modules.FIVES_CAT.isOn() ? Modules.FIVES_CAT.id : "";
	}

	/** Every name that can be seen, after everything else. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera, Quaternionf turned) {
		if (broken || Settings.NAMES.chosen() == 0) {
			return;
		}
		try {
			Vector3f right = turned.transform(new Vector3f(1F, 0F, 0F));
			Tag tag = (name, at, beside) -> draw(pose, collector, camera, turned, right, name, at, beside);
			Cosmetics.names(tag);
			Pets.names(tag);
		} catch (RuntimeException e) {
			broken = true;
			ClientSettings.LOGGER.warn("Banana Client: the names of cats and pets are off until the next start", e);
		}
	}

	/** Shows a name at a place in the world: above it, or to the right of it for one on a player. */
	interface Tag {
		void show(String name, Vec3 at, float beside);
	}

	private static void draw(PoseStack pose, SubmitNodeCollector collector, Vec3 camera, Quaternionf turned, Vector3f right, String name, Vec3 at, float beside) {
		Minecraft minecraft = Minecraft.getInstance();
		double away = at.distanceTo(camera);
		if (name.isEmpty() || away > SEEN || away < 0.4 || minecraft.level == null) {
			return;
		}
		if (TEXTS.size() > MOST_TEXTS) {
			TEXTS.clear();
		}
		Component text = TEXTS.computeIfAbsent(name, Component::literal);
		float width = minecraft.font.width(text);
		// Fades out instead of just being gone.
		float seen = (float) Math.min(1, (SEEN - away) / 5);
		if (seen < 0.05F) {
			return;
		}
		PoseStack own = new PoseStack();
		own.last().set(pose.last());
		own.mulPose(new Matrix4f().translation((float) (at.x - camera.x) + right.x * beside, (float) (at.y - camera.y) + right.y * beside, (float) (at.z - camera.z) + right.z * beside)
			.rotate(turned).scale(SIZE, -SIZE, SIZE));
		int light = Compat.light(minecraft.level, BlockPos.containing(at.x, at.y, at.z));
		float x = beside > 0F ? 0F : -width / 2F;
		collector.submitText(own, x, -4F, text.getVisualOrderText(), false, Font.DisplayMode.NORMAL, light, com.bananaos.Ui.alpha(0xFFFFFF, seen), com.bananaos.Ui.fade(BACK, seen), 0);
	}
}

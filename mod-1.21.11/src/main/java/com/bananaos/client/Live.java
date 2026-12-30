package com.bananaos.client;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Counts things while playing. Everything starts over when joining a world or server. */
public final class Live {
	private static final long COMBO_TIME = 3000;
	private static final long HURT_PAUSE = 450;

	private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
	private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();

	private static boolean playing;
	static long joinedAt;
	static double speed;
	static int combo;
	private static long lastHit;
	private static int lastTarget = -1;
	private static int lastHurtTime;
	@Nullable
	private static Vec3 lastPosition;

	private Live() {
	}

	// --- called by the mixins ---

	public static void tick() {
		ClientSettings.load();
		Online.tick();
		DiscordStatus.tick();
		Music.tick();
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			if (playing) {
				Pets.left();
				OtherCats.left();
				Effects.left();
				LyricsSky.left();
			}
			playing = false;
			// Or it would still be on in the next world, and that may be a server that forbids it.
			FreeLook.tick();
			return;
		}
		if (!playing) {
			joined();
		}
		Vec3 now = player.position();
		if (lastPosition != null) {
			double step = Math.hypot(now.x - lastPosition.x, now.z - lastPosition.z);
			// Teleports and changing dimension aren't walking.
			if (step < 10) {
				speed += (step * 20 - speed) * 0.35;
			}
		}
		lastPosition = now;
		if (player.hurtTime > lastHurtTime || Util.getMillis() - lastHit > COMBO_TIME) {
			combo = 0;
		}
		lastHurtTime = player.hurtTime;
		CatLife.tick();
		Pets.tick();
		Effects.tick();
		FreeLook.tick();
		for (Module.Hud hud : Modules.HUDS) {
			if (hud.isOn()) {
				hud.tick();
			}
		}
	}

	public static void clicked(boolean left) {
		(left ? LEFT : RIGHT).add(Util.getMillis());
	}

	public static void attacked(Entity target) {
		Effects.attacked(target);
		long now = Util.getMillis();
		// A target can only be hurt twice a second, so faster clicks on the same one don't count.
		if (!(target instanceof LivingEntity living) || living.isDeadOrDying() || target.getId() == lastTarget && now - lastHit < HURT_PAUSE) {
			return;
		}
		lastHit = now;
		lastTarget = target.getId();
		combo++;
	}

	static int clicksPerSecond(boolean left) {
		ArrayDeque<Long> clicks = left ? LEFT : RIGHT;
		long since = Util.getMillis() - 1000;
		while (!clicks.isEmpty() && clicks.peek() < since) {
			clicks.poll();
		}
		return clicks.size();
	}

	private static void joined() {
		playing = true;
		joinedAt = Util.getMillis();
		speed = 0;
		combo = 0;
		lastTarget = -1;
		lastPosition = null;
		LEFT.clear();
		RIGHT.clear();
	}
}

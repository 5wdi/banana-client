package com.bananaos.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Knows when a totem pops and when you beat something, and starts the {@link EffectShow} for it. Others with Banana Client have theirs. */
public final class Effects {
	/** How long after your last hit something still counts as yours. */
	private static final long YOURS = 5000;
	/** Some servers take a beaten player away without letting them die; right after a hit nothing else does that. */
	private static final long VANISHED = 500;
	private static final double NEAR = 8;

	private record Hit(LivingEntity target, long time) {
	}

	private static final List<Hit> HITS = new ArrayList<>();
	/** What died just now and when, by its number, so it counts once. */
	private static final Map<Integer, Long> DIED = new HashMap<>();
	private static boolean broken;

	private Effects() {
	}

	/** You hit something. */
	static void attacked(Entity target) {
		if (broken || !Modules.KILL_EFFECTS.isOn() && !Modules.FIGHT_STATS.isOn()) {
			return;
		}
		Entity whole = target instanceof EnderDragonPart part ? part.parentMob : target;
		// Not armor stands and the like.
		if (whole instanceof LivingEntity living && (living instanceof Player || living instanceof Mob) && !living.isDeadOrDying()) {
			HITS.removeIf(hit -> hit.target == living);
			HITS.add(new Hit(living, Util.getMillis()));
		}
	}

	/** A totem saved somebody. Gives whether an effect is shown instead of the usual particles. */
	public static boolean popped(Entity entity) {
		if (broken || !(entity instanceof Player)) {
			return false;
		}
		try {
			Looks looks = Looks.of(entity.getUUID());
			return looks != null && start(looks.totem(), entity, true, entity == Minecraft.getInstance().player && Modules.TOTEM_SIZE.chosen() == 1);
		} catch (RuntimeException e) {
			broke(e);
			return false;
		}
	}

	/** The server says that something died. */
	public static void died(@Nullable Entity entity) {
		if (broken || !(entity instanceof Player || entity instanceof Mob)) {
			return;
		}
		try {
			LivingEntity living = (LivingEntity) entity;
			boolean yours = false;
			for (Iterator<Hit> hits = HITS.iterator(); hits.hasNext();) {
				if (hits.next().target == living) {
					hits.remove();
					yours = true;
				}
			}
			beaten(living, yours);
		} catch (RuntimeException e) {
			broke(e);
		}
	}

	static void tick() {
		if (broken || HITS.isEmpty() && EffectShow.isIdle() && DIED.isEmpty() || Minecraft.getInstance().isPaused()) {
			return;
		}
		try {
			long now = Util.getMillis();
			DIED.values().removeIf(time -> now - time > YOURS);
			watch(now);
			EffectShow.tickAll();
		} catch (RuntimeException e) {
			broke(e);
		}
	}

	static void left() {
		HITS.clear();
		EffectShow.clear();
		DIED.clear();
	}

	/** Looks after what you hit: it can also die without the server saying so. */
	private static void watch(long now) {
		Minecraft minecraft = Minecraft.getInstance();
		for (Iterator<Hit> hits = HITS.iterator(); hits.hasNext();) {
			Hit hit = hits.next();
			LivingEntity target = hit.target;
			if (target.level() != minecraft.level || now - hit.time > YOURS) {
				hits.remove();
			} else if (target.isDeadOrDying()) {
				hits.remove();
				beaten(target, true);
			} else if (target.isRemoved()) {
				hits.remove();
				if (now - hit.time < VANISHED && target.hurtTime > 0 && minecraft.player != null && minecraft.player.distanceToSqr(target) < NEAR * NEAR) {
					beaten(target, true);
				}
			}
		}
	}

	private static void beaten(LivingEntity victim, boolean yours) {
		if (DIED.putIfAbsent(victim.getId(), Util.getMillis()) != null) {
			return;
		}
		if (yours) {
			Live.won();
		}
		DamageSource source = victim.getLastDamageSource();
		if (source != null && source.getEntity() instanceof Player winner && winner != victim) {
			Looks looks = Looks.of(winner.getUUID());
			if (looks != null && start(looks.kill(), victim, false, winner == Minecraft.getInstance().player && Modules.KILL_SIZE.chosen() == 1)) {
				return;
			}
		}
		if (yours) {
			start(Looks.mine().kill(), victim, false, Modules.KILL_SIZE.chosen() == 1);
		}
	}

	private static boolean start(String name, Entity where, boolean follow, boolean big) {
		return !name.isEmpty() && EffectShow.start(name, where, follow, big);
	}

	static void broke(RuntimeException e) {
		if (broken) {
			return;
		}
		broken = true;
		left();
		ClientSettings.LOGGER.warn("Banana Client: totem pops and kill effects are off until you restart", e);
	}
}

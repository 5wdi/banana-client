package com.bananaos.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Particles of your own for a totem that pops and for something you beat. Others with Banana Client have theirs. */
public final class Effects {
	/** How long after your last hit something still counts as yours. */
	private static final long YOURS = 5000;
	/** Some servers take a beaten player away without letting them die; right after a hit nothing else does that. */
	private static final long VANISHED = 500;
	private static final double NEAR = 8;
	private static final int MOST = 10;

	private record Hit(LivingEntity target, long time) {
	}

	private static final List<Hit> HITS = new ArrayList<>();
	private static final List<Running> RUNNING = new ArrayList<>();
	/** What died just now and when, by its number, so it counts once. */
	private static final Map<Integer, Long> DIED = new HashMap<>();
	private static boolean broken;

	private Effects() {
	}

	/** You hit something. */
	static void attacked(Entity target) {
		if (broken || !Modules.KILL_EFFECTS.isOn()) {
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
			return looks != null && start(looks.totem(), entity, true);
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
		if (broken || HITS.isEmpty() && RUNNING.isEmpty() && DIED.isEmpty()) {
			return;
		}
		try {
			long now = Util.getMillis();
			DIED.values().removeIf(time -> now - time > YOURS);
			watch(now);
			ClientLevel level = Minecraft.getInstance().level;
			RUNNING.removeIf(running -> running.level != level || !running.tick());
		} catch (RuntimeException e) {
			broke(e);
		}
	}

	static void left() {
		HITS.clear();
		RUNNING.clear();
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
		DamageSource source = victim.getLastDamageSource();
		if (source != null && source.getEntity() instanceof Player winner && winner != victim) {
			Looks looks = Looks.of(winner.getUUID());
			if (looks != null && start(looks.kill(), victim, false)) {
				return;
			}
		}
		if (yours) {
			start(Looks.mine().kill(), victim, false);
		}
	}

	/** Starts an effect by its name; false for none and for names only a newer version knows. */
	private static boolean start(String name, Entity where, boolean follow) {
		int length = switch (name) {
			case "Leaves", "Snow" -> 40;
			case "Explosion" -> 8;
			case "Bananas" -> 12;
			case "Hearts" -> 24;
			case "Fireworks" -> 17;
			default -> 0;
		};
		if (length == 0 || !(where.level() instanceof ClientLevel level)) {
			return false;
		}
		while (RUNNING.size() >= MOST) {
			RUNNING.removeFirst();
		}
		RUNNING.add(new Running(name, length, level, where, follow));
		return true;
	}

	private static void broke(RuntimeException e) {
		broken = true;
		left();
		ClientSettings.LOGGER.warn("Banana Client: totem pops and kill effects are off until you restart", e);
	}

	private static double random(double from, double to) {
		return ThreadLocalRandom.current().nextDouble(from, to);
	}

	/** One effect on its way. None adds more than about 150 particles, spread over its ticks. */
	private static final class Running {
		private static final double TURN = Math.PI * 2;
		private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));

		private static final ParticleOptions[] LEAVES = {
			ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFF2C230), ParticleTypes.CHERRY_LEAVES, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFE0762A), ParticleTypes.PALE_OAK_LEAVES,
			ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF7DB63C)
		};
		private static final ParticleOptions[] PEELS = {new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GOLD_NUGGET)), new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GLOWSTONE_DUST))};
		private static final ParticleOptions BANANA = new DustParticleOptions(0xFFD92E, 1.1F);
		private static final ParticleOptions BANANA_TIP = new DustParticleOptions(0x6B4416, 0.8F);
		private static final ParticleOptions PINK = new DustParticleOptions(0xFF6FA5, 0.8F);
		private static final ParticleOptions YELLOW = new DustParticleOptions(0xFFD92E, 1.2F);
		private static final ParticleOptions ORANGE = new DustParticleOptions(0xFF8A1F, 1.2F);

		private final String name;
		private final int length;
		private final ClientLevel level;
		private final Entity target;
		private final boolean follow;
		/** Whether you are looking out of the middle of it, where a flash would only blind you. */
		private final boolean inside;
		private final double width;
		private final double height;
		private final double turned = random(0, TURN);
		private double x;
		private double y;
		private double z;
		private int age;

		private Running(String name, int length, ClientLevel level, Entity target, boolean follow) {
			this.name = name;
			this.length = length;
			this.level = level;
			this.target = target;
			this.follow = follow;
			Minecraft minecraft = Minecraft.getInstance();
			this.inside = target == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
			// A ghast or the dragon shouldn't fill the sky.
			this.width = Math.min(3, target.getBbWidth());
			this.height = Math.min(4, target.getBbHeight());
			this.move();
		}

		private void move() {
			this.x = this.target.getX();
			this.y = this.target.getY();
			this.z = this.target.getZ();
		}

		/** Gives false when it is over. */
		private boolean tick() {
			if (this.follow && !this.target.isRemoved()) {
				this.move();
			}
			switch (this.name) {
				case "Leaves" -> this.leaves();
				case "Explosion" -> this.explosion();
				case "Bananas" -> this.bananas();
				case "Hearts" -> this.hearts();
				case "Fireworks" -> this.fireworks();
				case "Snow" -> this.snow();
				default -> {
				}
			}
			return ++this.age < this.length;
		}

		/** Three arms of leaves that wind down from above; every leaf then sails to the ground by itself. */
		private void leaves() {
			double done = this.age / (double) this.length;
			for (int arm = 0; arm < 3; arm++) {
				double angle = this.turned + this.age * 0.38 + arm * TURN / 3;
				double out = this.width / 2 + 0.35 + done * 0.9 + random(-0.1, 0.1);
				this.add(LEAVES[(this.age + arm) % LEAVES.length], Math.cos(angle) * out, this.height + 1.3 - done * this.height + random(-0.1, 0.1), Math.sin(angle) * out, 0, 0, 0);
			}
		}

		/** A flash, a ring of smoke and sparks that fly off. */
		private void explosion() {
			double middle = this.height / 2;
			if (this.age == 0) {
				if (!this.inside) {
					this.add(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFE2A0), 0, middle, 0, 0, 0, 0);
					this.add(ParticleTypes.EXPLOSION, 0, middle, 0, 0, 0, 0);
				}
				this.sound(0.7F);
				this.ball(ParticleTypes.POOF, 36, middle, 0.22);
				this.ball(ParticleTypes.FLAME, 36, middle, 0.3);
			} else if (this.age < 3) {
				this.ball(ParticleTypes.FIREWORK, 14, middle, 0.35);
			} else {
				for (int i = 0; i < 6; i++) {
					double angle = random(0, TURN);
					double out = this.width / 2 + random(0.3, 1.4);
					this.add(i % 2 == 0 ? ParticleTypes.SMOKE : ParticleTypes.ELECTRIC_SPARK, Math.cos(angle) * out, random(0, this.height + 0.6), Math.sin(angle) * out, 0, 0.02, 0);
				}
			}
		}

		/** Small bananas drawn in the air around it, while yellow bits fly off in an arc. */
		private void bananas() {
			for (int i = 0; i < 7; i++) {
				double angle = random(0, TURN);
				double speed = random(0.08, 0.2);
				this.add(PEELS[i % PEELS.length], Math.cos(angle) * 0.2, this.height * 0.6, Math.sin(angle) * 0.2, Math.cos(angle) * speed, random(0.22, 0.42), Math.sin(angle) * speed);
			}
			if (this.age % 2 == 0) {
				int number = this.age / 2;
				double angle = this.turned + number * GOLDEN;
				double out = this.width / 2 + 0.75;
				this.banana(Math.cos(angle) * out, this.height * (0.35 + number % 3 * 0.35), Math.sin(angle) * out, angle);
			}
		}

		/** A bow of dust with brown ends, seen best from outside. */
		private void banana(double x, double y, double z, double angle) {
			double tilt = random(-0.5, 0.5);
			for (int i = 0; i < 10; i++) {
				double along = (i / 9.0 - 0.5) * 2.4 + tilt;
				double side = Math.sin(along) * 0.34;
				this.add(i == 0 || i == 9 ? BANANA_TIP : BANANA, x - Math.sin(angle) * side, y + 0.2 - Math.cos(along) * 0.34, z + Math.cos(angle) * side, 0, 0, 0);
			}
		}

		/** Rings of hearts that rise, with a little pink around them. */
		private void hearts() {
			if (this.age % 6 == 0) {
				double out = this.width / 2 + 0.45;
				for (int i = 0; i < 8; i++) {
					double angle = this.turned + this.age * 0.1 + i * TURN / 8;
					this.add(ParticleTypes.HEART, Math.cos(angle) * out, 0.3 + this.age / (double) this.length * (this.height + 0.6), Math.sin(angle) * out, 0, 0, 0);
				}
			}
			for (int i = 0; i < 3; i++) {
				double angle = random(0, TURN);
				double out = this.width / 2 + random(0.2, 0.9);
				this.add(PINK, Math.cos(angle) * out, random(0.1, this.height + 0.6), Math.sin(angle) * out, 0, 0, 0);
			}
		}

		/** Three bursts above it, one after the other, in yellow and orange. */
		private void fireworks() {
			if (this.age % 8 != 0) {
				return;
			}
			int number = this.age / 8;
			double angle = this.turned + number * TURN / 3;
			double x = Math.cos(angle) * 0.9;
			double y = this.height + 0.9 + number * 0.4;
			double z = Math.sin(angle) * 0.9;
			if (!this.inside) {
				this.add(ColorParticleOption.create(ParticleTypes.FLASH, number == 1 ? 0xFFFF9A2E : 0xFFFFD92E), x, y, z, 0, 0, 0);
			}
			this.sound(1.1F + number * 0.15F);
			for (int i = 0; i < 48; i++) {
				double up = 1 - (i + 0.5) / 24;
				double flat = Math.sqrt(1 - up * up);
				double turn = i * GOLDEN;
				double outX = Math.cos(turn) * flat;
				double outZ = Math.sin(turn) * flat;
				if (i % 3 == 0) {
					// Dust hardly moves, so it is the glow in the middle.
					this.add(i % 2 == 0 ? YELLOW : ORANGE, x + outX * 0.5, y + up * 0.5, z + outZ * 0.5, outX, up, outZ);
				} else {
					this.add(i % 3 == 1 ? ParticleTypes.FLAME : ParticleTypes.FIREWORK, x, y, z, outX * 0.16, up * 0.16, outZ * 0.16);
				}
			}
		}

		/** Snow that falls from above and a swirl of it going round. */
		private void snow() {
			double done = this.age / (double) this.length;
			for (int arm = 0; arm < 2; arm++) {
				double angle = this.turned + this.age * 0.42 + arm * Math.PI;
				double out = this.width / 2 + 0.7 - done * 0.3;
				this.add(ParticleTypes.SNOWFLAKE, Math.cos(angle) * out, 0.2 + done * (this.height + 0.4), Math.sin(angle) * out, -Math.sin(angle) * 0.12, 0.05, Math.cos(angle) * 0.12);
			}
			double angle = random(0, TURN);
			double out = random(0, this.width / 2 + 1);
			this.add(ParticleTypes.SNOWFLAKE, Math.cos(angle) * out, this.height + random(0.8, 1.4), Math.sin(angle) * out, 0, -0.03, 0);
			if (this.age == 0) {
				this.ball(ParticleTypes.SNOWFLAKE, 24, this.height / 2, 0.15);
			}
		}

		/** Particles that fly off evenly to all sides. */
		private void ball(ParticleOptions particle, int count, double middle, double speed) {
			for (int i = 0; i < count; i++) {
				double up = 1 - (i + 0.5) * 2 / count;
				double flat = Math.sqrt(1 - up * up);
				double angle = this.turned + i * GOLDEN;
				double fast = speed * random(0.7, 1.1);
				double outX = Math.cos(angle) * flat;
				double outZ = Math.sin(angle) * flat;
				this.add(particle, outX * 0.4, middle + up * 0.4, outZ * 0.4, outX * fast, up * fast, outZ * fast);
			}
		}

		/** Goes through the level, so the particle setting of the game counts. */
		private void add(ParticleOptions particle, double x, double y, double z, double speedX, double speedY, double speedZ) {
			this.level.addParticle(particle, this.x + x, this.y + y, this.z + z, speedX, speedY, speedZ);
		}

		private void sound(float pitch) {
			this.level.playLocalSound(this.x, this.y, this.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.25F, pitch, false);
		}
	}
}

package com.bananaos;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.jspecify.annotations.Nullable;

/** The worlds played last, read in the background while the start menu is already showing. */
public final class RecentWorlds {
	private static final int LIMIT = 20;

	@Nullable
	private CompletableFuture<List<LevelSummary>> loading;
	private List<LevelSummary> worlds = List.of();

	public List<LevelSummary> worlds() {
		return this.worlds;
	}

	public void load(Minecraft minecraft) {
		try {
			LevelStorageSource source = minecraft.getLevelSource();
			this.loading = source.loadLevelSummaries(source.findLevelCandidates()).exceptionally(error -> List.of());
		} catch (LevelStorageException e) {
			this.loading = null;
		}
	}

	/** Takes over a finished list; returns whether there is something new to show. */
	public boolean poll() {
		if (this.loading == null || !this.loading.isDone()) {
			return false;
		}
		// Summaries sort newest first.
		this.worlds = this.loading.join().stream().filter(LevelSummary::primaryActionActive).sorted().limit(LIMIT).toList();
		this.loading = null;
		return true;
	}

	/** "5m ago" style text, or the date for anything older than a week. */
	public static Component ago(long time) {
		Instant instant = Instant.ofEpochMilli(time);
		Duration since = Duration.between(instant, Instant.now());
		if (since.toMinutes() < 1) {
			return Component.translatable("bananaos.ago.now");
		}
		if (since.toHours() < 1) {
			return Component.translatable("bananaos.ago.minutes", since.toMinutes());
		}
		if (since.toDays() < 1) {
			return Component.translatable("bananaos.ago.hours", since.toHours());
		}
		if (since.toDays() < 7) {
			return Component.translatable("bananaos.ago.days", since.toDays());
		}
		return Component.literal(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(instant.atZone(ZoneId.systemDefault())));
	}
}

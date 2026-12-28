package com.bananaos.screen;

import com.bananaos.OsMenu;
import com.bananaos.OsMenu;
import com.bananaos.BananaOs;
import com.bananaos.Ui;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** Black "PC is starting" screen with the banana logo, a loading ring and the startup sound. */
public class BootScreen extends PcScreen {
	private static final long DURATION = 4200;

	private long startedAt = -1;

	@Override
	public void tick() {
		// Wait until Minecraft's own loading screen has gone before switching the "PC" on.
		if (this.minecraft.gui.overlay() != null) {
			return;
		}
		if (this.startedAt < 0) {
			this.startedAt = Util.getMillis();
			this.minecraft.getSoundManager().play(new SimpleSoundInstance(BananaOs.id("startup"), SoundSource.MASTER, 1F, 1F,
				SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
		} else if (Util.getMillis() - this.startedAt >= DURATION) {
			this.finish();
		}
	}

	private void finish() {
		OsMenu.markBooted();
		this.minecraft.gui.setScreen(new LockScreen());
	}

	@Override
	protected void draw() {
		Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, 0xFF000000);
		if (this.startedAt < 0) {
			return;
		}
		long time = Util.getMillis() - this.startedAt;
		float alpha = Math.min(Mth.clamp((time - 300) / 700F, 0F, 1F), Mth.clamp((DURATION - time) / 350F, 0F, 1F));
		float centerX = Ui.width() / 2;
		float logo = Math.min(200, Ui.height() * 0.26F);
		float logoY = Ui.height() * 0.42F - logo / 2;
		Ui.logo(centerX - logo / 2, logoY, logo, alpha);
		Ui.centered(Ui.Type.TITLE, this.title, centerX, logoY + logo + 30, Ui.alpha(0xFFFFFF, alpha));
		Ui.spinner(centerX, Ui.height() * 0.8F, 44, time, alpha);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return this.skip();
	}

	@Override
	protected boolean onKey(KeyEvent event) {
		return this.skip();
	}

	private boolean skip() {
		// Ignore clicks from the first moment so a stray one doesn't hide the whole boot.
		if (this.startedAt >= 0 && Util.getMillis() - this.startedAt > 800) {
			this.finish();
		}
		return true;
	}
}

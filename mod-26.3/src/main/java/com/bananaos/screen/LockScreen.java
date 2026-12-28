package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Windows 11 lock screen: a big clock first, then the account picture with "Get started", then a short welcome. */
public class LockScreen extends PcScreen {
	private enum Stage {
		CLOCK, SIGN_IN, WELCOME
	}

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm");
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d");
	private static final long WELCOME = 1100;

	private Stage stage = Stage.CLOCK;
	private final long openedAt = Util.getMillis();
	private long stageAt = Util.getMillis();

	private void go(Stage next) {
		this.stage = next;
		this.stageAt = Util.getMillis();
		this.clearFocus();
	}

	@Override
	public void tick() {
		if (this.stage == Stage.WELCOME && Util.getMillis() - this.stageAt >= WELCOME) {
			this.minecraft.gui.setScreen(new DesktopScreen(true));
		}
	}

	@Override
	protected void draw() {
		long now = Util.getMillis();
		float moved = Ui.easeOut((now - this.stageAt) / 420F);
		float signIn = this.stage == Stage.CLOCK ? 0F : this.stage == Stage.SIGN_IN ? moved : 1F;
		Ui.wallpaper(signIn);
		Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, Ui.alpha(0x000A18, 0.12F + 0.18F * signIn));

		if (signIn < 1F) {
			this.drawClock(signIn);
		}
		if (this.stage == Stage.CLOCK) {
			this.button("unlock", BananaOs.text("get_started"), 0, 0, Ui.width(), Ui.height(), () -> this.go(Stage.SIGN_IN));
		} else {
			this.drawAccount(signIn);
		}
		this.drawCorner();

		// Fade in from the black boot screen.
		float black = 1F - (now - this.openedAt) / 600F;
		if (black > 0F) {
			Ui.rect(0, 0, Ui.width() + 1, Ui.height() + 1, Ui.alpha(0, black));
		}
	}

	private void drawClock(float gone) {
		LocalDateTime now = LocalDateTime.now();
		float centerX = Ui.width() / 2;
		float y = Ui.height() * 0.2F - gone * Ui.height() * 0.3F;
		Ui.centered(Ui.Type.SUBTITLE, Component.literal(DATE.format(now)), centerX, y - 66, Ui.alpha(0xFFFFFF, 1F - gone));
		Ui.centered(Ui.Type.CLOCK, Component.literal(TIME.format(now)), centerX, y, Ui.alpha(0xFFFFFF, 1F - gone));
	}

	private void drawAccount(float shown) {
		float centerX = Ui.width() / 2;
		float head = Math.min(192, Ui.height() * 0.24F);
		float y = Ui.height() * 0.2F + (1F - shown) * 40;
		Ui.avatar(centerX - head / 2, y, head);
		Ui.centered(Ui.Type.TITLE, Ui.username(), centerX, y + head + 36, Ui.alpha(0xFFFFFF, shown));

		float below = y + head + 84;
		if (this.stage == Stage.WELCOME) {
			Ui.spinner(centerX - 52, below + 16, 24, Util.getMillis() - this.stageAt, 1F);
			Ui.text(Ui.Type.SUBTITLE, BananaOs.text("welcome"), centerX - 28, below + 16, Ui.WHITE);
			return;
		}
		float glow = this.button("get_started", BananaOs.text("get_started"), centerX - 70, below, 140, 34, () -> this.go(Stage.WELCOME));
		Ui.round(centerX - 70, below, 140, 34, 4, Ui.alpha(0xFFFFFF, (0.2F + 0.14F * glow) * shown));
		Ui.stroke(centerX - 70, below, 140, 34, 4, Ui.alpha(0xFFFFFF, 0.35F * shown));
		Ui.centered(Ui.Type.BODY, BananaOs.text("get_started"), centerX, below + 17, Ui.alpha(0xFFFFFF, shown));
	}

	private void drawCorner() {
		float x = Ui.width() - 60;
		float y = Ui.height() - 60;
		Ui.symbol("wifi", x - 88 + 12, y + 12, 20, Ui.WHITE);
		this.symbolButton("accessibility", BananaOs.text("app.accessibility"), "access", x - 44, y, 44, 44, 20,
			() -> this.minecraft.gui.setScreen(new AccessibilityOptionsScreen(this, this.minecraft.options)));
		this.symbolButton("power", BananaOs.text("shut_down"), "power", x, y, 44, 44, 20, this.minecraft::stop);
	}

	@Override
	protected boolean onKey(KeyEvent event) {
		if (event.isEscape()) {
			if (this.stage == Stage.SIGN_IN) {
				this.go(Stage.CLOCK);
			}
		} else if (this.stage == Stage.CLOCK) {
			this.go(Stage.SIGN_IN);
		} else if (this.stage == Stage.SIGN_IN && event.isConfirmation()) {
			this.go(Stage.WELCOME);
		}
		return true;
	}
}

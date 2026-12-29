package com.bananaos.test;

import com.bananaos.screen.BootScreen;
import com.bananaos.screen.DesktopScreen;
import com.bananaos.screen.LockScreen;
import com.bananaos.screen.PcScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.sounds.SoundSource;
import com.mojang.blaze3d.platform.InputConstants;

/** Boots the game, clicks through every menu icon except Discord (it would open a browser) and takes screenshots. */
@SuppressWarnings("UnstableApiUsage")
public class MenuTest implements FabricClientGameTest {
	private final List<String> problems = new ArrayList<>();
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("BANANA_TEST") instanceof String only && !only.equals("menu")) {
			context.waitForScreen(BootScreen.class);
			context.runOnClient(HudTest::rawTitle);
			return;
		}
		context.runOnClient(mc -> {
			mc.getWindow().setWindowed(1920, 1080);
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		context.waitForScreen(BootScreen.class);
		context.waitTicks(45);
		context.takeScreenshot("1-boot");
		context.waitForScreen(LockScreen.class);
		context.waitTicks(45);
		context.takeScreenshot("2-lock");
		this.click(context, "unlock");
		context.waitTicks(15);
		context.takeScreenshot("2-sign-in");
		this.click(context, "get_started");
		context.waitTicks(8);
		context.takeScreenshot("2-welcome");
		context.waitForScreen(DesktopScreen.class);
		context.waitTicks(20);
		context.takeScreenshot("3-desktop");
		if (System.getenv("BANANA_TEST_FROM_WORLD") == null) {
			this.menus(context);
		}
		this.playWorld(context);

		// The boot screen must actually play the startup sound.
		AtomicBoolean played = new AtomicBoolean();
		context.runOnClient(mc -> mc.getSoundManager().addListener((sound, events, range) -> {
			if (sound.getIdentifier().toString().equals("bananaos:startup")) {
				played.set(true);
			}
		}));
		context.setScreen(BootScreen::new);
		context.waitFor(mc -> played.get());

		// Asking for the title screen again must go straight to the desktop, without a second boot.
		context.setScreen(TitleScreen::new);
		context.waitForScreen(DesktopScreen.class);

		// Smallest layout Minecraft allows.
		context.runOnClient(mc -> {
			mc.getWindow().setWindowed(640, 480);
			mc.resizeGui();
		});
		context.waitTicks(5);
		this.click(context, "task.start");
		context.waitTicks(10);
		context.takeScreenshot("10-small");

		if (!this.problems.isEmpty()) {
			throw new AssertionError(String.join("; ", this.problems));
		}
		System.out.println("MENUTEST all passed");
		// The test tool insists on ending at the vanilla title screen, which the mod never lets through setScreen.
		context.runOnClient(mc -> setRawScreen(mc));
	}

	private void menus(ClientGameTestContext context) {
		this.click(context, "task.start");
		context.waitTicks(10);
		context.takeScreenshot("4-start");
		this.click(context, "power");
		context.waitTicks(5);
		context.takeScreenshot("4-start-power");
		this.click(context, "power");
		context.getInput().typeChars("cred");
		context.waitTicks(3);
		context.takeScreenshot("5-search");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		this.back(context, CreditsAndAttributionScreen.class, "9-credits");

		this.open(context, "task.singleplayer", SelectWorldScreen.class, "7-singleplayer");
		this.open(context, "task.multiplayer", SafetyScreen.class, "8-multiplayer");
		this.open(context, "desktop.credits", CreditsAndAttributionScreen.class, null);
		for (var app : Map.of("video", VideoSettingsScreen.class, "sound", SoundOptionsScreen.class, "controls", ControlsScreen.class, "packs", PackSelectionScreen.class,
			"skin", SkinCustomizationScreen.class, "language", LanguageSelectScreen.class, "accessibility", AccessibilityOptionsScreen.class).entrySet()) {
			this.click(context, "task.start");
			this.open(context, "pinned." + app.getKey(), app.getValue(), "app-" + app.getKey());
		}
		if (FabricLoader.getInstance().isModLoaded("modmenu")) {
			this.click(context, "task.mods");
			this.back(context, "ModsScreen", "11-mods");
		}
		this.flyouts(context);
		this.settingsWindow(context);
	}

	/**
	 * The test tool postpones closing a world until after vanilla has opened the title screen, which leaves the saving
	 * message on top. Its own world helper opens the title screen again afterwards, so do the same here.
	 */
	private void waitForDesktop(ClientGameTestContext context) {
		// The game forgets the world before it has finished saving, so wait for the end of that too.
		context.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null && !leaving(mc), 2400);
		context.waitTicks(5);
		context.setScreen(TitleScreen::new);
		context.waitForScreen(DesktopScreen.class);
	}

	/** Makes a world, leaves it, and expects the desktop without another boot, with the world under Recent. */
	private void playWorld(ClientGameTestContext context) {
		this.click(context, "task.singleplayer");
		context.waitFor(mc -> mc.gui.screen() != null && mc.gui.screen().getClass().getSimpleName().equals("CreateWorldScreen"));
		context.clickScreenButton("selectWorld.create");
		context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null, 2400);
		context.waitTicks(20);
		context.setScreen(() -> new PauseScreen(true));
		context.clickScreenButton("menu.returnToMenu");
		this.waitForDesktop(context);
		System.out.println("MENUTEST left world to desktop");
		this.click(context, "task.start");
		context.waitTicks(30);
		context.takeScreenshot("12-recent");
		context.getInput().typeChars("new w");
		context.waitTicks(3);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null, 2400);
		System.out.println("MENUTEST opened recent world");
		context.waitTicks(20);
		context.setScreen(() -> new PauseScreen(true));
		context.clickScreenButton("menu.returnToMenu");
		this.waitForDesktop(context);
	}

	private void open(ClientGameTestContext context, String id, Class<? extends Screen> screen, String shot) {
		this.click(context, id);
		this.back(context, screen, shot);
	}

	/** Checks which screen opened, then closes it and expects to land back on the desktop. */
	private void back(ClientGameTestContext context, Class<? extends Screen> screen, String shot) {
		this.back(context, screen.getSimpleName(), shot);
	}

	private void back(ClientGameTestContext context, String screen, String shot) {
		try {
			context.waitFor(mc -> !(mc.gui.screen() instanceof DesktopScreen), 60);
			context.waitTicks(10);
		} catch (AssertionError e) {
			this.problems.add(screen + " did not open");
			return;
		}
		String opened = context.computeOnClient(mc -> mc.gui.screen() == null ? "nothing" : mc.gui.screen().getClass().getSimpleName());
		System.out.println("MENUTEST expected " + screen + ", opened " + opened);
		// With no saved worlds vanilla goes straight from the world list to world creation.
		boolean otherName = screen.equals("SelectWorldScreen") && opened.equals("CreateWorldScreen");
		otherName |= screen.equals("VideoSettingsScreen") && FabricLoader.getInstance().isModLoaded("sodium");
		if (!opened.equals(screen) && !otherName) {
			this.problems.add("expected " + screen + " but got " + opened);
		}
		if (shot != null) {
			context.takeScreenshot(shot);
		}
		context.runOnClient(mc -> mc.gui.screen().onClose());
		context.waitTicks(10);
		String after = context.computeOnClient(mc -> mc.gui.screen() == null ? "nothing" : mc.gui.screen().getClass().getSimpleName());
		System.out.println("MENUTEST closed to " + after);
		if (!after.equals("DesktopScreen")) {
			this.problems.add("closing " + opened + " led to " + after);
			context.setScreen(() -> new DesktopScreen());
		}
	}

	private void flyouts(ClientGameTestContext context) {
		this.click(context, "quick");
		context.waitTicks(10);
		context.takeScreenshot("13-quick");
		boolean subtitles = context.computeOnClient(mc -> mc.options.showSubtitles().get());
		this.click(context, "quick.subtitles");
		this.check(subtitles != context.computeOnClient(mc -> mc.options.showSubtitles().get()), "subtitles button did nothing");
		// Clicking the middle of a slider sets it to half.
		this.click(context, "quick.volume");
		double volume = context.computeOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).get());
		this.check(Math.abs(volume - 0.5) < 0.02, "volume slider gave " + volume);
		this.click(context, "clock");
		context.waitTicks(10);
		context.takeScreenshot("14-calendar");
		this.click(context, "month.next");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		this.check(!this.showing(context, "month.next"), "Escape did not close the calendar");

		context.getInput().setCursorPos(900, 300);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(3);
		context.takeScreenshot("15-right-click");
		this.click(context, "menu.personalize");
		context.waitTicks(10);
		this.check(this.showing(context, "card.packs"), "Personalize did not open that settings page");
	}

	private void settingsWindow(ClientGameTestContext context) {
		this.click(context, "page.video");
		context.waitTicks(10);
		context.takeScreenshot("16-settings");
		boolean vsync = context.computeOnClient(mc -> mc.options.enableVsync().get());
		this.click(context, "card.vsync");
		this.check(vsync != context.computeOnClient(mc -> mc.options.enableVsync().get()), "VSync switch did nothing");
		this.click(context, "card.vsync");

		double[] before = this.locate(context, "window.close");
		double[] title = this.locate(context, "settings.title");
		context.getInput().setCursorPos(title[0], title[1]);
		context.waitTick();
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		context.getInput().setCursorPos(title[0] + 150, title[1] + 60);
		context.waitTicks(2);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double[] after = this.locate(context, "window.close");
		this.check(Math.abs(after[0] - before[0] - 150) < 4 && Math.abs(after[1] - before[1] - 60) < 4, "dragging moved the window by " + (after[0] - before[0]) + ", " + (after[1] - before[1]));

		for (String page : List.of("controls", "multiplayer", "packs", "mods", "language", "accessibility")) {
			this.click(context, "page." + page);
			context.waitTicks(3);
			context.takeScreenshot("17-page-" + page);
		}
		// Friends may first ask to be turned on, so any screen counts; it must lead back here.
		this.click(context, "page.multiplayer");
		context.waitTicks(3);
		this.click(context, "card.friends");
		context.waitTicks(10);
		context.takeScreenshot("19-friends");
		this.check(!context.computeOnClient(mc -> mc.gui.screen() instanceof DesktopScreen), "Friends did not open");
		System.out.println("MENUTEST friends opened " + context.computeOnClient(mc -> mc.gui.screen().getClass().getSimpleName()));
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
		this.check(context.computeOnClient(mc -> mc.gui.screen() instanceof DesktopScreen), "closing Friends did not lead to the desktop");
		this.check(this.showing(context, "window.close"), "the settings window was gone after closing Friends");
		// The list itself, as shown once friends are turned on.
		context.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.friends.FriendsOverlayScreen(mc.gui.screen())));
		context.waitTicks(15);
		context.takeScreenshot("20-friends-list");
		context.runOnClient(mc -> mc.gui.screen().onClose());
		context.waitTicks(5);
		this.check(this.showing(context, "window.close"), "closing the friends list did not lead back");
		this.click(context, "page.accessibility");
		context.waitTicks(3);
		this.click(context, "window.maximize");
		context.waitTicks(3);
		context.takeScreenshot("18-maximized");
		this.click(context, "window.minimize");
		context.waitTicks(3);
		this.check(!this.showing(context, "window.close"), "minimize did not hide the window");
		this.click(context, "task.settings");
		context.waitTicks(3);
		this.open(context, "card.accessibility", AccessibilityOptionsScreen.class, null);
		this.check(this.showing(context, "window.close"), "the settings window was gone after closing a page opened from it");
		this.click(context, "window.close");
		context.waitTicks(3);
		this.check(!this.showing(context, "window.close"), "close did not close the window");

		// Tab and Enter must work without a mouse.
		context.getInput().pressKey(InputConstants.KEY_TAB);
		context.waitTick();
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		this.back(context, SelectWorldScreen.class, null);

		this.click(context, "task.start");
		this.click(context, "power");
		this.click(context, "power.lock");
		context.waitForScreen(LockScreen.class);
		context.getInput().pressKey(InputConstants.KEY_SPACE);
		context.waitTicks(3);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitForScreen(DesktopScreen.class);
	}

	private static boolean leaving(net.minecraft.client.Minecraft mc) {
		try {
			var field = net.minecraft.client.gui.Gui.class.getDeclaredField("clientLevelTeardownInProgress");
			field.setAccessible(true);
			return field.getBoolean(mc.gui);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** Puts the vanilla title screen up directly, past the mod's swap. */
	private static void setRawScreen(net.minecraft.client.Minecraft mc) {
		try {
			var field = net.minecraft.client.gui.Gui.class.getDeclaredField("screen");
			field.setAccessible(true);
			field.set(mc.gui, new TitleScreen());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private void check(boolean ok, String problem) {
		if (!ok) {
			this.problems.add(problem);
		}
	}

	private boolean showing(ClientGameTestContext context, String id) {
		return context.computeOnClient(mc -> mc.gui.screen() instanceof PcScreen pc && pc.locate(id) != null);
	}

	private double[] locate(ClientGameTestContext context, String id) {
		// Texture reloads cover the screen for a moment, as in the normal game.
		context.waitFor(mc -> mc.gui.overlay() == null, 1200);
		context.waitTick();
		double[] pos = context.computeOnClient(mc -> mc.gui.screen() instanceof PcScreen pc ? pc.locate(id) : null);
		if (pos == null) {
			throw new AssertionError("nothing called " + id + " on screen; problems so far: " + this.problems);
		}
		return pos;
	}

	private void click(ClientGameTestContext context, String id) {
		double[] pos = this.locate(context, id);
		context.getInput().setCursorPos(pos[0], pos[1]);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
	}
}

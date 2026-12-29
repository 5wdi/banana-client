package com.bananaos.test;

import com.bananaos.client.CatLife;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.client.Module;
import com.bananaos.client.Modules;
import com.bananaos.screen.BananaClientScreen;
import com.bananaos.screen.DesktopScreen;
import com.bananaos.screen.HudEditorScreen;
import com.bananaos.screen.PcScreen;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.util.Util;

/**
 * Plays with the HUD, the hands, the zoom and the mod menu in a new world and takes screenshots. Set the environment
 * variable BANANA_TEST to "hud" to run only this, or to "menu" to leave it out.
 */
@SuppressWarnings("UnstableApiUsage")
public class HudTest implements FabricClientGameTest {
	private static final String HOTBAR = "mc_hotbar";
	private static final String SIDEBAR = "mc_sidebar";

	private final List<String> problems = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if ("menu".equals(System.getenv("BANANA_TEST"))) {
			return;
		}
		this.enterWorld(context);

		Map<String, float[]> places = new HashMap<>(ClientSettings.PLACES);
		Map<String, Float> sizes = new HashMap<>(ClientSettings.SIZES);
		Map<Module, Boolean> on = new HashMap<>();
		Map<Module, Integer> keys = new HashMap<>();
		Module.Tab tab = ClientSettings.tab;
		boolean snap = ClientSettings.snap;
		context.runOnClient(mc -> {
			for (Module module : Modules.ALL) {
				on.put(module, module.isOn());
				keys.put(module, module.key);
				module.set(false);
			}
			ClientSettings.PLACES.clear();
			ClientSettings.SIZES.clear();
		});

		this.part("vanilla HUD", () -> this.vanilla(context));
		this.part("editor", () -> this.editor(context));
		this.part("Banana Hotbar", () -> this.hotbar(context));
		this.part("hands", () -> this.hands(context));
		this.part("zoom", () -> this.zoom(context));
		this.part("menu", () -> this.menu(context));

		context.runOnClient(mc -> {
			on.forEach(Module::set);
			keys.forEach((module, key) -> module.key = key);
			ClientSettings.PLACES.clear();
			ClientSettings.PLACES.putAll(places);
			ClientSettings.SIZES.clear();
			ClientSettings.SIZES.putAll(sizes);
			ClientSettings.tab = tab;
			ClientSettings.snap = snap;
			ClientSettings.save();
			ClientSettings.flush();
		});
		this.leaveWorld(context);
		if (!this.problems.isEmpty()) {
			throw new AssertionError(String.join("; ", this.problems));
		}
		System.out.println("HUDTEST all passed");
	}

	/** One part going wrong doesn't stop the others. */
	private void part(String name, Runnable run) {
		System.out.println("HUDTEST " + name);
		try {
			run.run();
		} catch (AssertionError | RuntimeException e) {
			this.problems.add(name + ": " + e);
		}
	}

	// --- the parts ---

	private void vanilla(ClientGameTestContext context) {
		this.close(context);
		this.settle(context, 300);
		context.takeScreenshot("hud-1-vanilla");
		context.runOnClient(mc -> {
			ClientSettings.PLACES.put(HOTBAR, new float[] {0.1F, 0.6F});
			ClientSettings.SIZES.put(HOTBAR, 1.5F);
			ClientSettings.PLACES.put(SIDEBAR, new float[] {0F, 0.2F});
			ClientSettings.SIZES.put(SIDEBAR, 1.4F);
		});
		this.settle(context, 300);
		context.takeScreenshot("hud-2-moved");
		// Only bigger must keep it at its own edge of the screen.
		context.runOnClient(mc -> ClientSettings.PLACES.clear());
		this.settle(context, 300);
		context.takeScreenshot("hud-3-only-bigger");
		context.runOnClient(mc -> ClientSettings.SIZES.clear());
	}

	private void editor(ClientGameTestContext context) {
		context.runOnClient(mc -> ClientSettings.snap = false);
		context.setScreen(HudEditorScreen::new);
		this.settle(context, 500);
		context.takeScreenshot("hud-4-editor");

		String part = "hud." + HOTBAR;
		this.drag(context, part, -300, -260);
		float[] place = context.computeOnClient(mc -> ClientSettings.PLACES.get(HOTBAR));
		this.check(place != null && place[0] < 0.45F && place[1] < 0.95F, "dragging the hotbar gave " + (place == null ? "no place" : place[0] + ", " + place[1]));
		this.settle(context, 700);

		this.hover(context, part);
		context.getInput().scroll(1);
		context.waitTicks(2);
		context.getInput().scroll(1);
		context.waitTicks(2);
		float scrolled = context.computeOnClient(mc -> ClientSettings.size(HOTBAR));
		this.check(scrolled > 1.01F, "scrolling over the hotbar left its size at " + scrolled);
		this.settle(context, 700);
		context.takeScreenshot("hud-5-editor-moved");

		this.hover(context, part);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(2);
		this.check(context.computeOnClient(mc -> !ClientSettings.PLACES.containsKey(HOTBAR) && !ClientSettings.SIZES.containsKey(HOTBAR)), "right click did not reset the hotbar");
		this.settle(context, 700);

		// The handle is only there while the mouse is on its part.
		this.hover(context, part);
		context.waitTicks(3);
		double[] handle = this.locate(context, "size." + HOTBAR);
		double[] middle = this.locate(context, part);
		context.getInput().setCursorPos(handle[0], handle[1]);
		context.waitTicks(2);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		double outX = Math.signum(handle[0] - middle[0]);
		double outY = Math.signum(handle[1] - middle[1]);
		for (int i = 1; i <= 4; i++) {
			context.getInput().setCursorPos(handle[0] + outX * 30 * i, handle[1] + outY * 8 * i);
			context.waitTicks(2);
		}
		context.takeScreenshot("hud-6-editor-resizing");
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		float pulled = context.computeOnClient(mc -> ClientSettings.size(HOTBAR));
		this.check(pulled > 1.01F, "pulling the corner of the hotbar left its size at " + pulled);

		// A part behind the bar with the choices must still be in reach.
		context.runOnClient(mc -> {
			ClientSettings.SIZES.clear();
			ClientSettings.PLACES.put(HOTBAR, new float[] {0.5F, 0.66F});
		});
		this.settle(context, 900);
		this.hover(context, part);
		context.getInput().scroll(1);
		context.waitTicks(2);
		float behind = context.computeOnClient(mc -> ClientSettings.size(HOTBAR));
		this.check(behind > 1.01F, "a hotbar behind the bar can not be reached");
		this.settle(context, 300);
		context.takeScreenshot("hud-6b-editor-bar-away");

		context.runOnClient(mc -> {
			ClientSettings.PLACES.clear();
			ClientSettings.SIZES.clear();
		});
		this.close(context);
	}

	private void hotbar(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			Modules.BANANA_HOTBAR.set(true);
			mc.player.getInventory().setSelectedSlot(0);
		});
		this.settle(context, 700);
		context.takeScreenshot("hud-7-banana-hotbar");
		context.runOnClient(mc -> ClientSettings.PLACES.put(Modules.BANANA_HOTBAR.id, new float[] {0F, 1F}));
		this.settle(context, 900);
		context.takeScreenshot("hud-7b-banana-hotbar-at-the-edge");
		context.runOnClient(mc -> ClientSettings.PLACES.remove(Modules.BANANA_HOTBAR.id));
		this.settle(context, 900);
		context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(6));
		context.waitTicks(1);
		context.takeScreenshot("hud-8-banana-hotbar-moving");
		this.settle(context, 700);
		this.commands(context, "item replace entity @a hotbar.0 with golden_apple 12", "item replace entity @a hotbar.4 with diamond_sword");
		context.waitFor(mc -> mc.player.getInventory().getItem(0).getCount() == 12);
		context.takeScreenshot("hud-9-banana-hotbar-swapping");
		this.settle(context, 700);

		var color = Modules.BANANA_HOTBAR.options.get(0);
		float before = color.get();
		for (int i = 0; i < color.choices.length; i++) {
			int each = i;
			context.runOnClient(mc -> color.set(each));
			context.waitTicks(3);
			context.takeScreenshot("hud-10-color-" + color.choices[i].getString().toLowerCase(java.util.Locale.ROOT));
		}
		context.runOnClient(mc -> {
			color.set(before);
			mc.player.getInventory().setSelectedSlot(0);
			Modules.BANANA_HOTBAR.set(false);
		});
	}

	private void hands(ClientGameTestContext context) {
		this.commands(context, "item replace entity @a hotbar.0 with totem_of_undying", "item replace entity @a weapon.offhand with totem_of_undying");
		context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		this.settle(context, 1500);
		context.takeScreenshot("hud-11-hands");
		context.runOnClient(mc -> Modules.HAND_VIEW.set(true));
		this.settle(context, 300);
		context.takeScreenshot("hud-12-hand-fov");
		context.runOnClient(mc -> {
			Modules.HAND_VIEW.set(false);
			Modules.BANANAS.set(true);
			CatLife.tick();
		});
		this.settle(context, 1500);
		this.check(context.computeOnClient(mc -> CatLife.pickUp() && CatLife.isHeld()), "the cat could not be picked up");
		this.settle(context, 250);
		context.takeScreenshot("hud-13-cat-coming");
		this.settle(context, 1300);
		context.takeScreenshot("hud-14-cat-held");
		context.runOnClient(mc -> CatLife.pickUp());
		this.settle(context, 1500);
		this.check(!context.computeOnClient(mc -> CatLife.isHeld()), "the cat was not put back");
		context.takeScreenshot("hud-15-cat-back");
		context.runOnClient(mc -> Modules.BANANAS.set(false));
	}

	private void zoom(ClientGameTestContext context) {
		this.close(context);
		context.runOnClient(mc -> {
			Modules.ZOOM.key = InputConstants.KEY_C;
			Modules.ZOOM.set(true);
		});
		this.settle(context, 300);
		float normal = context.computeOnClient(HudTest::fov);
		int slot = context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		context.getInput().holdKey(InputConstants.KEY_C);
		this.settle(context, 800);
		float zoomed = context.computeOnClient(HudTest::fov);
		context.takeScreenshot("hud-16-zoom");
		this.check(zoomed < normal / 2, "zooming changed the field of view from " + normal + " to " + zoomed);
		context.getInput().scroll(1);
		this.settle(context, 800);
		float closer = context.computeOnClient(HudTest::fov);
		this.check(closer < zoomed - 0.5F, "scrolling changed the zoom from " + zoomed + " to " + closer);
		this.check(slot == context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot()), "scrolling while zooming changed the hotbar slot");
		context.getInput().releaseKey(InputConstants.KEY_C);
		this.settle(context, 1000);
		float after = context.computeOnClient(HudTest::fov);
		this.check(Math.abs(after - normal) < 0.5F, "after zooming the field of view was " + after + " instead of " + normal);
		context.runOnClient(mc -> Modules.ZOOM.set(false));
	}

	private void menu(ClientGameTestContext context) {
		context.runOnClient(mc -> ClientSettings.tab = Module.Tab.UI);
		context.setScreen(BananaClientScreen::new);
		this.settle(context, 900);
		context.takeScreenshot("hud-17-menu");
		this.click(context, "client.search");
		context.getInput().typeChars("zoom");
		this.settle(context, 600);
		context.takeScreenshot("hud-18-search");
		this.check(this.showing(context, "client.module.zoom"), "searching for zoom did not find it");
		this.check(!this.showing(context, "client.module.fps"), "searching for zoom still showed FPS");
		this.close(context);

		// A page of its own for the new looks.
		context.setScreen(BananaClientScreen::new);
		this.settle(context, 600);
		this.click(context, "client.tab.VISUALS");
		this.settle(context, 700);
		this.rightClick(context, "client.module.hand_view");
		this.settle(context, 500);
		context.takeScreenshot("hud-19-settings");
		this.close(context);

		context.setScreen(BananaClientScreen::new);
		this.settle(context, 600);
		this.click(context, "client.tab.UI");
		this.settle(context, 700);
		this.rightClick(context, "client.module.fps");
		this.settle(context, 400);
		this.click(context, "client.settings.key");
		context.waitTicks(3);
		context.takeScreenshot("hud-20-asking-key");
		context.getInput().pressKey(InputConstants.KEY_J);
		context.waitTicks(3);
		Module fps = Modules.ALL.stream().filter(module -> module.id.equals("fps")).findFirst().orElseThrow();
		this.check(fps.key == InputConstants.KEY_J, "the key of FPS is " + fps.key);
		this.check(!fps.isOn(), "setting the key also turned FPS on");
		context.takeScreenshot("hud-21-key-set");
		this.close(context);
		context.getInput().pressKey(InputConstants.KEY_J);
		context.waitTicks(3);
		this.check(fps.isOn(), "its key did not turn FPS on");
		this.settle(context, 400);
		context.takeScreenshot("hud-22-key-pressed");
		context.getInput().pressKey(InputConstants.KEY_J);
		context.waitTicks(3);
		this.check(!fps.isOn(), "its key did not turn FPS off again");
	}

	// --- getting in and out ---

	private void enterWorld(ClientGameTestContext context) {
		context.waitFor(mc -> Compat.screen() != null, 2400);
		context.runOnClient(mc -> {
			mc.getWindow().setWindowed(1920, 1080);
			mc.options.guiScale().set(3);
			resize(mc);
		});
		context.setScreen(() -> new DesktopScreen());
		context.waitTicks(10);
		this.click(context, "task.singleplayer");
		// With worlds from before the list comes first.
		context.waitFor(mc -> named("SelectWorldScreen") || named("CreateWorldScreen"), 1200);
		if (context.computeOnClient(mc -> named("SelectWorldScreen"))) {
			context.clickScreenButton("selectWorld.create");
			context.waitFor(mc -> named("CreateWorldScreen"), 1200);
		}
		context.clickScreenButton("selectWorld.create");
		context.waitFor(mc -> mc.level != null && mc.player != null && Compat.screen() == null, 2400);
		context.waitTicks(20);
		this.commands(context, "time set noon", "gamemode survival @a", "difficulty peaceful", "clear @a",
			"item replace entity @a hotbar.0 with diamond_sword", "item replace entity @a hotbar.1 with ender_pearl 16", "item replace entity @a hotbar.2 with cobblestone 64",
			"item replace entity @a hotbar.4 with golden_apple 12", "item replace entity @a hotbar.6 with iron_pickaxe[damage=120]", "item replace entity @a weapon.offhand with shield",
			"item replace entity @a armor.chest with iron_chestplate", "effect give @a speed 600 1",
			"scoreboard objectives add shore dummy \"SHORESMP\"", "scoreboard objectives setdisplay sidebar shore",
			"scoreboard players set Kills shore 306", "scoreboard players set Deaths shore 3501", "scoreboard players set Online shore 444");
		context.waitFor(mc -> !mc.player.getOffhandItem().isEmpty(), 200);
		this.settle(context, 500);
	}

	private void leaveWorld(ClientGameTestContext context) {
		context.setScreen(() -> new PauseScreen(true));
		context.clickScreenButton("menu.returnToMenu");
		// The game forgets the world before it has finished saving, so wait for the end of that too.
		context.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null && !leaving(mc), 2400);
		context.waitTicks(5);
		// The test tool insists on ending at the vanilla title screen, which the mod never lets through setScreen.
		context.runOnClient(HudTest::rawTitle);
	}

	private static boolean named(String screen) {
		return Compat.screen() != null && Compat.screen().getClass().getSimpleName().equals(screen);
	}

	/** Runs them on the server together, so what they change arrives together. */
	private void commands(ClientGameTestContext context, String... commands) {
		context.runOnClient(mc -> {
			var server = mc.getSingleplayerServer();
			server.execute(() -> {
				for (String command : commands) {
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
				}
			});
		});
		context.waitTicks(2);
	}

	// --- mouse and waiting ---

	/** Everything moves by the clock and not by ticks. */
	private void settle(ClientGameTestContext context, long millis) {
		long until = Util.getMillis() + millis;
		context.waitFor(mc -> Util.getMillis() >= until, 2400);
		context.waitTick();
	}

	private void close(ClientGameTestContext context) {
		context.runOnClient(mc -> Compat.open(null));
		context.waitTicks(3);
	}

	private void check(boolean ok, String problem) {
		if (!ok) {
			this.problems.add(problem);
			System.out.println("HUDTEST problem: " + problem);
		}
	}

	private boolean showing(ClientGameTestContext context, String id) {
		return context.computeOnClient(mc -> Compat.screen() instanceof PcScreen pc && pc.locate(id) != null);
	}

	private double[] locate(ClientGameTestContext context, String id) {
		context.waitTick();
		double[] pos = context.computeOnClient(mc -> Compat.screen() instanceof PcScreen pc ? pc.locate(id) : null);
		if (pos == null) {
			throw new AssertionError("nothing called " + id + " on screen");
		}
		return pos;
	}

	private double[] hover(ClientGameTestContext context, String id) {
		double[] pos = this.locate(context, id);
		context.getInput().setCursorPos(pos[0], pos[1]);
		context.waitTicks(2);
		return pos;
	}

	private void click(ClientGameTestContext context, String id) {
		this.hover(context, id);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	private void rightClick(ClientGameTestContext context, String id) {
		this.hover(context, id);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(2);
	}

	/** A few steps, as the first bit of a movement may not count yet. */
	private void drag(ClientGameTestContext context, String id, double x, double y) {
		double[] from = this.hover(context, id);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		for (int i = 1; i <= 5; i++) {
			context.getInput().setCursorPos(from[0] + x * i / 5, from[1] + y * i / 5);
			context.waitTicks(2);
		}
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	// --- different in every Minecraft version ---

	private static void resize(Minecraft mc) {
		mc.resizeGui();
	}

	private static float fov(Minecraft mc) {
		return mc.gameRenderer.mainCamera().getFov();
	}

	private static boolean leaving(Minecraft mc) {
		try {
			var field = net.minecraft.client.gui.Gui.class.getDeclaredField("clientLevelTeardownInProgress");
			field.setAccessible(true);
			return field.getBoolean(mc.gui);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	static void rawTitle(Minecraft mc) {
		try {
			var field = net.minecraft.client.gui.Gui.class.getDeclaredField("screen");
			field.setAccessible(true);
			field.set(mc.gui, new TitleScreen());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}

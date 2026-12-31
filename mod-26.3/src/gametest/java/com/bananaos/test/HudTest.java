package com.bananaos.test;

import com.bananaos.client.BananaBlur;
import com.bananaos.client.CatLife;
import com.bananaos.client.ClientSettings;
import com.bananaos.client.Compat;
import com.bananaos.client.Module;
import com.bananaos.client.Modules;
import com.bananaos.screen.BananaClientScreen;
import com.bananaos.screen.HudEditorScreen;
import com.bananaos.screen.PcScreen;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * Plays with the HUD, the hands, the zoom and the mod menu in a new world and takes screenshots. Set the environment
 * variable BANANA_TEST to "cats" to run only its newest parts.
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
			// Its welcome takes a while.
			com.bananaos.client.Settings.WELCOME.set(0);
			// Or the question about going online lies over the menu.
			ClientSettings.pick("online", "no");
		});

		if ("221".equals(System.getenv("BANANA_TEST"))) {
			this.part("2.2.1", () -> this.news(context));
			System.out.println("HUDTEST done with 2.2.1 " + this.problems);
		}
		boolean menus = "menus".equals(System.getenv("BANANA_TEST"));
		if (menus) {
			this.part("menu", () -> this.menu(context));
			this.part("new settings", () -> this.newSettings(context));
		}
		if (!menus && !"cats".equals(System.getenv("BANANA_TEST")) && !"221".equals(System.getenv("BANANA_TEST"))) {
			this.part("vanilla HUD", () -> this.vanilla(context));
			this.part("editor", () -> this.editor(context));
			this.part("Banana Hotbar", () -> this.hotbar(context));
			this.part("hands", () -> this.hands(context));
			this.part("zoom", () -> this.zoom(context));
			this.part("menu", () -> this.menu(context));
		}
		if (!menus && !"221".equals(System.getenv("BANANA_TEST"))) {
		this.part("cat on you", () -> this.catOnYou(context));
		this.part("cat in the world", () -> this.catInWorld(context));
		this.part("free look", () -> this.freeLook(context));
		this.part("chat", () -> this.chat(context));
		this.part("blur", () -> this.blur(context));
		this.part("new settings", () -> this.newSettings(context));
		}

		// Free look must not go along into another world.
		this.close(context);
		context.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			Modules.FREE_LOOK.key = InputConstants.KEY_LALT;
			Modules.FREE_LOOK_KEY.set(1);
			Modules.FREE_LOOK.set(true);
		});
		context.getInput().pressKey(InputConstants.KEY_LALT);
		context.waitTicks(3);
		this.check(com.bananaos.client.FreeLook.active(), "pressing the key once did not start free look");
		this.leaveWorld(context);
		context.waitTicks(3);
		this.check(!com.bananaos.client.FreeLook.active(), "free look stayed on after leaving the world");
		this.check(context.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson()), "the view did not go back after leaving the world");

		context.runOnClient(mc -> {
			Modules.FREE_LOOK_KEY.reset();
			com.bananaos.client.Settings.WELCOME.reset();
			ClientSettings.pick("online", "");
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
		// The test tool insists on ending at the title screen.
		context.setScreen(TitleScreen::new);
		if (!this.problems.isEmpty()) {
			System.out.println("HUDTEST problems " + this.problems);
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

	private void view(ClientGameTestContext context, CameraType type, float pitch) {
		context.runOnClient(mc -> {
			mc.options.setCameraType(type);
			mc.player.setXRot(pitch);
		});
	}

	/** Makes the cat hop somewhere it would only go by itself. */
	private static void hop(String place) {
		try {
			var hop = CatLife.class.getDeclaredMethod("hop", CatLife.Place.class, long.class);
			hop.setAccessible(true);
			hop.invoke(null, CatLife.Place.valueOf(place), Util.getMillis());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** Skips ahead to what the cat does so many seconds after it sat down. */
	private static void ahead(float seconds) {
		try {
			var at = CatLife.class.getDeclaredField("hoppedAt");
			at.setAccessible(true);
			at.setLong(null, Util.getMillis() - (long) (seconds * 1000));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static float petted() {
		try {
			var petted = CatLife.class.getDeclaredMethod("petted");
			petted.setAccessible(true);
			return (float) petted.invoke(null);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private void catOnYou(ClientGameTestContext context) {
		this.close(context);
		this.commands(context, "clear @a", "effect clear @a", "scoreboard objectives setdisplay sidebar",
			"execute at @a run fill ~-6 ~ ~-6 ~6 ~6 ~6 air", "execute at @a run fill ~-6 ~-1 ~-6 ~6 ~-1 ~6 grass_block");
		context.runOnClient(mc -> {
			Modules.CAT_LIGHTS.reset();
			Modules.JAKES_CAT.set(true);
			hop("HEAD");
		});
		this.view(context, CameraType.THIRD_PERSON_FRONT, 5F);
		this.settle(context, 1200);
		context.takeScreenshot("cat-1-jake-on-head");
		context.runOnClient(mc -> Modules.BANANAS.set(true));
		this.settle(context, 200);
		context.takeScreenshot("cat-2-bananas-on-head");
		context.getInput().pressKey(Modules.CAT_PET.key());
		this.settle(context, 700);
		this.check(context.computeOnClient(mc -> petted()) > 0.9F, "the key did not pet the cat");
		context.takeScreenshot("cat-3-petted-on-head");
		this.view(context, CameraType.THIRD_PERSON_BACK, 20F);
		this.settle(context, 1500);
		this.check(context.computeOnClient(mc -> petted()) < 0.1F, "petting never ends");
		context.runOnClient(mc -> Modules.CAT_LIGHTS.set(1));
		this.view(context, CameraType.THIRD_PERSON_FRONT, 10F);
		context.runOnClient(mc -> ahead(3F));
		context.waitTicks(4);
		context.takeScreenshot("cat-4a-sitting-with-lights");
		context.runOnClient(mc -> ahead(7.2F));
		context.waitTicks(3);
		context.takeScreenshot("cat-4-lying-with-lights");
		context.runOnClient(mc -> ahead(11F));
		context.waitTicks(3);
		context.takeScreenshot("cat-5-on-its-back");
		context.runOnClient(mc -> hop("SHOULDER"));
		this.settle(context, 1000);
		context.takeScreenshot("cat-6-on-shoulder");
		this.check(context.computeOnClient(mc -> CatLife.pickUp()), "the cat could not be picked up");
		this.settle(context, 1500);
		context.takeScreenshot("cat-7-in-arms");
		this.view(context, CameraType.FIRST_PERSON, 0F);
		this.settle(context, 300);
		context.takeScreenshot("cat-8-in-arms-yourself");
		context.runOnClient(mc -> CatLife.pet());
		this.settle(context, 600);
		context.takeScreenshot("cat-9-petted-in-arms-yourself");
		this.view(context, CameraType.THIRD_PERSON_FRONT, 5F);
		context.runOnClient(mc -> CatLife.pet());
		this.settle(context, 500);
		context.takeScreenshot("cat-10-petted-in-arms");
	}

	private void catInWorld(ClientGameTestContext context) {
		this.view(context, CameraType.FIRST_PERSON, 42F);
		context.waitTicks(3);
		context.getInput().pressKey(Modules.CAT_SIT.key());
		context.waitTicks(4);
		context.takeScreenshot("cat-11-hopping-down");
		this.settle(context, 1200);
		this.check(context.computeOnClient(mc -> CatLife.isSitting() && !CatLife.isHeld()), "the cat did not sit down");
		context.takeScreenshot("cat-12-sitting");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		this.settle(context, 500);
		this.check(context.computeOnClient(mc -> petted()) > 0.9F, "a right click did not pet the cat");
		context.takeScreenshot("cat-13-petting-it");
		for (int i = 1; i <= 3; i++) {
			int each = i;
			context.runOnClient(mc -> Modules.CAT_LIGHTS.set(each));
			this.settle(context, 1300);
			context.takeScreenshot("cat-14-lights-" + i);
		}
		// Around it, to see its side.
		double[] around = context.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
		System.out.println("HUDTEST player at " + java.util.Arrays.toString(around));
		this.commands(context, String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f 90 40", around[0] + 2, around[1], around[2] + 1.9));
		this.settle(context, 1500);
		System.out.println("HUDTEST player at " + context.computeOnClient(mc -> mc.player.position().toString()));
		context.takeScreenshot("cat-15-from-the-side");
		context.runOnClient(mc -> Modules.JAKES_CAT.set(true));
		this.commands(context, "time set midnight");
		this.settle(context, 1500);
		context.takeScreenshot("cat-16-at-night");
		this.commands(context, "time set noon", "execute at @a run fill ~-6 ~-1 ~-6 ~6 ~-1 ~6 air", "execute at @a run fill ~-6 ~-2 ~-6 ~6 ~-2 ~6 stone");
		System.out.println("HUDTEST player at " + context.computeOnClient(mc -> mc.player.position().toString()));
		this.settle(context, 2500);
		this.check(!context.computeOnClient(mc -> CatLife.isSitting()), "the cat stayed in the air without its block");
		context.runOnClient(mc -> Modules.JAKES_CAT.set(false));
		this.view(context, CameraType.FIRST_PERSON, 0F);
	}

	private void freeLook(ClientGameTestContext context) {
		this.close(context);
		context.runOnClient(mc -> {
			Modules.FREE_LOOK.key = InputConstants.KEY_LALT;
			Modules.FREE_LOOK.set(true);
		});
		// The game leaves out the first movement after a screen was closed.
		context.getInput().moveCursor(20, 0);
		context.waitTicks(3);
		context.getInput().moveCursor(20, 0);
		context.waitTicks(3);
		float before = context.computeOnClient(mc -> mc.player.getYRot());
		context.getInput().holdKey(InputConstants.KEY_LALT);
		context.waitTicks(2);
		context.getInput().moveCursor(400, 60);
		context.waitTicks(3);
		float player = context.computeOnClient(mc -> mc.player.getYRot());
		float camera = context.computeOnClient(HudTest::cameraYaw);
		context.takeScreenshot("cat-17-free-look");
		this.check(Math.abs(player - before) < 0.01F, "free look turned the player from " + before + " to " + player);
		this.check(Math.abs(Mth.wrapDegrees(camera - before)) > 10F, "free look only turned the view to " + camera + " from " + before);
		context.getInput().releaseKey(InputConstants.KEY_LALT);
		context.waitTicks(3);
		this.check(context.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson() && Math.abs(Mth.wrapDegrees(cameraYaw(mc) - mc.player.getYRot())) < 0.01F), "the view did not go back after free look");
		context.getInput().moveCursor(200, 0);
		context.waitTicks(3);
		this.check(context.computeOnClient(mc -> mc.player.getYRot()) != before, "the mouse does not turn the player anymore after free look");
		context.runOnClient(mc -> Modules.FREE_LOOK.set(false));
	}

	private void chat(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			clearChat(mc);
			say(mc, "<Friend> no tweaks yet");
			say(mc, "<Friend> no tweaks yet");
			Modules.CHAT_TWEAKS.set(true);
			for (int i = 0; i < 3; i++) {
				say(mc, "<Friend> wanna see my cat? It has a very long story that goes on and on until it needs a second line in here");
			}
			String you = mc.player.getGameProfile().name();
			say(mc, "<Friend> hey " + you + ", look!");
			say(mc, "<" + you + "> hi, I am " + you.substring(1));
		});
		context.waitTicks(1);
		context.takeScreenshot("cat-18-chat-moving");
		this.settle(context, 400);
		context.takeScreenshot("cat-19-chat");
		List<String> lines = context.computeOnClient(HudTest::chatLines);
		System.out.println("HUDTEST chat " + lines);
		this.check(lines.size() == 5, "the chat has " + lines.size() + " messages instead of 5");
		this.check(lines.size() > 2 && lines.get(2).endsWith("(x3)") && lines.get(2).startsWith("["), "repeats were not stacked");
		context.runOnClient(mc -> {
			for (int i = 0; i < 150; i++) {
				say(mc, "line " + i);
			}
		});
		this.check(context.computeOnClient(HudTest::chatLines).size() == 155, "the longer history does not work");
		context.runOnClient(mc -> {
			Modules.CHAT_TWEAKS.set(false);
			clearChat(mc);
		});
	}

	private void blur(ClientGameTestContext context) {
		this.view(context, CameraType.FIRST_PERSON, 5F);
		context.waitTicks(5);
		int frames = BananaBlur.frames();
		context.runOnClient(mc -> {
			Modules.BLUR_STRENGTH.set(80F);
			Modules.BANANA_BLUR.set(true);
		});
		this.settle(context, 400);
		context.takeScreenshot("cat-20-blur-standing-still");
		for (int i = 0; i < 6; i++) {
			context.runOnClient(mc -> mc.player.turn(60, 0));
			context.waitTicks(1);
		}
		context.takeScreenshot("cat-21-blur-turning");
		this.settle(context, 1500);
		context.takeScreenshot("cat-22-blur-over");
		this.check(BananaBlur.frames() > frames + 5, "the blur drew " + (BananaBlur.frames() - frames) + " pictures");
		context.runOnClient(mc -> {
			Modules.BLUR_STRENGTH.reset();
			Modules.BANANA_BLUR.set(false);
		});
	}

	private void newSettings(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			ClientSettings.tab = Module.Tab.COSMETICS;
			Modules.BANANAS.set(true);
		});
		context.setScreen(BananaClientScreen::new);
		this.settle(context, 1200);
		context.takeScreenshot("cat-23-cosmetics");
		this.rightClick(context, "client.module.head_cat");
		this.settle(context, 500);
		this.click(context, "client.option.pet");
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_K);
		context.waitTicks(2);
		this.check(context.computeOnClient(mc -> Modules.CAT_PET.key()) == InputConstants.KEY_K, "the key for petting could not be changed");
		context.takeScreenshot("cat-24-cat-settings");
		context.runOnClient(mc -> {
			Modules.CAT_PET.reset();
			Modules.CAT_LIGHTS.reset();
			Modules.BANANAS.set(false);
			ClientSettings.tab = Module.Tab.VISUALS;
		});
		this.close(context);
		context.setScreen(BananaClientScreen::new);
		this.settle(context, 900);
		context.takeScreenshot("cat-25-visuals");
		this.rightClick(context, "client.module.chat_tweaks");
		this.settle(context, 500);
		context.takeScreenshot("cat-26-chat-settings");
		this.close(context);
	}

	// --- getting in and out ---

	private void enterWorld(ClientGameTestContext context) {
		context.waitFor(mc -> Compat.screen() != null, 2400);
		context.runOnClient(mc -> {
			mc.getWindow().setWindowed(1920, 1080);
			mc.options.guiScale().set(3);
			resize(mc);
		});
		context.setScreen(() -> new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(new net.minecraft.client.gui.screens.TitleScreen()));
		context.waitTicks(10);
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
	}

	private static boolean named(String screen) {
		return Compat.screen() != null && Compat.screen().getClass().getSimpleName().equals(screen);
	}

	// --- 2.2.1 ---

	private static void field(Class<?> of, String name, Object value) {
		try {
			var field = of.getDeclaredField(name);
			field.setAccessible(true);
			field.set(null, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private void shot(ClientGameTestContext context, String name, long after) {
		this.settle(context, after);
		context.takeScreenshot("new-" + name);
	}

	private void news(ClientGameTestContext context) {
		this.close(context);
		String rank = ClientSettings.pick("rank");
		String pet = ClientSettings.pick("pet");
		this.commands(context, "clear @a", "effect clear @a", "scoreboard objectives setdisplay sidebar", "time set 1000", "weather clear",
			"execute at @a run fill ~-12 ~ ~-12 ~12 ~9 ~12 air", "execute at @a run fill ~-12 ~-1 ~-12 ~12 ~-1 ~12 grass_block");
		// Alone in a world Tab only shows with something in it.
		this.commands(context, "scoreboard objectives setdisplay list shore", "scoreboard players set @a shore 7");
		for (String each : new String[] {"MEMBER", "BOOSTER", "OWNER"}) {
			context.runOnClient(mc -> {
				ClientSettings.pick("rank", each);
				Modules.CAPE.set(true);
				Modules.NAME_LOGO.set(true);
			});
			this.view(context, CameraType.THIRD_PERSON_BACK, 10F);
			this.shot(context, "cape-" + each.toLowerCase(java.util.Locale.ROOT), 700);
			context.getInput().holdKey(InputConstants.KEY_TAB);
			this.shot(context, "tab-" + each.toLowerCase(java.util.Locale.ROOT), 500);
			context.getInput().releaseKey(InputConstants.KEY_TAB);
			context.waitTicks(3);
		}
		// The emote
		this.view(context, CameraType.FIRST_PERSON, 5F);
		context.runOnClient(mc -> {
			Modules.TAKE_THE_L.set(true);
			Modules.TAKE_THE_L.key = InputConstants.KEY_B;
		});
		context.getInput().pressKey(InputConstants.KEY_B);
		context.waitTicks(2);
		this.check(context.computeOnClient(mc -> mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT), "the emote did not turn the camera");
		for (int i = 0; i < 4; i++) {
			this.shot(context, "emote-" + i, 230);
		}
		this.commands(context, "item replace entity @a armor.chest with iron_chestplate", "item replace entity @a hotbar.0 with diamond_sword");
		this.shot(context, "emote-armor", 300);
		context.getInput().pressKey(InputConstants.KEY_B);
		this.settle(context, 300);
		this.check(context.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson()), "the camera stayed after the emote");
		context.runOnClient(mc -> ClientSettings.pick("rank", "BOOSTER"));
		context.getInput().pressKey(InputConstants.KEY_B);
		context.waitTicks(2);
		this.check(context.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson()), "a booster could do the emote of the owners");

		// Items and fire
		this.commands(context, "item replace entity @a hotbar.0 with diamond_sword", "item replace entity @a hotbar.1 with netherite_sword[enchantments={sharpness:5}]", "item replace entity @a weapon.offhand with totem_of_undying", "effect give @a fire_resistance 600 0 true");
		context.runOnClient(mc -> {
			mc.player.getInventory().setSelectedSlot(0);
			Modules.BANANA_SWORD.set(true);
			Modules.BANANA_TOTEM.set(true);
		});
		this.shot(context, "items", 900);
		context.runOnClient(mc -> {
			Modules.SWORD_LOOK.set(2);
			Modules.TOTEM_LOOK.set(2);
			mc.player.getInventory().setSelectedSlot(1);
		});
		this.shot(context, "items-purple", 900);
		this.commands(context, "execute at @a run setblock ~ ~ ~ fire");
		this.shot(context, "fire", 600);
		context.runOnClient(mc -> Modules.LOW_FIRE.set(true));
		this.shot(context, "fire-low", 300);
		this.commands(context, "execute at @a run setblock ~ ~ ~ water", "clear @a");
		this.settle(context, 300);
		this.commands(context, "execute at @a run fill ~-3 ~ ~-3 ~3 ~2 ~3 air");
		context.runOnClient(mc -> {
			Modules.SWORD_LOOK.set(0);
			Modules.TOTEM_LOOK.set(0);
		});

		// Everything in Visuals and PvP
		context.runOnClient(mc -> {
			ClientSettings.pick("rank", "OWNER");
			for (Module module : Modules.ALL) {
				if ((module.tab == Module.Tab.VISUALS || module.tab == Module.Tab.PVP && !(module instanceof Module.Hud)) && module != Modules.MOVIE_BARS && module != Modules.BANANA_BLUR && module != Modules.WEATHER) {
					module.set(true);
				}
			}
			Modules.JAKES_CAT.set(true);
		});
		this.view(context, CameraType.THIRD_PERSON_BACK, 15F);
		context.getInput().holdKey(InputConstants.KEY_W);
		this.settle(context, 900);
		context.getInput().pressKey(InputConstants.KEY_SPACE);
		this.shot(context, "visuals-back", 500);
		context.getInput().releaseKey(InputConstants.KEY_W);
		this.view(context, CameraType.THIRD_PERSON_FRONT, 5F);
		this.shot(context, "visuals-front", 1500);
		this.commands(context, "time set midnight", "execute at @a run summon item ~2 ~1 ~2 {Item:{id:\"nether_star\",count:1}}", "experience add @a 30 levels");
		this.view(context, CameraType.FIRST_PERSON, 0F);
		this.shot(context, "visuals-night", 2500);
		this.commands(context, "time set 1000");
		context.runOnClient(mc -> {
			for (Module module : Modules.ALL) {
				if (module.tab == Module.Tab.VISUALS || module.tab == Module.Tab.PVP) {
					module.set(false);
				}
			}
		});
		this.view(context, CameraType.THIRD_PERSON_FRONT, 5F);
		this.shot(context, "cat", 1500);

		// Pets
		for (String each : new String[] {"squid", "glow_squid"}) {
			context.runOnClient(mc -> {
				com.bananaos.client.Pets.pick(com.bananaos.client.Pets.find(each));
				com.bananaos.client.Pets.size(1F);
			});
			this.shot(context, "pet-" + each, 2500);
		}
		context.runOnClient(mc -> {
			com.bananaos.client.Pets.pick(com.bananaos.client.Pets.find("cow"));
			com.bananaos.client.Pets.size(4F);
		});
		this.shot(context, "pet-big", 2500);
		context.runOnClient(mc -> {
			ClientSettings.pick("pet", pet);
			Modules.JAKES_CAT.set(false);
			// Every part of the UI at once
			Modules.HUDS.forEach(hud -> hud.set(true));
		});
		this.view(context, CameraType.FIRST_PERSON, 5F);
		this.commands(context, "item replace entity @a hotbar.0 with bow", "item replace entity @a inventory.3 with arrow 40", "item replace entity @a weapon.offhand with shield", "item replace entity @a armor.chest with iron_chestplate[damage=200]");
		this.shot(context, "hud", 1500);
		context.runOnClient(mc -> Modules.HUDS.forEach(hud -> hud.set(false)));

		// The menu: its first time, then all pages
		context.runOnClient(mc -> {
			ClientSettings.pick("welcomed", "");
			ClientSettings.pick("online", "no");
			com.bananaos.client.Settings.WELCOME.set(3);
			ClientSettings.windowW = 900;
			ClientSettings.windowH = 590;
			ClientSettings.windowX = 0;
			ClientSettings.windowY = 0;
			ClientSettings.tab = Module.Tab.UI;
		});
		context.setScreen(BananaClientScreen::new);
		for (int i = 0; i < 12; i++) {
			this.shot(context, "opening-" + (i < 10 ? "0" : "") + i, 200);
		}
		this.settle(context, 1500);
		context.runOnClient(mc -> com.bananaos.client.Settings.WELCOME.set(0));
		for (Module.Tab each : Module.Tab.values()) {
			this.click(context, "client.tab." + each.name());
			this.shot(context, "page-" + each.name().toLowerCase(java.util.Locale.ROOT), 700);
		}
		context.runOnClient(mc -> {
			field(com.bananaos.client.Online.class, "state", com.bananaos.client.Online.State.ON);
			field(com.bananaos.client.LiveChat.class, "joined", true);
			field(com.bananaos.client.LiveChat.class, "count", 4);
			field(com.bananaos.client.Online.class, "code", "ABCD2345");
			field(com.bananaos.client.Online.class, "codeUntil", System.currentTimeMillis() + 500_000);
			ClientSettings.pick("live_chat", "yes");
			try {
				var add = com.bananaos.client.LiveChat.class.getDeclaredMethod("add", com.bananaos.client.LiveChat.Message.class);
				add.setAccessible(true);
				String[][] said = {{"5wdi", "OWNER", "Welcome to the new Live Chat!"}, {"5wdi", "OWNER", "You can talk to everyone with Banana Client here, no matter where they play. This is a longer message so it has to be broken into some lines on the page."},
					{"Jake", "STAFF", "hi all"}, {"Booster_1", "BOOSTER", "love the purple cape"}, {"Tester", "TESTER", "same"}, {"Player123", "MEMBER", "how do I get the gold one?"}, {"Jake", "STAFF", "that one is only for staff :)"}, {"Player123", "MEMBER", "ok"}};
				for (int i = 0; i < said.length; i++) {
					add.invoke(null, new com.bananaos.client.LiveChat.Message(i, java.util.UUID.nameUUIDFromBytes(said[i][0].getBytes()), said[i][0], com.bananaos.client.Rank.byName(said[i][1]), said[i][2], System.currentTimeMillis() - 60_000L * (said.length - i)));
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		this.click(context, "client.tab.CHAT");
		this.shot(context, "chat", 700);
		this.click(context, "client.chat.7");
		this.click(context, "client.chat.text");
		context.getInput().typeChars("hello every");
		this.shot(context, "chat-picked", 500);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		this.click(context, "client.tab.FRIENDS");
		this.shot(context, "friends", 700);
		context.runOnClient(mc -> field(com.bananaos.client.Online.class, "state", com.bananaos.client.Online.State.OFF));

		// Never off the screen, and any size
		for (float[] place : new float[][] {{5000, 5000}, {-5000, -5000}}) {
			this.close(context);
			context.runOnClient(mc -> {
				ClientSettings.windowX = place[0];
				ClientSettings.windowY = place[1];
			});
			context.setScreen(BananaClientScreen::new);
			this.shot(context, place[0] > 0 ? "corner-far" : "corner-near", 900);
		}
		this.close(context);
		context.runOnClient(mc -> {
			ClientSettings.windowX = 0;
			ClientSettings.windowY = 0;
			ClientSettings.windowW = 700;
			ClientSettings.windowH = 480;
			ClientSettings.tab = Module.Tab.VISUALS;
		});
		context.setScreen(BananaClientScreen::new);
		this.shot(context, "small", 900);
		this.close(context);
		context.runOnClient(mc -> {
			BananaClientScreen.resetWindow();
			com.bananaos.client.Settings.WELCOME.reset();
			ClientSettings.pick("live_chat", "");
			ClientSettings.pick("online", "");
			ClientSettings.pick("rank", rank);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
		});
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

	private static float cameraYaw(Minecraft mc) {
		return mc.gameRenderer.mainCamera().yRot();
	}

	private static void say(Minecraft mc, String text) {
		mc.gui.hud.getChat().addClientSystemMessage(Component.literal(text));
	}

	private static void clearChat(Minecraft mc) {
		mc.gui.hud.getChat().clearMessages(false);
	}

	/** Newest first. */
	private static List<String> chatLines(Minecraft mc) {
		try {
			var field = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
			field.setAccessible(true);
			return ((List<?>) field.get(mc.gui.hud.getChat())).stream().map(message -> ((net.minecraft.client.multiplayer.chat.GuiMessage) message).content().getString()).toList();
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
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
}

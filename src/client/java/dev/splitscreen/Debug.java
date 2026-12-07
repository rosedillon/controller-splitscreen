package dev.splitscreen;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.splitscreen.mixin.HudAccessor;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Splitscreen without extra controllers: run with -Dsplitscreen.debug=true (./gradlew runSplitscreenTest).
 * It opens a test world and walks through the layouts, menus, joining and leaving, saving a screenshot
 * of each step to run/splitscreen-*.png, then quits. -Dsplitscreen.debug=stay keeps the game open.
 */
final class Debug {
	static final String MODE = System.getProperty("splitscreen.debug");
	/** Worlds extra players left behind; once collected, they're gone from here too. */
	static final java.util.List<java.lang.ref.WeakReference<ClientLevel>> GONE = new java.util.ArrayList<>();
	private static final String WORLD = "splitscreen-test";
	private static boolean inWorld;
	private static int ticks, releaseAt = -1, releaseButton;
	private static Pad pad;

	private Debug() {}

	static void tick() {
		Minecraft mc = Minecraft.getInstance();
		var screen = mc.gui.screen();
		if (!inWorld) {
			if (screen instanceof AccessibilityOnboardingScreen) mc.gui.setScreen(new TitleScreen());
			else if (screen instanceof TitleScreen) {
				Split.setP1Local("Guest"); // player 1 hosts as a local profile, not the account
				if (mc.getLevelSource().levelExists(WORLD)) mc.createWorldOpenFlows().openWorld(WORLD, () -> {});
				else CreateWorldScreen.openFresh(mc, () -> {});
			} else if (screen instanceof CreateWorldScreen create) {
				try {
					var onCreate = CreateWorldScreen.class.getDeclaredMethod("onCreate");
					onCreate.setAccessible(true);
					onCreate.invoke(create);
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			}
			inWorld = mc.level != null && mc.player != null && screen == null;
			return;
		}
		if ("stress".equals(MODE)) {
			Stress.tick();
			return;
		}
		if (ticks == releaseAt && pad != null) pad.set(releaseButton, false);
		switch (++ticks) {
			case 20 -> Split.debugJoin(null); // player 2 gets the profile picker
			case 60 -> shot("1-profile-picker");
			case 70 -> {
				// Looks: player 2 wears a picture and the Migrator cape, player 1 (Guest) the Cherry Blossom cape.
				Profile p2 = Profile.create("Player2");
				p2.skinFrom = Profile.SKIN_FILE;
				p2.skinFile = "test-skin.png";
				p2.cape = Looks.CAPES.getFirst().hash();
				p2.save();
				Profile guest = Profile.get("Guest");
				guest.cape = Looks.CAPES.get(2).hash();
				guest.save();
				Split.connect(Split.debugPlayer(0), p2);
			}
			case 150 -> { // a virtual controller for player 2, driven by the taps below
				pad = Pad.virtual(-99);
				Split.assign(Split.debugPlayer(0), pad);
			}
			case 152 -> { // from behind, to see both players' skins and capes
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
				as(0, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			}
			case 155 -> Stress.command("title Player2 actionbar \"only player 2\"");
			case 160 -> {
				shot("2-two-players-top-bottom");
				String p1 = String.valueOf(((HudAccessor) mc.gui.hud).ss$overlayMessage());
				String[] p2 = {""};
				as(0, () -> p2[0] = String.valueOf(((HudAccessor) mc.gui.hud).ss$overlayMessage()));
				boolean ok = p2[0].contains("only player 2") && !p1.contains("only player 2");
				var server = mc.getSingleplayerServer().getPlayerList().getPlayerByName("Player2");
				Split.LOG.info("debug: render distance player 1 {} player 2 {} (server has player 2 at {})",
					mc.options.renderDistance().get(), Split.call(Split.debugPlayer(0), () -> mc.options.renderDistance().get()), server == null ? -1 : server.requestedViewDistance());
				var host = mc.getSingleplayerServer().getPlayerList().getPlayerByName("Guest");
				if (host != null && mc.getSingleplayerServer().isSingleplayerOwner(host.nameAndId())) Split.LOG.info("debug: player 1 is hosting as Guest");
				else Split.LOG.error("debug: player 1 isn't hosting as Guest (server has {})", mc.getSingleplayerServer().getPlayerList().getPlayers());
				if (ok) Split.LOG.info("debug: action bar went to player 2 only");
				else Split.LOG.error("debug: action bar went to the wrong view: player 1 {} player 2 {}", p1, p2[0]);
			}
			case 165 -> {
				mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
				tap(Pad.START); // pause menu
			}
			case 170, 174 -> tap(Pad.DOWN); // move the focus down twice
			case 185 -> {
				shot("3-pause-menu-focus");
				Split.LOG.info("debug: player 2 paused, so everyone is paused: {}", mc.isPaused());
			}
			case 190 -> {
				tap(Pad.B); // back to the game
				mc.gui.setScreen(new ControllersScreen(null));
			}
			case 195 -> tap(Pad.Y); // inventory
			case 200, 204 -> tap(Pad.RIGHT);
			case 208 -> tap(Pad.UP);
			case 215 -> shot("4-inventory-snap");
			case 220 -> tap(Pad.B);
			case 225 -> tap(Pad.LEFT); // chat, which brings up the keyboard
			case 230 -> tap(Pad.A); // q
			case 234 -> tap(Pad.RIGHT);
			case 238 -> tap(Pad.A); // w
			case 245 -> shot("5-keyboard");
			case 250 -> tap(Pad.B); // close the keyboard
			case 254 -> tap(Pad.B); // close chat
			case 260 -> tap(Pad.DOWN); // quick wheel
			case 262 -> pad.setAxis(org.lwjgl.sdl.SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX, 1F); // point right
			case 275 -> shot("6-quick-wheel");
			case 278 -> {
				pad.setAxis(org.lwjgl.sdl.SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX, 0F);
				tap(Pad.B);
			}
			case 285 -> {
				mc.gui.setScreen(null);
				Split.toggleLayout();
				as(0, () -> mc.gui.setScreen(new PlayerSettingsScreen(null, Split.current())));
			}
			case 310 -> shot("7-settings-side-by-side");
			case 315 -> {
				as(0, () -> mc.gui.setScreen(null));
				pad.unplug(); // player 2's controller dies
			}
			case 335 -> shot("8-reconnect");
			case 340 -> Split.debugJoin("Player3");
			case 450 -> shot("9-three-players-side-by-side");
			case 460 -> Split.debugJoin("Player4");
			case 570 -> shot("10-four-players");
			case 572 -> Split.swapViews();
			case 576 -> shot("10b-four-players-rotated");
			case 578 -> {
				Settings.set("viewRotation", "0");
				Split.relayout();
			}
			case 580 -> as(0, () -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE)); // player 2 quits from their pause menu
			case 610 -> {
				Split.LOG.info("debug: after player 2 left: player 1 still in world={} players={}", mc.level != null, Split.all().size());
				shot("11-player-2-left");
			}
			case 620 -> Split.toggleLayout(); // put the setting back
			case 625 -> mc.gui.setScreen(new LookScreen(null, Profile.get("Guest")));
			case 635 -> shot("12-skin-and-cape");
			case 638 -> mc.gui.setScreen(new SplitscreenScreen(null));
			case 645 -> shot("13-splitscreen-menu");
			case 648 -> mc.gui.setScreen(null);
			case 650 -> {
				Split.LOG.info("debug: done {} sounds: {} duplicates dropped, {} moved to another player", Split.debugDescribe(), Audio.dropped, Audio.moved);
				Split.setP1Local(null);
				if (!"stay".equals(MODE)) mc.stop();
			}
			default -> {}
		}
	}

	private static void tap(int button) {
		pad.set(button, true);
		releaseAt = ticks + 2;
		releaseButton = button;
	}

	private static void as(int extra, Runnable r) {
		Ctx c = Split.debugPlayer(extra);
		if (c != null) Split.run(c, r);
	}

	static void shot(String name) {
		RenderTarget target = Split.presentTarget();
		if (target == null) target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		String file = "splitscreen-" + name + ".png";
		Screenshot.takeScreenshot(target, image -> {
			try (image) {
				image.writeToFile(Path.of(file));
				Split.LOG.info("debug: wrote {}", file);
			} catch (Exception e) {
				Split.LOG.error("debug: screenshot failed", e);
			}
		});
	}
}

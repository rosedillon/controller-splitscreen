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
	private static final String WORLD = Film.ON ? "splitscreen-film" : "splitscreen-test";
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
				if (Film.ON) Film.prepare();
				else Split.setP1Local("Guest"); // player 1 hosts as a local profile, not the account
				if (mc.getLevelSource().levelExists(WORLD)) mc.createWorldOpenFlows().openWorld(WORLD, () -> {});
				else CreateWorldScreen.openFresh(mc, () -> {});
			} else if (screen instanceof CreateWorldScreen create) {
				if (Film.ON) create.getUiState().setSeed(Film.SEED); // the same cherry grove every time the trailer's filmed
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
		if (Film.ON) {
			Film.tick();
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
			case 153 -> mc.player.connection.sendChat("chat from one");
			case 154 -> as(0, () -> mc.player.connection.sendChat("chat from two"));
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
				String chat1 = chatText(), chat2 = Split.call(Split.debugPlayer(0), Debug::chatText);
				boolean chatOk = chat1.contains("chat from one") && chat1.contains("chat from two") && chat2.contains("chat from one") && chat2.contains("chat from two");
				if (chatOk) Split.LOG.info("debug: chat reached both players");
				else Split.LOG.error("debug: chat missing: player 1 [{}] player 2 [{}]", chat1, chat2);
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
			case 650 -> { // a controller for player 3, for the inventory, crafting and riding checks
				pad = Pad.virtual(-98);
				Split.assign(Split.debugPlayer(0), pad);
				Stress.command("clear Player3");
				Stress.command("gamemode survival Player3");
				Stress.command("item replace entity Player3 inventory.4 with minecraft:dirt 10");
				Stress.command("item replace entity Player3 inventory.8 with minecraft:oak_log 8");
			}
			case 660 -> tap(Pad.Y); // inventory
			case 666 -> as(0, () -> pointAt(13)); // the dirt
			case 668 -> tap(Pad.RT); // drop one
			case 676 -> {
				int left = as0(() -> count(13));
				if (left == 9) Split.LOG.info("debug: drop one left 9 dirt");
				else Split.LOG.error("debug: drop one left {} dirt, not 9", left);
				tap(Pad.RB); // drop the rest
			}
			case 684 -> {
				int left = as0(() -> count(13));
				if (left == 0) Split.LOG.info("debug: drop stack dropped the lot");
				else Split.LOG.error("debug: drop stack left {} dirt", left);
				tap(Pad.LT); // crafting
			}
			case 690 -> {
				boolean on = as0(() -> Split.current().console != null);
				if (on) Split.LOG.info("debug: LT opened crafting");
				else Split.LOG.error("debug: LT didn't open crafting");
				as(0, () -> { if (Split.current().console != null) ((Crafting) Split.current().console).debugSelect(net.minecraft.world.item.Items.OAK_PLANKS); });
			}
			case 694 -> shot("14-crafting");
			case 696 -> tap(Pad.A); // one lot of planks
			case 720 -> {
				int planks = as0(() -> total(net.minecraft.world.item.Items.OAK_PLANKS)), logs = as0(() -> total(net.minecraft.world.item.Items.OAK_LOG));
				if (planks == 4 && logs == 7) Split.LOG.info("debug: crafted 4 planks from a log");
				else Split.LOG.error("debug: crafting left {} planks and {} logs, wanted 4 and 7", planks, logs);
				tap(Pad.Y); // craft all
			}
			case 790 -> {
				int planks = as0(() -> total(net.minecraft.world.item.Items.OAK_PLANKS)), logs = as0(() -> total(net.minecraft.world.item.Items.OAK_LOG));
				if (planks == 32 && logs == 0) Split.LOG.info("debug: craft all made 32 planks");
				else Split.LOG.error("debug: craft all left {} planks and {} logs, wanted 32 and 0", planks, logs);
				as(0, () -> { if (Split.current().console != null) ((Crafting) Split.current().console).debugSelect(net.minecraft.world.item.Items.CRAFTING_TABLE); });
			}
			case 795 -> shot("15-crafting-table-recipe");
			case 800 -> tap(Pad.B);
			case 806 -> {
				Stress.command("execute at Player3 run summon minecraft:oak_boat ~ ~ ~");
				Stress.command("ride Player3 mount @e[type=minecraft:oak_boat,limit=1,sort=nearest]");
			}
			case 820 -> {
				String bar = as0(() -> String.valueOf(((HudAccessor) mc.gui.hud).ss$overlayMessage()));
				boolean glyph = bar.chars().anyMatch(ch -> ch >= 0xE000 && ch < 0xF000);
				if (glyph && !bar.toLowerCase().contains("shift")) Split.LOG.info("debug: the boat names the controller button");
				else Split.LOG.error("debug: the boat says {}", bar);
				shot("16-boat");
			}
			case 822 -> { // the quick wheel, fully drawn
				Stress.command("ride Player3 dismount");
				tap(Pad.DOWN);
			}
			case 826 -> pad.setAxis(org.lwjgl.sdl.SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY, -1F);
			case 836 -> shot("17-quick-wheel");
			case 838 -> {
				pad.setAxis(org.lwjgl.sdl.SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY, 0F);
				tap(Pad.B);
			}
			case 840 -> as(0, () -> mc.gui.setScreen(new ProfileScreen(null, net.minecraft.network.chat.Component.literal("Player 3: who's playing?"), 2, null, Split::nameFree, n -> {}, () -> {})));
			case 841 -> shot("17b-profile-carousel");
			case 842 -> as(0, () -> mc.gui.setScreen(new SplitscreenScreen(null)));
			case 850 -> shot("18-hub-player-3");
			case 852 -> as(0, () -> mc.gui.setScreen(new LookScreen(null, Split.current().profile())));
			case 856 -> tap(Pad.DOWN); // past the account box to the cape row
			case 860 -> tap(Pad.DOWN);
			case 864 -> tap(Pad.RIGHT); // the next cape
			case 876 -> shot("19-look-cape-row");
			case 878 -> as(0, () -> mc.gui.setScreen(new PlayerSettingsScreen(null, Split.current())));
			case 882 -> tap(Pad.RB); // the buttons tab
			case 890 -> shot("20-settings-buttons-tab");
			case 892 -> as(0, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.options.SoundOptionsScreen(null, mc.options)));
			case 896 -> tap(Pad.DOWN); // onto the first slider
			case 899 -> sliderWas = sliderSays();
			case 900 -> tap(Pad.LEFT); // one notch down, straight away
			case 904 -> {
				String said = sliderSays();
				if (said.matches(".*\\d+%") && percent(said) == percent(sliderWas) - 1) Split.LOG.info("debug: left moved the slider a notch: {} to {}", sliderWas, said);
				else Split.LOG.error("debug: left took the slider from {} to {}", sliderWas, said);
				tap(Pad.RIGHT); // and back
			}
			case 905 -> as(0, () -> mc.gui.setScreen(null));
			case 906 -> openBlock(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE); // a real one, for the 3 by 3 grid
			case 914 -> {
				boolean on = as0(() -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen && Split.current().console != null);
				if (on) Split.LOG.info("debug: a crafting table opened straight into crafting");
				else Split.LOG.error("debug: the crafting table didn't open into crafting");
				as(0, () -> { if (Split.current().console != null) ((Crafting) Split.current().console).debugSelect(net.minecraft.world.item.Items.BED.pick(net.minecraft.world.item.DyeColor.RED)); });
			}
			case 918 -> shot("21-crafting-table-bed");
			case 920 -> tap(Pad.B);
			case 924 -> {
				Stress.command("clear Player3");
				Stress.command("item replace entity Player3 inventory.0 with minecraft:stone 16");
				openBlock(net.minecraft.world.level.block.Blocks.STONECUTTER);
			}
			case 932 -> {
				boolean on = as0(() -> Split.current().console instanceof Stonecutting);
				if (on) Split.LOG.info("debug: a stonecutter opened straight into its console screen");
				else Split.LOG.error("debug: the stonecutter didn't open its console screen");
				tap(Pad.A); // cut one
			}
			case 940 -> {
				int other = as0(() -> otherThan(net.minecraft.world.item.Items.STONE));
				if (other > 0) Split.LOG.info("debug: the stonecutter cut {} of something", other);
				else Split.LOG.error("debug: the stonecutter didn't cut anything");
				shot("22-stonecutter");
			}
			case 942 -> tap(Pad.B);
			case 948 -> {
				Stress.command("clear Player3");
				Stress.command("item replace entity Player3 inventory.0 with minecraft:white_banner 1");
				Stress.command("item replace entity Player3 inventory.1 with minecraft:red_dye 2");
				openBlock(net.minecraft.world.level.block.Blocks.LOOM);
			}
			case 956 -> {
				boolean on = as0(() -> Split.current().console instanceof Weaving);
				if (on) Split.LOG.info("debug: a loom opened straight into its console screen");
				else Split.LOG.error("debug: the loom didn't open its console screen");
				tap(Pad.RIGHT);
			}
			case 960 -> tap(Pad.RIGHT);
			case 964 -> tap(Pad.A); // weave
			case 972 -> {
				boolean woven = as0(() -> {
					var inv = mc.player.getInventory();
					for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).has(net.minecraft.core.component.DataComponents.BANNER_PATTERNS)
						&& !inv.getItem(i).get(net.minecraft.core.component.DataComponents.BANNER_PATTERNS).layers().isEmpty()) return true;
					return false;
				});
				if (woven) Split.LOG.info("debug: the loom wove a pattern onto the banner");
				else Split.LOG.error("debug: the loom didn't weave anything");
				shot("23-loom");
			}
			case 974 -> tap(Pad.B);
			case 980 -> {
				Stress.command("clear Player3");
				Stress.command("item replace entity Player3 inventory.0 with minecraft:emerald 10");
				Stress.command("execute at Player3 run summon minecraft:villager ^ ^ ^2 {NoAI:1b,VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"},Offers:{Recipes:["
					+ "{buy:{id:\"minecraft:emerald\",count:2},sell:{id:\"minecraft:bread\",count:6},maxUses:12},"
					+ "{buy:{id:\"minecraft:emerald\",count:1},sell:{id:\"minecraft:apple\",count:4},maxUses:12},"
					+ "{buy:{id:\"minecraft:pumpkin\",count:6},sell:{id:\"minecraft:emerald\",count:1},maxUses:12}]}}");
			}
			case 984 -> {
				var server = mc.getSingleplayerServer();
				server.execute(() -> {
					var sp = server.getPlayerList().getPlayerByName("Player3");
					var villagers = sp.level().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, sp.getBoundingBox().inflate(6));
					if (villagers.isEmpty()) return;
					var v = villagers.getFirst();
					v.setTradingPlayer(sp);
					v.openTradingScreen(sp, v.getDisplayName(), v.getVillagerData().level());
				});
			}
			case 992 -> {
				boolean on = as0(() -> Split.current().console instanceof Trading);
				if (on) Split.LOG.info("debug: a villager opened straight into console trading");
				else Split.LOG.error("debug: trading didn't open its console screen");
				tap(Pad.A); // bread
			}
			case 1000 -> {
				int bread = as0(() -> total(net.minecraft.world.item.Items.BREAD));
				if (bread == 6) Split.LOG.info("debug: traded 2 emeralds for 6 bread");
				else Split.LOG.error("debug: trading left {} bread, wanted 6", bread);
				shot("24-trading");
			}
			case 1002 -> tap(Pad.B);
			case 1004 -> {
				Stress.command("execute at Player3 run summon minecraft:oak_boat ~ ~ ~");
				Stress.command("ride Player3 mount @e[type=minecraft:oak_boat,limit=1,sort=nearest]");
			}
			case 1014 -> tap(Pad.R3); // sneak, with toggle sneak on: gets out of the boat
			case 1022 -> {
				boolean standing = as0(() -> !mc.player.isPassenger() && !Split.current().sneakToggled);
				if (standing) Split.LOG.info("debug: getting out of a boat with toggle sneak left the player standing");
				else Split.LOG.error("debug: after getting out of the boat: riding={} sneaking={}", as0(() -> mc.player.isPassenger()), as0(() -> Split.current().sneakToggled));
				tap(Pad.R3); // now sneak, for the paper doll
				as(0, () -> { Split.current().coords = true; }); // and the quick wheel's Coordinates beside it
				as(0, () -> Ping.drop(Split.current())); // and a ping, seen in every view
			}
			case 1032 -> shot("25-paper-doll-and-hints");
			case 1034 -> tap(Pad.R3);
			case 1036 -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
			case 1038 -> shot("26-title-continue");
			case 1040 -> {
				Split.LOG.info("debug: done {} sounds: {} duplicates dropped, {} moved to another player", Split.debugDescribe(), Audio.dropped, Audio.moved);
				Split.setP1Local(null);
				if (!"stay".equals(MODE)) mc.stop();
			}
			default -> {}
		}
	}

	private static String sliderWas = "";

	private static String sliderSays() {
		return as0(() -> Menus.focused(Minecraft.getInstance().gui.screen()) instanceof net.minecraft.client.gui.components.AbstractSliderButton s ? s.getMessage().getString() : "no slider");
	}

	private static int percent(String said) {
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)%").matcher(said);
		return m.find() ? Integer.parseInt(m.group(1)) : -100;
	}

	/** Put a block next to player 3 and open it for them, as using it would. */
	private static void openBlock(net.minecraft.world.level.block.Block block) {
		var server = Minecraft.getInstance().getSingleplayerServer();
		server.execute(() -> {
			var sp = server.getPlayerList().getPlayerByName("Player3");
			var pos = sp.blockPosition().east();
			var state = block.defaultBlockState();
			sp.level().setBlockAndUpdate(pos, state);
			sp.openMenu(state.getMenuProvider(sp.level(), pos));
		});
	}

	/** How many items the player has that aren't this one. */
	private static int otherThan(net.minecraft.world.item.Item item) {
		var p = Minecraft.getInstance().player;
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty() && !p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
		return n;
	}

	private static <T> T as0(java.util.function.Supplier<T> s) {
		return Split.call(Split.debugPlayer(0), s);
	}

	/** Move the current player's highlight onto the menu slot showing inventory slot i. */
	private static void pointAt(int i) {
		var screen = Minecraft.getInstance().gui.screen();
		if (!(screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s)) return;
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) s;
		for (var slot : s.getMenu().slots) {
			if (slot.container instanceof net.minecraft.world.entity.player.Inventory && slot.getContainerSlot() == i) {
				Ctx c = Split.current();
				c.cursorOn = true;
				c.cursorX = acc.ss$leftPos() + slot.x + 8;
				c.cursorY = acc.ss$topPos() + slot.y + 8;
			}
		}
	}

	private static int count(int i) {
		var p = Minecraft.getInstance().player;
		return p == null ? -1 : p.getInventory().getItem(i).getCount();
	}

	private static int total(net.minecraft.world.item.Item item) {
		var p = Minecraft.getInstance().player;
		if (p == null) return -1;
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
		return n;
	}

	private static String chatText() {
		StringBuilder b = new StringBuilder();
		try {
			var f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
			f.setAccessible(true);
			for (Object m : (java.util.List<?>) f.get(Minecraft.getInstance().gui.hud.getChat())) b.append(((net.minecraft.client.multiplayer.chat.GuiMessage) m).content().getString()).append(" | ");
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return b.toString();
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

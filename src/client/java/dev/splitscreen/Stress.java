package dev.splitscreen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.lwjgl.sdl.SDLGamepad;

/**
 * -Dsplitscreen.debug=stress (./gradlew runSplitscreenStress): join/leave churn, inventory surviving
 * a rejoin, death and respawn, the Nether, then minutes of three players mashing random buttons while
 * controllers get unplugged, the layout flips and the window resizes. Checks invariants all the way
 * and logs a summary. Seeded, so a failure can be replayed.
 */
final class Stress {
	private static final long SEED = Long.getLong("splitscreen.seed", 42L);
	private static final int CHURN_END = 1200, PERSIST_END = 1600, LIFE_END = 2100, FUZZ_END = 6100;
	private static final String[] NAMES = {"StressA", "StressB", "StressC", "StressD", "StressE", "StressF"};
	private static final int[] BUTTONS = {Pad.A, Pad.B, Pad.X, Pad.Y, Pad.BACK, Pad.START, Pad.L3, Pad.R3, Pad.LB, Pad.RB,
		Pad.UP, Pad.DOWN, Pad.LEFT, Pad.RIGHT, Pad.LT, Pad.RT};
	private static final int[][] WINDOWS = {{1280, 720}, {1708, 960}, {900, 700}, {1600, 900}};

	private static final Random RNG = new Random(SEED);
	private static final List<Pad> PADS = new ArrayList<>();
	private static final List<String> FAILURES = new ArrayList<>();
	private static final Map<String, Integer> SCREENS = new TreeMap<>();
	private static final Map<Ctx, Object> LAST_SCREEN = new HashMap<>();
	private static final Set<String> NEW_PROFILES = new HashSet<>();
	private static final List<Long> LEAK = new ArrayList<>();
	private static final AtomicInteger serverDiamonds = new AtomicInteger(-1);
	private static int t, joins, leaves, presses, unplugs, keyboards, wheels, layoutFlips, resizes, nextPadId = -100;
	private static int fpsMin = Integer.MAX_VALUE, fpsSamples;
	private static long fpsTotal, heapStart, heapPeak;
	private static boolean wasActive;
	private static String persistence = "not run", death = "not run", nether = "not run";

	private Stress() {}

	static void tick() {
		Minecraft mc = Minecraft.getInstance();
		t++;
		if (t == 1) {
			if (Boolean.getBoolean("splitscreen.stressLeakOnly")) t = FUZZ_END + 400; // straight to the join/leave cycles
			heapStart = heap(true);
			Split.LOG.info("stress: start, seed {}", SEED);
		}
		if (t < CHURN_END) churn(mc);
		else if (t < PERSIST_END) persistence(mc);
		else if (t < LIFE_END) life(mc);
		else if (t < FUZZ_END) fuzz(mc);
		else windDown(mc);
		if (t % 20 == 0) check(mc);
		if (t % 200 == 0) sample(mc);
	}

	// ---- 1: join and leave over and over ----

	private static void churn(Minecraft mc) {
		if (t % 40 != 0) return;
		List<Ctx> extras = extras();
		if (extras.size() < 3 && (extras.isEmpty() || RNG.nextBoolean())) join();
		else leave(extras.get(RNG.nextInt(extras.size())));
		if (t % 160 == 0) flipLayout();
		if (t == 600) Debug.shot("stress-1-churn");
	}

	// ---- 2: an inventory survives leaving and coming back ----

	private static void persistence(Minecraft mc) {
		int p = t - CHURN_END;
		switch (p) {
			case 1 -> extras().forEach(Stress::leave);
			case 40 -> Split.debugJoin("StressA");
			case 120 -> command("clear StressA");
			case 125 -> command("give StressA minecraft:diamond 7");
			case 160 -> leave(byName("StressA"));
			case 200 -> Split.debugJoin("StressA");
			case 300 -> {
				Ctx c = byName("StressA");
				int client = c == null ? -1 : Split.call(c, () -> mc.player == null ? -1 : mc.player.getInventory().countItem(Items.DIAMOND));
				serverCount("StressA");
				persistence = "client sees " + client;
			}
			case 320 -> {
				persistence += ", server has " + serverDiamonds.get();
				if (!persistence.equals("client sees 7, server has 7")) fail("inventory after rejoin: " + persistence);
				Split.LOG.info("stress: inventory after rejoin: {}", persistence);
			}
			default -> {}
		}
	}

	// ---- 3: dying, respawning and changing dimension ----

	private static void life(Minecraft mc) {
		int p = t - PERSIST_END;
		switch (p) {
			case 1 -> Split.debugJoin("StressB");
			case 80 -> command("kill StressB");
			case 120 -> {
				Ctx c = byName("StressB");
				boolean dead = c != null && Split.call(c, () -> mc.gui.screen() instanceof DeathScreen);
				death = dead ? "death screen shown" : "no death screen";
				if (!dead) fail("StressB has no death screen after /kill");
				Debug.shot("stress-2-death");
				if (c != null) Split.run(c, () -> {
					if (mc.player != null) mc.player.respawn();
				});
			}
			case 200 -> {
				Ctx c = byName("StressB");
				boolean alive = c != null && Split.call(c, () -> mc.player != null && mc.player.isAlive() && mc.gui.screen() == null);
				death += alive ? ", respawned" : ", NOT respawned";
				if (!alive) fail("StressB didn't respawn");
			}
			case 220 -> command("execute in minecraft:the_nether run tp StressA 0 100 0");
			case 360 -> {
				Ctx c = byName("StressA");
				boolean there = c != null && Split.call(c, () -> mc.level != null && mc.level.dimension() == Level.NETHER);
				boolean p1Home = mc.level != null && mc.level.dimension() == Level.OVERWORLD;
				nether = (there ? "StressA in the Nether" : "StressA NOT in the Nether") + (p1Home ? ", player 1 still in the overworld" : ", player 1 moved too");
				if (!there || !p1Home) fail("nether: " + nether);
				Debug.shot("stress-3-nether");
			}
			case 380 -> command("execute in minecraft:overworld run tp StressA @p");
			default -> {}
		}
	}

	// ---- 4: three players mashing buttons ----

	private static void fuzz(Minecraft mc) {
		int p = t - LIFE_END;
		if (p == 1) {
			while (extras().size() < 3) join();
			for (Ctx c : extras()) {
				Pad pad = Pad.virtual(nextPadId--);
				PADS.add(pad);
				Split.assign(c, pad);
			}
		}
		for (Pad pad : PADS) {
			if (RNG.nextFloat() < 0.25F) {
				int b = BUTTONS[RNG.nextInt(BUTTONS.length)];
				boolean down = RNG.nextFloat() < 0.6F;
				pad.set(b, down);
				if (down) presses++;
			}
			if (RNG.nextInt(10) == 0) {
				pad.setAxis(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX, stick());
				pad.setAxis(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY, stick());
				pad.setAxis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX, stick());
				pad.setAxis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY, stick());
			}
		}
		for (Ctx c : extras()) {
			Object screen = Split.call(c, () -> mc.gui.screen());
			if (screen != null && screen != LAST_SCREEN.get(c)) SCREENS.merge(screen.getClass().getSimpleName(), 1, Integer::sum);
			LAST_SCREEN.put(c, screen);
			if (c.keyboard != null && p % 20 == 0) keyboards++;
			if (c.radial != null && p % 20 == 0) wheels++;
			if (c.profile != null && !List.of(NAMES).contains(c.profile.name)) NEW_PROFILES.add(c.profile.name);
		}
		// Someone mashed their way out (Save and Quit, Cancel on the picker): bring a player back.
		if (p % 100 == 0 && extras().size() < 3) join();
		if (p % 400 == 205 && !PADS.isEmpty()) { // a controller dies...
			Pad dead = PADS.remove(RNG.nextInt(PADS.size()));
			dead.unplug();
			unplugs++;
		}
		if (p % 400 == 265 && PADS.size() < 3) { // ...and a fresh one turns up, which takes over the orphaned player on its first press
			PADS.add(Pad.virtual(nextPadId--));
		}
		if (p % 300 == 0) flipLayout();
		if (p % 700 == 350) {
			int[] size = WINDOWS[resizes++ % WINDOWS.length];
			mc.getWindow().setWindowed(size[0], size[1]);
		}
		if (p % 500 == 250) Split.run(Split.P1, () -> mc.options.guiScale().set(RNG.nextInt(5))); // 0 is auto
		if (p == 1500) Debug.shot("stress-4-fuzz");
		if (p == 3000) Debug.shot("stress-5-fuzz");
	}

	private static float stick() {
		return RNG.nextFloat() < 0.4F ? 0F : RNG.nextFloat() * 2 - 1;
	}

	// ---- 5: put everything down, make sure it all still works, report ----

	private static void windDown(Minecraft mc) {
		int p = t - FUZZ_END;
		switch (p) {
			case 1 -> {
				for (Pad pad : PADS) pad.unplug();
				PADS.clear();
				Split.run(Split.P1, () -> mc.options.guiScale().set(0));
				mc.getWindow().setWindowed(1708, 960);
				if (Settings.vertical()) flipLayout();
			}
			case 20 -> extras().forEach(Stress::leave);
			case 80 -> {
				if (!extras().isEmpty()) fail("players left over after everyone quit: " + extras().size());
				for (int i = 0; i < 3; i++) Split.debugJoin(NAMES[3 + i]);
			}
			case 300 -> {
				if (extras().size() != 3) fail("couldn't get back to 4 players after the fuzz: " + (extras().size() + 1));
				// All four on a blurred pause menu in the same frame: this used to crash (shared blur buffers).
				for (Ctx c : Split.all()) Split.run(c, () -> mc.pauseGame(false));
			}
			case 340 -> Debug.shot("stress-6-four-pause-menus");
			case 350 -> {
				for (Ctx c : Split.all()) Split.run(c, () -> mc.gui.setScreen(null));
			}
			case 380 -> extras().forEach(Stress::leave);
			default -> leakCycles(mc, p - 440);
		}
	}

	/** Join three players and send them away, eight times, measuring the heap after each: it should stay flat. */
	private static void leakCycles(Minecraft mc, int p) {
		if (p < 0) return;
		int cycle = p / 200, step = p % 200;
		if (cycle < 8) {
			if (step == 0) for (int i = 0; i < 3; i++) Split.debugJoin(NAMES[3 + i]);
			if (step == 120) extras().forEach(Stress::leave);
			if (step == 190) {
				long heap = heap(true);
				LEAK.add(heap);
				Split.LOG.info("stress: leak check cycle {}: {} MB after GC, players {}", cycle + 1, heap, Split.all().size());
			}
			return;
		}
		switch (p - 1600) {
			case 0 -> {
				long growth = LEAK.getLast() - LEAK.get(1); // from cycle 2, once everything has warmed up
				if (growth > 200) fail("heap grew " + growth + " MB over the join/leave cycles: " + LEAK);
				heap(true);
				long alive = Debug.GONE.stream().filter(r -> r.get() != null).count();
				Split.LOG.info("stress: worlds left behind by departed players: {} of {} still in memory", alive, Debug.GONE.size());
				// Like vanilla's own renderer after quitting to the title screen, each player slot's renderer keeps its
				// last world's chunk list until it shows a new world. More than one per slot would be a leak.
				if (alive > Split.MAX_PLAYERS - 1) fail(alive + " departed players' worlds are still in memory");
				for (var ref : Debug.GONE) {
					var level = ref.get();
					if (level == null) continue;
					for (Ctx c : Split.debugBuilt()) {
						String path = c == null ? null : LeakTrace.path(c, level, 2_000_000);
						if (path != null) Split.LOG.info("stress: a departed world is held by {}", path);
					}
					String fromGame = LeakTrace.path(mc, level, 2_000_000);
					Split.LOG.info("stress: a departed world is reachable from the game as {}", fromGame);
				}
				report(mc);
			}
			case 20 -> {
				if (!"stay".equals(System.getProperty("splitscreen.stayAfterStress"))) mc.stop();
			}
			default -> {}
		}
	}

	private static void report(Minecraft mc) {
		long heapEnd = heap(true);
		Split.LOG.info("stress: ======== summary (seed {}) ========", SEED);
		Split.LOG.info("stress: joins {}, leaves {}, still in splitscreen {}", joins, leaves, extras().size());
		Split.LOG.info("stress: inventory: {}", persistence);
		Split.LOG.info("stress: death: {}", death);
		Split.LOG.info("stress: nether: {}", nether);
		Split.LOG.info("stress: fuzz: {} button presses, {} controllers unplugged, {} layout flips, {} window resizes", presses, unplugs, layoutFlips, resizes);
		Split.LOG.info("stress: fuzz: keyboard up for ~{} s, quick wheel up for ~{} s, profiles made by mashing {}", keyboards, wheels, NEW_PROFILES);
		Split.LOG.info("stress: screens players reached: {}", SCREENS);
		Split.LOG.info("stress: fps min {}, average {}", fpsMin, fpsSamples == 0 ? 0 : fpsTotal / fpsSamples);
		Split.LOG.info("stress: heap {} MB at start, {} MB peak, {} MB at end (after GC)", heapStart, heapPeak, heapEnd);
		Split.LOG.info("stress: heap after each join/leave cycle (after GC): {} MB", LEAK);
		Split.LOG.info("stress: sounds: {} duplicates dropped, {} placed at another player", Audio.dropped, Audio.moved);
		Split.LOG.info("stress: {} failures{}", FAILURES.size(), FAILURES.isEmpty() ? "" : ": " + FAILURES);
		Split.LOG.info("stress: ===================================");
	}

	// ---- checks ----

	private static void check(Minecraft mc) {
		if (mc.level == null || mc.player == null) fail("player 1 is out of the world");
		List<Ctx> all = Split.all();
		if (all.size() > Split.MAX_PLAYERS) fail("more than 4 players: " + all.size());
		Set<Integer> slots = new HashSet<>();
		Set<String> names = new HashSet<>();
		for (Ctx c : all) {
			if (!slots.add(c.slot)) fail("two players in slot " + c.slot);
			if (c.profile != null && !names.add(c.profile.name.toLowerCase())) fail("two players named " + c.profile.name);
			if (c != Split.P1) {
				// No connection yet is fine: they're picking a profile, or their skin is still being looked up.
				boolean dead = c.connection != null && !c.connection.isConnected();
				if (dead && !c.leaving) fail(c.name() + " has a dead connection but is still on screen");
				if (c.pad != null && !c.pad.connected()) fail(c.name() + " holds an unplugged controller");
			}
		}
		if (Split.active() && wasActive && Split.presentTarget() == null) fail("splitscreen with nothing to present"); // a frame after it started
		wasActive = Split.active();
	}

	private static void sample(Minecraft mc) {
		int fps = mc.getFps();
		if (t > 200) { // ignore the first chunk loads
			fpsMin = Math.min(fpsMin, fps);
			fpsTotal += fps;
			fpsSamples++;
		}
		long heap = heap(false);
		heapPeak = Math.max(heapPeak, heap);
		Split.LOG.info("stress: t={} players={} fps={} heap={}MB failures={}", t, Split.all().size(), fps, heap, FAILURES.size());
		for (Ctx c : extras()) {
			String state = Split.call(c, () -> (mc.gui.screen() == null ? "in game" : mc.gui.screen().getClass().getSimpleName())
				+ (mc.player == null ? ", no player" : mc.player.isAlive() ? "" : ", dead"));
			Split.LOG.info("stress:   {}: {}, pad {}{}{}", c.name(), state, c.pad == null ? "none" : c.pad.name,
				c.keyboard != null ? ", keyboard" : "", c.radial != null ? ", wheel" : "");
		}
	}

	private static void fail(String what) {
		if (FAILURES.size() < 50 && !FAILURES.contains(what)) {
			FAILURES.add(what);
			Split.LOG.warn("stress: FAIL at t={}: {}", t, what);
		}
	}

	// ---- helpers ----

	private static List<Ctx> extras() {
		List<Ctx> all = Split.all();
		return all.subList(1, all.size());
	}

	private static Ctx byName(String name) {
		for (Ctx c : extras()) if (c.profile != null && c.profile.name.equals(name)) return c;
		return null;
	}

	private static void join() {
		List<String> free = new ArrayList<>();
		for (String n : NAMES) if (Split.nameFree(n)) free.add(n);
		if (free.isEmpty() || Split.all().size() >= Split.MAX_PLAYERS) return;
		Split.debugJoin(free.get(RNG.nextInt(free.size())));
		joins++;
	}

	private static void leave(Ctx c) {
		if (c == null) return;
		Minecraft mc = Minecraft.getInstance();
		Split.run(c, () -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE));
		leaves++;
	}

	private static void flipLayout() {
		Split.toggleLayout();
		layoutFlips++;
	}

	static void command(String command) {
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
	}

	private static void serverCount(String name) {
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server == null) return;
		server.execute(() -> {
			var player = server.getPlayerList().getPlayerByName(name);
			serverDiamonds.set(player == null ? -2 : player.getInventory().countItem(Items.DIAMOND));
		});
	}

	private static long heap(boolean gc) {
		if (gc) System.gc();
		Runtime r = Runtime.getRuntime();
		return (r.totalMemory() - r.freeMemory()) / (1024 * 1024);
	}
}

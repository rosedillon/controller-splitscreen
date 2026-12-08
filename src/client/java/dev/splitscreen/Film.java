package dev.splitscreen;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.system.MemoryUtil;

/**
 * The trailer, filmed in the game: ./gradlew runSplitscreenFilm. It opens a world of its own, finds a cherry grove,
 * and plays a script with four virtual controllers (players joining with Start, the quick wheel, crafting, trading,
 * the skin screen), sending every frame straight to ffmpeg. Scene changes go to film-markers.txt, for the captions
 * added afterwards (tools/promo.py).
 */
final class Film {
	static final boolean ON = "film".equals(Debug.MODE);
	/** A world with a cherry grove opening onto a valley. */
	static final String SEED = "-4435562840994207130";
	private static final String[] NAMES = {"Steve", "Alex", "Sunny", "Kai"};
	private static final String[] SKINS = {"wide/steve", "slim/alex", "wide/sunny", "wide/kai"};
	private static final int FPS = 30, LEAD_IN = 200;
	private static final int LX = SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX, LY = SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY,
		RX = SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX, RY = SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY;

	private static final Pad[] PADS = new Pad[4];
	private static final List<int[]> RELEASES = new ArrayList<>(); // {pad, button, tick}
	private static int t;
	private static boolean rolling;
	private static long frames;
	private static Process ffmpeg;
	private static BlockingQueue<byte[]> queue;
	private static Thread writer;
	private static Writer markers;

	private Film() {}

	/** On the title screen, before the world opens: the four profiles, each in one of Minecraft's own skins. */
	static void prepare() {
		for (int i = 0; i < NAMES.length; i++) {
			Profile p = Profile.create(NAMES[i]);
			p.skinFrom = Profile.SKIN_BUILTIN;
			p.skinFile = SKINS[i];
			p.cape = i == 0 ? Looks.CAPES.get(0).hash() : i == 1 ? Looks.CAPES.get(2).hash() : Profile.CAPE_NONE;
			p.save();
		}
		Settings.set("profiles", String.join(",", NAMES)); // only these four in the line-up, whatever the tests left behind
		Settings.save();
		Split.setP1Local(NAMES[0]);
	}

	static void tick() {
		Minecraft mc = Minecraft.getInstance();
		for (int i = RELEASES.size() - 1; i >= 0; i--) {
			int[] r = RELEASES.get(i);
			if (r[2] == t) {
				PADS[r[0]].set(r[1], false);
				RELEASES.remove(i);
			}
		}
		if (++t == 1) {
			for (int i = 0; i < 4; i++) PADS[i] = Pad.virtual(-90 - i, "Controller");
			Split.assign(Split.P1, PADS[0]);
			Stress.command("time set 1500");
			Stress.command("weather clear");
			Stress.command("gamerule show_advancement_messages false"); // no chat about each trade
			Stress.command("gamerule announceAdvancements false");
			goSomewhereNice();
		}
		int s = t - LEAD_IN; // the script, once the land around has had time to generate
		if (s >= 240 && s <= 480 && s % 10 == 0) gather(); // each new arrival steps into line beside player 1
		if (s >= 620 && s < 690) { // the quick wheel's pointer sweeps round
			double a = (s - 620) * 0.11;
			axis(1, RX, (float) Math.sin(a));
			axis(1, RY, (float) -Math.cos(a));
		}
		switch (s) {
			case 90 -> start();
			case 100 -> axis(0, RX, 0.3F); // player 1 looks round, and back again
			case 125 -> axis(0, RX, -0.3F);
			case 150 -> {
				axis(0, RX, 0F);
				mark("join");
				tap(1, Pad.START); // a second controller presses Start
			}
			case 185 -> tap(1, Pad.RIGHT);
			case 205 -> tap(1, Pad.LEFT);
			case 225 -> tap(1, Pad.A); // play as Alex
			case 320 -> {
				mark("four");
				tap(2, Pad.START);
			}
			case 345 -> tap(2, Pad.A);
			case 360 -> tap(3, Pad.START);
			case 385 -> tap(3, Pad.A);
			case 490 -> { // everyone walks on together, looking about a little
				for (int i = 0; i < 4; i++) {
					axis(i, LY, -0.45F);
					axis(i, RY, i % 2 == 0 ? -0.22F : 0.22F);
				}
			}
			case 520 -> {
				for (int i = 0; i < 4; i++) axis(i, RY, 0F);
			}
			case 600 -> {
				for (int i = 0; i < 4; i++) {
					axis(i, LY, 0F);
					axis(i, RX, 0F);
				}
			}
			case 610 -> {
				mark("wheel");
				tap(1, Pad.DOWN); // Alex opens the quick wheel
			}
			case 690 -> {
				axis(1, RX, 0F);
				axis(1, RY, 0F);
			}
			case 700 -> tap(1, Pad.B);
			case 710 -> {
				mark("craft");
				give("Sunny", "oak_log", 6);
				tap(2, Pad.Y); // Sunny's inventory
			}
			case 718 -> axis(2, LX, 0.7F); // the pointer glides
			case 735 -> {
				axis(2, LX, 0F);
				axis(2, LY, 0.6F);
			}
			case 748 -> axis(2, LY, 0F);
			case 760 -> tap(2, Pad.LT); // console crafting
			case 780, 795 -> tap(2, Pad.RB);
			case 810 -> as(2, () -> {
				if (Split.current().console instanceof Crafting crafting) crafting.debugSelect(net.minecraft.world.item.Items.OAK_PLANKS);
			});
			case 825, 840 -> tap(2, Pad.A);
			case 860 -> as(2, () -> {
				if (Split.current().console instanceof Crafting crafting) crafting.debugSelect(net.minecraft.world.item.Items.CRAFTING_TABLE);
			});
			case 880 -> tap(2, Pad.A);
			case 905 -> tap(2, Pad.B);
			case 910 -> {
				mark("trade");
				give("Kai", "emerald", 16);
				Stress.command("execute at Kai run summon minecraft:villager ^ ^ ^2 {NoAI:1b,VillagerData:{profession:\"minecraft:librarian\",level:2,type:\"minecraft:plains\"},Offers:{Recipes:["
					+ "{buy:{id:\"minecraft:emerald\",count:1},sell:{id:\"minecraft:bookshelf\",count:1},maxUses:12},"
					+ "{buy:{id:\"minecraft:emerald\",count:2},sell:{id:\"minecraft:lantern\",count:1},maxUses:12},"
					+ "{buy:{id:\"minecraft:emerald\",count:5},sell:{id:\"minecraft:name_tag\",count:1},maxUses:12},"
					+ "{buy:{id:\"minecraft:paper\",count:24},sell:{id:\"minecraft:emerald\",count:1},maxUses:12}]}}");
			}
			case 915 -> {
				var server = mc.getSingleplayerServer();
				server.execute(() -> {
					var sp = server.getPlayerList().getPlayerByName("Kai");
					var villagers = sp.level().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, sp.getBoundingBox().inflate(6));
					if (villagers.isEmpty()) return;
					var v = villagers.getFirst();
					v.setTradingPlayer(sp);
					v.openTradingScreen(sp, v.getDisplayName(), v.getVillagerData().level());
				});
			}
			case 935, 950 -> tap(3, Pad.RIGHT);
			case 965 -> tap(3, Pad.LEFT);
			case 980, 995 -> tap(3, Pad.A);
			case 1015 -> tap(3, Pad.B);
			case 1020 -> {
				mark("looks");
				mc.gui.setScreen(new LookScreen(null, Split.P1.profile())); // Steve picks a look
			}
			case 1035, 1050, 1065 -> tap(0, Pad.RIGHT);
			case 1080 -> tap(0, Pad.LEFT);
			case 1092 -> tap(0, Pad.DOWN); // down to the cape row
			case 1105, 1125 -> tap(0, Pad.RIGHT);
			case 1160 -> tap(0, Pad.B);
			case 1170 -> {
				mark("end");
				for (Ctx c : Split.all()) Split.run(c, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
				for (int i = 0; i < 4; i++) axis(i, LY, -0.4F);
			}
			case 1240 -> { // the last moments without HUDs, for the banner and icon
				mark("clean");
				for (Ctx c : Split.all()) Split.run(c, () -> {
					if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				});
			}
			case 1320 -> stop();
			case 1330 -> {
				Split.setP1Local(null);
				mc.stop();
			}
			default -> {}
		}
	}

	// ---- the script's moves ----

	private static void tap(int pad, int button) {
		PADS[pad].set(button, true);
		RELEASES.add(new int[] {pad, button, t + 2});
	}

	private static void axis(int pad, int axis, float value) {
		PADS[pad].setAxis(axis, value);
	}

	/** Run as whichever player has this pad. */
	private static void as(int pad, Runnable r) {
		Ctx c = Split.ownerOf(PADS[pad]);
		if (c != null) Split.run(c, r);
	}

	private static void give(String who, String item, int count) {
		Stress.command("give " + who + " minecraft:" + item + " " + count);
	}

	/** Where the film is shot: a spot on the ground, and the way everyone faces. */
	private static int spotX, spotZ;
	private static float spotYaw;

	/** Everyone in a line beside player 1, on the ground, facing the same way. */
	private static void gather() {
		var server = Minecraft.getInstance().getSingleplayerServer();
		server.execute(() -> {
			var level = server.overworld();
			double a = Math.toRadians(spotYaw), rightX = -Math.cos(a), rightZ = -Math.sin(a);
			int[] side = {0, -3, 3, 6};
			for (int i = 1; i < NAMES.length; i++) {
				int x = spotX + (int) Math.round(rightX * side[i]), z = spotZ + (int) Math.round(rightZ * side[i]);
				run(server, "tp " + NAMES[i] + " " + x + ".5 " + groundAt(level, x, z) + " " + z + ".5 " + spotYaw + " 10");
			}
		});
	}

	private static void run(net.minecraft.server.MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
	}

	/**
	 * Somewhere pretty: flat grass in the nearest cherry grove (or meadow, or flower forest), facing whichever way
	 * the land falls away, so the view is of the valley rather than a hillside.
	 */
	private static void goSomewhereNice() {
		var server = Minecraft.getInstance().getSingleplayerServer();
		server.execute(() -> {
			var level = server.overworld();
			var player = server.getPlayerList().getPlayerByName(NAMES[0]);
			if (player == null) return;
			for (var biome : List.of(Biomes.CHERRY_GROVE, Biomes.MEADOW, Biomes.FLOWER_FOREST)) {
				var found = level.findClosestBiome3d(h -> h.is(biome), player.blockPosition(), 6400, 32, 64);
				if (found == null) continue;
				BlockPos at = found.getFirst();
				int bx = 0, bz = 0, by = 0, best = Integer.MAX_VALUE;
				for (int dx = -40; dx <= 40; dx += 4) for (int dz = -40; dz <= 40; dz += 4) {
					int x = at.getX() + dx, z = at.getZ() + dz, y = groundAt(level, x, z);
					BlockPos ground = new BlockPos(x, y - 1, z);
					if (!level.getBiome(ground).is(biome) || !level.getBlockState(ground).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) continue;
					int bumps = 0; // how uneven the ground is around it, where the others will stand
					for (int ox = -6; ox <= 6; ox += 3) for (int oz = -6; oz <= 6; oz += 3) bumps += Math.abs(groundAt(level, x + ox, z + oz) - y);
					if (bumps < best) {
						best = bumps;
						bx = x;
						by = y;
						bz = z;
					}
				}
				if (best == Integer.MAX_VALUE) continue;
				int bestYaw = 0;
				double lowest = Double.MAX_VALUE;
				for (int yaw = 0; yaw < 360; yaw += 30) {
					double sum = 0, a = Math.toRadians(yaw);
					for (int d = 12; d <= 60; d += 12) sum += groundAt(level, bx + (int) (-Math.sin(a) * d), bz + (int) (Math.cos(a) * d));
					if (sum < lowest) {
						lowest = sum;
						bestYaw = yaw;
					}
				}
				spotX = bx;
				spotZ = bz;
				spotYaw = bestYaw;
				run(server, "tp " + NAMES[0] + " " + bx + ".5 " + by + " " + bz + ".5 " + bestYaw + " 10");
				run(server, "setworldspawn " + bx + " " + by + " " + bz); // players joining arrive here, not wherever the world began
				run(server, "gamerule respawn_radius 0");
				run(server, "gamerule spawnRadius 0");
				return;
			}
		});
	}

	/** The first free block above the ground, generating the land there first if it isn't yet. */
	private static int groundAt(net.minecraft.server.level.ServerLevel level, int x, int z) {
		level.getChunk(x >> 4, z >> 4); // loads (or generates) it, so the height map is real
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
	}

	// ---- recording ----

	private static void mark(String scene) {
		try {
			markers.write(scene + " " + frames + "\n");
			markers.flush();
		} catch (IOException e) {
			Split.LOG.warn("film: couldn't write a marker", e);
		}
	}

	private static void start() {
		Minecraft mc = Minecraft.getInstance();
		mc.options.framerateLimit().set(FPS);
		mc.options.enableVsync().set(false);
		mc.options.pauseOnLostFocus = false; // another window taking focus mustn't open the pause menu mid-shot
		var window = mc.getWindow();
		int w = ((dev.splitscreen.mixin.WindowAccessor) (Object) window).ss$framebufferWidth() & ~1;
		int h = ((dev.splitscreen.mixin.WindowAccessor) (Object) window).ss$framebufferHeight() & ~1;
		String exe = Files.exists(Path.of("/opt/homebrew/bin/ffmpeg")) ? "/opt/homebrew/bin/ffmpeg" : "ffmpeg";
		try {
			markers = Files.newBufferedWriter(Path.of("film-markers.txt"));
			ffmpeg = new ProcessBuilder(exe, "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h, "-r", String.valueOf(FPS), "-i", "-",
				"-c:v", "libx264", "-preset", "veryfast", "-crf", "14", "-pix_fmt", "yuv420p", "film-raw.mp4").inheritIO().redirectInput(ProcessBuilder.Redirect.PIPE).start();
		} catch (IOException e) {
			throw new IllegalStateException("film: couldn't start ffmpeg", e);
		}
		queue = new ArrayBlockingQueue<>(90);
		OutputStream out = ffmpeg.getOutputStream();
		writer = new Thread(() -> {
			try {
				for (byte[] f; (f = queue.take()).length > 0; ) out.write(f);
				out.close();
			} catch (IOException | InterruptedException e) {
				Split.LOG.error("film: writing frames failed", e);
			}
		}, "film writer");
		writer.start();
		rolling = true;
		mark("start");
		Split.LOG.info("film: rolling at {}x{}", w, h);
	}

	/** After each frame is shown: send it to ffmpeg, whole frames only, at the size the recording started at. */
	static void frame() {
		if (!rolling) return;
		var target = Split.presentTarget() != null ? Split.presentTarget() : Minecraft.getInstance().gameRenderer.mainRenderTarget();
		frames++;
		Screenshot.takeScreenshot(target, image -> {
			try (image) {
				int w = image.getWidth() & ~1, h = image.getHeight() & ~1;
				byte[] f = new byte[w * h * 4];
				var pixels = MemoryUtil.memByteBuffer(image.getPointer(), image.getWidth() * image.getHeight() * 4);
				for (int y = 0; y < h; y++) pixels.get(y * image.getWidth() * 4, f, y * w * 4, w * 4);
				queue.put(f);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
	}

	private static void stop() {
		rolling = false;
		mark("stop");
		try {
			queue.put(new byte[0]);
			writer.join();
			ffmpeg.waitFor();
			markers.close();
		} catch (InterruptedException | IOException e) {
			Split.LOG.error("film: finishing failed", e);
		}
		Split.LOG.info("film: wrote film-raw.mp4, {} frames", frames);
	}
}

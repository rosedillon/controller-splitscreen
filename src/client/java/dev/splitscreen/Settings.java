package dev.splitscreen;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** config/splitscreen.properties: the layout, the profile list and every profile's settings. */
final class Settings {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("splitscreen.properties");
	private static @Nullable Properties props;

	private Settings() {}

	private static Properties props() {
		if (props == null) {
			props = new Properties();
			if (Files.exists(FILE)) {
				try (Reader r = Files.newBufferedReader(FILE)) {
					props.load(r);
				} catch (IOException e) {
					Split.LOG.warn("Couldn't read {}", FILE, e);
				}
			}
		}
		return props;
	}

	static String get(String key, String fallback) {
		return props().getProperty(key, fallback);
	}

	static void removePrefix(String prefix) {
		props().keySet().removeIf(k -> ((String) k).startsWith(prefix));
	}

	/** Call save() after a batch of these. */
	static void set(String key, String value) {
		props().setProperty(key, value);
	}

	static void save() {
		try (Writer w = Files.newBufferedWriter(FILE)) {
			props().store(w, "Controller Splitscreen");
		} catch (IOException e) {
			Split.LOG.warn("Couldn't save {}", FILE, e);
		}
	}

	private static final int[] HUD_LIFTS = {0, 2, 4, 6, 8, 10};
	private static int hudLift = -1;

	/** How far the bottom of the HUD is raised, in percent of the screen's height, for TVs that crop the edges. */
	static int hudLiftPercent() {
		if (hudLift < 0) {
			try {
				hudLift = Math.clamp(Integer.parseInt(get("hudLift", "0")), 0, 25);
			} catch (NumberFormatException e) {
				hudLift = 0;
			}
		}
		return hudLift;
	}

	/** The next step: 0, 2, 4, 6, 8, 10% and round again. */
	static void cycleHudLift() {
		int now = hudLiftPercent(), next = HUD_LIFTS[0];
		for (int step : HUD_LIFTS) {
			if (step > now) {
				next = step;
				break;
			}
		}
		hudLift = next;
		set("hudLift", String.valueOf(next));
		save();
	}

	/** How many places the views are turned round from the usual order (player 1 top / left). */
	static int viewRotation() {
		try {
			return Math.max(0, Integer.parseInt(get("viewRotation", "0")));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	static void rotateViews() {
		set("viewRotation", String.valueOf((viewRotation() + 1) % 12)); // 12: a multiple of 2, 3 and 4 players
		save();
		Split.relayout();
	}

	/** Anyone opening their pause menu pauses the whole game, for everyone. */
	static boolean pauseEveryone() {
		return Boolean.parseBoolean(get("pauseEveryone", "true"));
	}

	static void setPauseEveryone(boolean on) {
		set("pauseEveryone", String.valueOf(on));
		save();
	}

	/** Each player's name in the corner of their view. */
	static boolean nameTags() {
		return Boolean.parseBoolean(get("nameTags", "true"));
	}

	static void setNameTags(boolean on) {
		set("nameTags", String.valueOf(on));
		save();
	}

	/** Side by side (true) or top and bottom. */
	static boolean vertical() {
		return "vertical".equals(get("layout", "horizontal"));
	}

	static void toggleVertical() {
		set("layout", vertical() ? "horizontal" : "vertical");
		save();
		Split.relayout();
	}
}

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

package dev.splitscreen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

/**
 * A local player's name, look and controller settings. The key is the name the profile was made with and
 * never changes: it decides the player's UUID, so the same profile always gets the same inventory back in
 * every world, even after a rename. The name is what everyone sees, and can change at any time.
 */
public final class Profile {
	/** Settings for a player who hasn't picked a profile yet. Never saved. */
	static final Profile DEFAULT = new Profile("");
	private static final Map<String, Profile> CACHE = new HashMap<>();

	/** Where the settings are stored and where the UUID comes from. */
	final String key;
	private final UUID id;
	/** The name shown in game and sent to the world. */
	public String name;
	/** The name the world knows this profile by right now, which a rename mid-game doesn't change until the next join. */
	@Nullable String inWorldAs;
	float sensitivity;
	boolean invertY, rumble, toggleSprint, toggleSneak;
	/** Button hints that change with what you're doing, and the little figure in the corner while sneaking or sprinting. */
	boolean contextHints, paperDoll;
	/** Crafting, the stonecutter, the loom and trading open in their console-style screens; off keeps the vanilla windows. */
	boolean consoleScreens;
	/** Quick wheel actions this player has taken off their wheel, by label. */
	final java.util.Set<String> wheelOff = new java.util.LinkedHashSet<>();
	int icons; // row in Controllable's buttons.png, or -1 to match the controller
	/** Where the skin comes from: SKIN_ACCOUNT, SKIN_BUILTIN, SKIN_FILE or SKIN_DEFAULT. */
	String skinFrom;
	/** Account to borrow the skin from; empty means the account with this profile's own name. */
	String skinAccount;
	/** A picture in config/splitscreen-skins for SKIN_FILE, or a built-in skin's path ("slim/alex") for SKIN_BUILTIN. */
	String skinFile;
	boolean slim;
	/** CAPE_ACCOUNT (whatever the skin's account wears), CAPE_NONE, or an official cape's texture hash (Looks.CAPES). */
	String cape;
	static final String SKIN_ACCOUNT = "account", SKIN_FILE = "file", SKIN_BUILTIN = "builtin", SKIN_DEFAULT = "default",
		CAPE_ACCOUNT = "account", CAPE_NONE = "none";
	final int[] binds = new int[Controls.Bind.values().length];
	/** ViewOptions values by key, as text. */
	final Map<String, String> view = new HashMap<>();

	private Profile(String key) {
		this.key = key;
		this.id = UUIDUtil.createOfflinePlayerUUID(key);
		this.name = get("name", key);
		// A damaged or hand-edited config falls back to defaults instead of crashing the game.
		this.sensitivity = Math.clamp(number("sensitivity", 1F), 0.25F, 3F);
		this.invertY = Boolean.parseBoolean(get("invertY", "false"));
		this.rumble = Boolean.parseBoolean(get("rumble", "true"));
		this.toggleSprint = Boolean.parseBoolean(get("toggleSprint", "false"));
		this.toggleSneak = Boolean.parseBoolean(get("toggleSneak", "true"));
		this.contextHints = Boolean.parseBoolean(get("contextHints", "true"));
		this.paperDoll = Boolean.parseBoolean(get("paperDoll", "true"));
		this.consoleScreens = Boolean.parseBoolean(get("consoleScreens", "true"));
		for (String s : get("wheelOff", "").split(",")) if (!s.isBlank()) this.wheelOff.add(s);
		this.icons = Math.clamp((int) number("icons", -1), -1, 9);
		this.skinFrom = get("skinFrom", SKIN_ACCOUNT);
		this.skinAccount = get("skinAccount", "");
		this.skinFile = get("skinFile", "");
		this.slim = Boolean.parseBoolean(get("slim", "false"));
		this.cape = get("cape", CAPE_ACCOUNT);
		for (Controls.Bind b : Controls.Bind.values()) {
			int button = (int) number("bind." + b.name(), b.button);
			this.binds[b.ordinal()] = button >= 0 && button <= Pad.RT ? button : b.button;
		}
		for (String key2 : ViewOptions.KEYS) {
			String v = get("view." + key2, "");
			if (!v.isEmpty()) this.view.put(key2, v);
		}
	}

	static Profile get(String key) {
		return CACHE.computeIfAbsent(key, Profile::new);
	}

	/** A profile someone here is using or has picked, by the name it shows, without making one for any other name (LAN friends). */
	static @Nullable Profile loaded(String name) {
		for (Profile p : CACHE.values()) if (p != DEFAULT && (p.name.equalsIgnoreCase(name) || name.equalsIgnoreCase(p.inWorldAs))) return p;
		return null;
	}

	/** The UUID worlds know this profile by. */
	UUID id() {
		return this.id;
	}

	/** Made on this screen, so it can be renamed. Player 1's account profile can't: its name is the account's. */
	boolean local() {
		return names().contains(this.key);
	}

	/** The account whose skin this profile wears, or null for a picture, a built-in skin or the default skin. */
	@Nullable String skinAccountName() {
		if (!SKIN_ACCOUNT.equals(this.skinFrom)) return null;
		return this.skinAccount.isBlank() ? this.name : this.skinAccount.trim();
	}

	/** Keys of the profiles made for local players, oldest first. */
	static List<String> names() {
		String list = Settings.get("profiles", "");
		return list.isEmpty() ? List.of() : List.of(list.split(","));
	}

	/** Also what the server accepts as a player name. */
	static boolean validName(String name) {
		return name.matches("[A-Za-z0-9_]{3,16}");
	}

	/** Some profile other than except already shows this name (or has it as its key, which its UUID is made from). */
	static boolean nameTaken(String name, @Nullable Profile except) {
		for (String key : names()) {
			Profile p = get(key);
			if (p != except && (p.name.equalsIgnoreCase(name) || key.equalsIgnoreCase(name))) return true;
		}
		return false;
	}

	static Profile create(String name) {
		List<String> names = new ArrayList<>(names());
		if (!names.contains(name)) names.add(name);
		Settings.set("profiles", String.join(",", names));
		Profile p = get(name);
		p.save();
		return p;
	}

	/** Forget a profile and its settings. Its inventories stay in the worlds, for a profile made again with the same name. */
	void delete() {
		List<String> names = new ArrayList<>(names());
		names.remove(this.key);
		Settings.set("profiles", String.join(",", names));
		Settings.removePrefix("profile." + this.key + ".");
		Settings.save();
		CACHE.remove(this.key);
	}

	int bind(Controls.Bind b) {
		return this.binds[b.ordinal()];
	}

	/** Bind a button, handing the action that had it this one's old button, so every action keeps exactly one. */
	void setBind(Controls.Bind b, int button) {
		for (Controls.Bind other : Controls.Bind.values()) if (bind(other) == button) this.binds[other.ordinal()] = bind(b);
		this.binds[b.ordinal()] = button;
		save();
	}

	void resetBinds() {
		for (Controls.Bind b : Controls.Bind.values()) this.binds[b.ordinal()] = b.button;
		save();
	}

	void save() {
		if (this == DEFAULT) return;
		set("name", this.name);
		set("sensitivity", String.valueOf(this.sensitivity));
		set("invertY", String.valueOf(this.invertY));
		set("rumble", String.valueOf(this.rumble));
		set("toggleSprint", String.valueOf(this.toggleSprint));
		set("toggleSneak", String.valueOf(this.toggleSneak));
		set("contextHints", String.valueOf(this.contextHints));
		set("paperDoll", String.valueOf(this.paperDoll));
		set("consoleScreens", String.valueOf(this.consoleScreens));
		set("wheelOff", String.join(",", this.wheelOff));
		set("icons", String.valueOf(this.icons));
		set("skinFrom", this.skinFrom);
		set("skinAccount", this.skinAccount);
		set("skinFile", this.skinFile);
		set("slim", String.valueOf(this.slim));
		set("cape", this.cape);
		for (Controls.Bind b : Controls.Bind.values()) set("bind." + b.name(), String.valueOf(bind(b)));
		this.view.forEach((k, v) -> set("view." + k, v));
		Settings.save();
	}

	private float number(String key, float fallback) {
		try {
			return Float.parseFloat(get(key, String.valueOf(fallback)));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private String get(String key, String fallback) {
		return Settings.get("profile." + this.key + "." + key, fallback);
	}

	private void set(String key, String value) {
		Settings.set("profile." + this.key + "." + key, value);
	}
}

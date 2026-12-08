package dev.splitscreen;

import java.io.IOException;
import java.net.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/**
 * A profile's own skin picture and chosen cape, drawn by every local view (PlayerInfoMixin). Skins from
 * an account go through the server instead (Skins), so LAN friends see those too; these are ours alone.
 */
public final class Looks {
	record Cape(String name, String hash) {}

	/** Official capes, by texture hash on textures.minecraft.net. Each one checked against Mojang's server. */
	static final List<Cape> CAPES = List.of(
		new Cape("Migrator", "2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933"),
		new Cape("Vanilla", "f9a76537647989f9a0b6d001e320dac591c359e9e61a31f4ce11c88f207f0ad4"),
		new Cape("Cherry Blossom", "afd553b39358a24edfe3b8a9a939fa5fa4faa4d9a9c3d6af8eafb377fa05c2bb"),
		new Cape("15th Anniversary", "cd9d82ab17fd92022dbd4a86cde4c382a7540e117fae7b9a2853658505a80625"),
		new Cape("Pan", "28de4a81688ad18b49e735a273e086c18f1e3966956123ccb574034c06f5d336"),
		new Cape("Common", "5ec930cdd2629c8771655c60eebeb867b4b6559b0e6d3bc71c40c96347fa03f0"),
		new Cape("Purple Heart", "cb40a92e32b57fd732a00fc325e7afb00a7ca74936ad50d8e860152e482cfbde"),
		new Cape("Follower's", "569b7f2a1d00d26f30efe3f9ab9ac817b1e6d35f4f3cfb0324ef2d328223d350"),
		new Cape("Founder's", "99aba02ef05ec6aa4d42db8ee43796d6cd50e4b2954ab29f0caeb85f96bf52a1"),
		new Cape("MCC 15th Year", "56c35628fe1c4d59dd52561a3d03bfa4e1a76d397c8b9c476c2f77cb6aebb1df"),
		new Cape("Home", "1de21419009db483900da6298a1e6cbf9f1bc1523a0dcdc16263fab150693edd"),
		new Cape("Menace", "dbc21e222528e30dc88445314f7be6ff12d3aeebc3c192054fba7e3b3f8c77b1"),
		new Cape("Yearn", "308b32a9e303155a0b4262f9e5483ad4a22e3412e84fe8385a0bdd73dc41fa89"),
		new Cape("MINECON 2011", "953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6"),
		new Cape("MINECON 2012", "a2e8d97ec79100e90a75d369d1b3ba81273c4f82bc1b737e934eed4a854be1b6"),
		new Cape("MINECON 2013", "153b1a0dfcbae953cdeb6f2c2bf6bf79943239b1372780da44bcbb29273131da"),
		new Cape("MINECON 2015", "b0cc08840700447322d953a02b965f1d65a13a603bf64b17c803c21446fe1635"),
		new Cape("MINECON 2016", "e7dfea16dc83c97df01a12fabbd1216359c0cd0ea42f9999b6e97c584963e980"),
		new Cape("Mojang", "5786fe99be377dfb6858859f926c4dbc995751e91cee373468c5fbf4865e7151"),
		new Cape("Mojang (classic)", "8f120319222a9f4a104e2f5cb97b2cda93199a2ee9e1585cb8d09d6f687cb761"),
		new Cape("Mojang Studios", "9e507afc56359978a3eb3e32367042b853cddd0995d17d0da995662913fb00f7"),
		new Cape("Realms Mapmaker", "17912790ff164b93196f08ba71d0e62129304776d0f347334f8a6eae509f8a56"),
		new Cape("Translator", "1bf91499701404e21bd46b0191d63239a4ef76ebde88d27e4d430ac211df681e"),
		new Cape("Scrolls", "3efadf6510961830f9fcc077f19b4daf286d502b5f5aafbd807c7bbffcaca245"),
		new Cape("Cobalt", "ca35c56efe71ed290385f4ab5346a1826b546a54d519e6a3ff01efa01acce81")
	);
	static final Path SKINS = FabricLoader.getInstance().getConfigDir().resolve("splitscreen-skins");
	private static final Path CAPE_CACHE = FabricLoader.getInstance().getConfigDir().resolve("splitscreen-capes");

	/** Textures by key once loaded; empty if loading failed, so it isn't tried again every frame. */
	private static final Map<String, Optional<ClientAsset.Texture>> LOADED = new HashMap<>();
	private static final java.util.Set<String> LOADING = new java.util.HashSet<>();
	private static @Nullable SkinTextureDownloader downloader;
	private static int generation;

	private Looks() {}

	/** What a profile wears, as plain values, so the appearance screen can preview choices before making them. */
	record Look(String skinFrom, String skinAccount, String skinFile, boolean slim, String cape) {
		static Look of(Profile p) {
			return new Look(p.skinFrom, p.skinAccount, p.skinFile, p.slim, p.cape);
		}

		Look withSkin(String from, String file, boolean slim) {
			return new Look(from, this.skinAccount, file, slim, this.cape);
		}

		Look withCape(String cape) {
			return new Look(this.skinFrom, this.skinAccount, this.skinFile, this.slim, cape);
		}

		void applyTo(Profile p) {
			p.skinFrom = this.skinFrom;
			p.skinAccount = this.skinAccount;
			p.skinFile = this.skinFile;
			p.slim = this.slim;
			p.cape = this.cape;
		}
	}

	/** One of Minecraft's own skins, by its path under textures/entity/player ("slim/alex"). */
	record Builtin(String path, String label, PlayerSkin skin) {}

	static final List<Builtin> BUILTINS = builtins();

	private static List<Builtin> builtins() {
		List<Builtin> out = new java.util.ArrayList<>();
		for (String n : List.of("steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri")) {
			String label = Character.toUpperCase(n.charAt(0)) + n.substring(1);
			// Steve is classic and Alex slim at heart; everyone else is listed classic first.
			for (boolean slim : n.equals("alex") ? new boolean[] {true, false} : new boolean[] {false, true}) {
				String path = (slim ? "slim/" : "wide/") + n;
				ClientAsset.Texture body = new ClientAsset.ResourceTexture(Identifier.withDefaultNamespace("entity/player/" + path));
				out.add(new Builtin(path, label + (slim ? " (slim)" : " (classic)"), new PlayerSkin(body, null, null, slim ? PlayerModelType.SLIM : PlayerModelType.WIDE, true)));
			}
		}
		return List.copyOf(out);
	}

	static @Nullable Builtin builtin(String path) {
		for (Builtin b : BUILTINS) if (b.path().equals(path)) return b;
		return null;
	}

	/** PlayerInfo.getSkin: dress a local profile in its chosen skin and cape. Anyone else is left as they are. */
	public static PlayerSkin dress(String name, PlayerSkin skin) {
		Profile p = Profile.loaded(name);
		return p == null ? skin : wear(Look.of(p), skin);
	}

	/**
	 * A look as it would appear, for previews, on a player called name with this UUID. An account's skin is looked up (null until it arrives, then the
	 * default skin for id stands in); everything else is local.
	 */
	static PlayerSkin preview(Look look, java.util.UUID id, String name) {
		PlayerSkin base = net.minecraft.client.resources.DefaultPlayerSkin.get(id);
		if (Profile.SKIN_ACCOUNT.equals(look.skinFrom())) {
			String account = look.skinAccount().isBlank() ? name : look.skinAccount().trim();
			if (account.isBlank()) account = null;
			PlayerSkin found = account != null ? accountSkin(account) : null;
			if (found != null) base = found;
		}
		return wear(look, base);
	}

	/** base, with a look's own skin (a picture or a built-in one) and cape put on it. */
	private static PlayerSkin wear(Look look, PlayerSkin base) {
		ClientAsset.Texture body = base.body();
		PlayerModelType model = base.model();
		if (Profile.SKIN_FILE.equals(look.skinFrom()) && !look.skinFile().isEmpty()) {
			ClientAsset.Texture picture = skinPicture(look.skinFile());
			if (picture != null) {
				body = picture;
				model = look.slim() ? PlayerModelType.SLIM : PlayerModelType.WIDE;
			}
		} else if (Profile.SKIN_BUILTIN.equals(look.skinFrom())) {
			Builtin b = builtin(look.skinFile());
			if (b != null) {
				body = b.skin().body();
				model = b.skin().model();
			}
		}
		ClientAsset.Texture cape = base.cape(), elytra = base.elytra();
		if (Profile.CAPE_NONE.equals(look.cape())) {
			cape = null;
			elytra = null;
		} else if (!Profile.CAPE_ACCOUNT.equals(look.cape())) {
			ClientAsset.Texture chosen = capeTexture(look.cape());
			if (chosen != null) {
				cape = chosen;
				elytra = null; // elytra wear the cape's pattern, as with a real cape
			}
		}
		if (body == base.body() && model == base.model() && cape == base.cape() && elytra == base.elytra()) return base;
		return new PlayerSkin(body, cape, elytra, model, base.secure());
	}

	/** Account skins for previews, by lowercase name; empty when there's no such account. */
	private static final Map<String, Optional<PlayerSkin>> ACCOUNT_SKINS = new HashMap<>();

	private static @Nullable PlayerSkin accountSkin(String name) {
		String key = name.toLowerCase(Locale.ROOT);
		Optional<PlayerSkin> done = ACCOUNT_SKINS.get(key);
		if (done != null) return done.orElse(null);
		if (!LOADING.add("account:" + key)) return null;
		Minecraft mc = Minecraft.getInstance();
		Skins.fetch(name).thenCompose(v -> {
			var props = Skins.found(name);
			if (props == null || props.isEmpty()) return java.util.concurrent.CompletableFuture.completedFuture(Optional.<PlayerSkin>empty());
			return mc.getSkinManager().get(new com.mojang.authlib.GameProfile(net.minecraft.core.UUIDUtil.createOfflinePlayerUUID(name), name, props));
		}).whenCompleteAsync((skin, error) -> {
			LOADING.remove("account:" + key);
			ACCOUNT_SKINS.put(key, skin != null ? skin : Optional.empty());
		}, mc);
		return null;
	}

	static @Nullable Cape cape(String hash) {
		for (Cape c : CAPES) if (c.hash().equals(hash)) return c;
		return null;
	}

	static String capeLabel(String value) {
		if (Profile.CAPE_ACCOUNT.equals(value)) return "Account's own";
		if (Profile.CAPE_NONE.equals(value)) return "None";
		Cape c = cape(value);
		return c != null ? c.name() : "None";
	}

	/** Skin pictures in the folder, by file name. */
	static List<String> skinFiles() {
		try {
			Files.createDirectories(SKINS);
			try (Stream<Path> files = Files.list(SKINS)) {
				return files.map(f -> f.getFileName().toString()).filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".png")).sorted().toList();
			}
		} catch (IOException e) {
			Split.LOG.warn("Couldn't list {}", SKINS, e);
			return List.of();
		}
	}

	/** Load pictures afresh, after someone has added or edited one. */
	static void forget() {
		LOADED.keySet().removeIf(k -> k.startsWith("skin:"));
		generation++;
	}

	private static ClientAsset.@Nullable Texture skinPicture(String file) {
		Optional<ClientAsset.Texture> done = LOADED.get("skin:" + file);
		if (done != null) return done.orElse(null); // this runs for every player drawn, every frame: skip the disk
		Path path = SKINS.resolve(file).normalize();
		if (!path.startsWith(SKINS) || !Files.isRegularFile(path)) { // a hand-edited "../" name, or a picture since removed
			LOADED.put("skin:" + file, Optional.empty()); // until the folder is looked at again (forget)
			return null;
		}
		return texture("skin:" + file, "skins/" + generation + "/" + safe(file), path, "https://textures.minecraft.net/texture/none", true);
	}

	private static ClientAsset.@Nullable Texture capeTexture(String hash) {
		if (cape(hash) == null) return null; // only the official ones, so the URL is always Mojang's
		return texture("cape:" + hash, "capes/" + hash, CAPE_CACHE.resolve(hash + ".png"), "https://textures.minecraft.net/texture/" + hash, false);
	}

	/**
	 * A texture, or null until it's ready. Minecraft's own skin downloader does the work: it reads the file
	 * if it exists (a picture, or a cape fetched before), downloads it otherwise, and fixes up old 64x32 skins.
	 */
	private static ClientAsset.@Nullable Texture texture(String key, String path, Path file, String url, boolean skin) {
		Optional<ClientAsset.Texture> done = LOADED.get(key);
		if (done != null) return done.orElse(null);
		if (!LOADING.add(key)) return null;
		Minecraft mc = Minecraft.getInstance();
		if (downloader == null) downloader = new SkinTextureDownloader(Proxy.NO_PROXY, mc.getTextureManager(), mc);
		try {
			Files.createDirectories(file.getParent());
		} catch (IOException ignored) {
			// the download reports it
		}
		downloader.downloadAndRegisterSkin(Identifier.fromNamespaceAndPath("splitscreen", path), file, url, skin).whenCompleteAsync((texture, error) -> {
			LOADING.remove(key);
			if (error != null) Split.LOG.warn("Couldn't load {} for splitscreen", file, error);
			LOADED.put(key, Optional.ofNullable(error == null ? texture : null));
		}, mc);
		return null;
	}

	/** A file name as a texture path: lowercase letters, digits and underscores. */
	private static String safe(String name) {
		return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
	}
}

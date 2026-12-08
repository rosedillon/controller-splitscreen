package dev.splitscreen;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.authlib.services.ProfileResult;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.server.Services;
import net.minecraft.util.Util;

/**
 * Extra players are offline profiles, so by default they get a random default skin. If a profile's
 * name is a real Minecraft account, borrow that account's skin, cape and arm model: Mojang's signed
 * "textures" property, looked up before connecting and attached to the profile as the integrated
 * server logs the player in (ServerLoginMixin). Everyone sees it, LAN friends included.
 */
public final class Skins {
	private static final long TIMEOUT_SECONDS = 5;
	/** Lowercase name to that account's properties (EMPTY: no such account, or the lookup failed). Kept for the session. */
	private static final Map<String, PropertyMap> FOUND = new ConcurrentHashMap<>();

	/** Lowercase profile name to the lowercase account its skin comes from ("" for none). Set as players join. */
	private static final Map<String, String> SOURCE = new ConcurrentHashMap<>();
	/** Lowercase profile name to the UUID its key gives it, so a renamed profile keeps its inventory. */
	private static final Map<String, java.util.UUID> IDS = new ConcurrentHashMap<>();

	private Skins() {}

	/** Get a profile's skin ready before it logs in: remember which account it borrows from, and look that up. */
	static CompletableFuture<Void> prepare(Profile p) {
		String account = p.skinAccountName();
		SOURCE.put(p.name.toLowerCase(Locale.ROOT), account != null ? account.toLowerCase(Locale.ROOT) : "");
		if (p.local()) IDS.put(p.name.toLowerCase(Locale.ROOT), p.id());
		return account != null ? fetch(account) : CompletableFuture.completedFuture(null);
	}

	/** An account's textures once looked up, or null. */
	static @org.jspecify.annotations.Nullable PropertyMap found(String name) {
		return FOUND.get(name.toLowerCase(Locale.ROOT));
	}

	/** Looks up the account's textures, or finishes straight away if already known. Never fails. */
	static CompletableFuture<Void> fetch(String name) {
		String key = name.toLowerCase(Locale.ROOT);
		if (FOUND.containsKey(key)) return CompletableFuture.completedFuture(null);
		Services services = Minecraft.getInstance().services();
		// Only a finished lookup is remembered: a timeout or an error (offline, say) tries again next join.
		return CompletableFuture.runAsync(() -> FOUND.put(key, lookup(services, name)), Util.nonCriticalIoPool())
			.exceptionally(e -> {
				Split.LOG.warn("Couldn't look up a skin for {}: {}", name, e.getCause() != null ? e.getCause() : e); // offline, say
				return null;
			})
			.completeOnTimeout(null, TIMEOUT_SECONDS, TimeUnit.SECONDS);
	}

	private static PropertyMap lookup(Services services, String name) {
		java.util.Optional<com.mojang.authlib.services.response.NameAndId> id;
		try {
			id = services.profileRepository().findProfileByName(name);
		} catch (RuntimeException e) {
			if (notFound(e)) return PropertyMap.EMPTY; // Mojang answers "no such account" with a 404 now
			throw e;
		}
		if (id.isEmpty()) return PropertyMap.EMPTY; // not a real account: keep the default skin
		ProfileResult result = services.sessionService().fetchProfile(id.get().id(), true);
		if (result == null || !result.profile().properties().containsKey("textures")) return PropertyMap.EMPTY;
		Split.LOG.info("Using {}'s skin for splitscreen profile {}", result.profile().name(), name);
		return result.profile().properties();
	}

	private static boolean notFound(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof com.mojang.authlib.exceptions.MinecraftClientHttpException h && h.getStatus() == 404) return true;
		}
		return false;
	}

	/** Server thread, at login: the profile with its own UUID and the borrowed textures, or unchanged. */
	public static GameProfile apply(GameProfile profile) {
		String key = profile.name().toLowerCase(Locale.ROOT);
		boolean signedIn = !profile.properties().isEmpty(); // a real account (player 1) has its own skin already
		java.util.UUID id = IDS.get(key);
		if (id != null && !signedIn && !id.equals(profile.id())) profile = new GameProfile(id, profile.name(), profile.properties());
		String source = SOURCE.get(key);
		if (source == null) source = signedIn ? null : key; // not a local profile: only offline players borrow by name
		if (source == null) return profile;
		if (source.isEmpty()) return signedIn ? new GameProfile(profile.id(), profile.name(), PropertyMap.EMPTY) : profile; // picture or default skin
		if (source.equals(key) && signedIn) return profile;
		PropertyMap props = FOUND.get(source);
		if (props == null || props.isEmpty()) return profile;
		return new GameProfile(profile.id(), profile.name(), props);
	}
}

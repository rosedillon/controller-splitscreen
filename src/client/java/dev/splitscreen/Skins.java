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

	private Skins() {}

	/** Looks up the account's textures, or finishes straight away if already known. Never fails. */
	static CompletableFuture<Void> fetch(String name) {
		String key = name.toLowerCase(Locale.ROOT);
		if (FOUND.containsKey(key)) return CompletableFuture.completedFuture(null);
		Services services = Minecraft.getInstance().services();
		// Only a finished lookup is remembered: a timeout or an error (offline, say) tries again next join.
		return CompletableFuture.runAsync(() -> FOUND.put(key, lookup(services, name)), Util.nonCriticalIoPool())
			.exceptionally(e -> {
				Split.LOG.warn("Couldn't look up a skin for {}", name, e);
				return null;
			})
			.completeOnTimeout(null, TIMEOUT_SECONDS, TimeUnit.SECONDS);
	}

	private static PropertyMap lookup(Services services, String name) {
		var id = services.profileRepository().findProfileByName(name);
		if (id.isEmpty()) return PropertyMap.EMPTY; // not a real account: keep the default skin
		ProfileResult result = services.sessionService().fetchProfile(id.get().id(), true);
		if (result == null || !result.profile().properties().containsKey("textures")) return PropertyMap.EMPTY;
		Split.LOG.info("Using {}'s skin for splitscreen profile {}", result.profile().name(), name);
		return result.profile().properties();
	}

	/** Server thread, at login: the profile with the borrowed textures, or unchanged. */
	public static GameProfile apply(GameProfile profile) {
		if (!profile.properties().isEmpty()) return profile; // a real signed-in account (player 1) has its own
		PropertyMap props = FOUND.get(profile.name().toLowerCase(Locale.ROOT));
		if (props == null || props.isEmpty()) return profile;
		return new GameProfile(profile.id(), profile.name(), props);
	}
}

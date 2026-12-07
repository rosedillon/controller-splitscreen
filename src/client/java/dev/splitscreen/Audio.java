package dev.splitscreen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sound for every player through one set of speakers. Each player's world copy plays its own sounds
 * (so player 2 hears their own footsteps, hits and menus), a sound that two copies both play is kept
 * once, and every positional sound is heard from the nearest local player's ears rather than player 1's.
 */
public final class Audio {
	private record Played(Identifier id, @Nullable ResourceKey<Level> dimension, double x, double y, double z, int slot, long tick) {}

	private static final ArrayDeque<Played> RECENT = new ArrayDeque<>();
	/** Which extra player started each sound still around. */
	private static final Map<SoundInstance, Ctx> OWNERS = new WeakHashMap<>();
	static int dropped, moved;

	private Audio() {}

	/** SoundManager.play and queueTickingSound: remember sounds an extra player starts. */
	public static void started(SoundInstance s) {
		if (Split.inExtra()) OWNERS.put(s, Split.current());
	}

	/**
	 * A player left: stop the sounds their world started. Looping ones (a minecart's rumble) only stop
	 * when their entity is removed, which never happens to a world that's just dropped, and while they
	 * play they keep that whole world in memory. Vanilla stops every sound on leaving a world; we can't,
	 * since player 1 is still playing.
	 */
	static void stopAll(Ctx c) {
		var sounds = Minecraft.getInstance().getSoundManager();
		for (var e : new ArrayList<>(OWNERS.entrySet())) {
			if (e.getValue() != c) continue;
			sounds.stop(e.getKey());
			OWNERS.remove(e.getKey());
		}
	}

	/** SoundManager.play: true if another local player played this same sound in the same spot just now. */
	public static boolean duplicate(SoundInstance s) {
		if (!Split.active()) return false;
		long now = Split.ticks();
		while (!RECENT.isEmpty() && RECENT.peekFirst().tick() < now - 3) RECENT.removeFirst();
		int slot = Split.current().slot;
		var level = Minecraft.getInstance().level;
		ResourceKey<Level> dimension = level != null ? level.dimension() : null;
		for (Played p : RECENT) {
			double dx = p.x() - s.getX(), dy = p.y() - s.getY(), dz = p.z() - s.getZ();
			// Same coordinates in another dimension are a different place.
			if (p.slot() != slot && Objects.equals(p.dimension(), dimension) && p.id().equals(s.getIdentifier()) && dx * dx + dy * dy + dz * dz < 2.25) {
				dropped++;
				return true;
			}
		}
		RECENT.addLast(new Played(s.getIdentifier(), dimension, s.getX(), s.getY(), s.getZ(), slot, now));
		return false;
	}

	/**
	 * SoundEngine, where it places a sound: move it so that, from player 1's camera (the only listener),
	 * it sits where it is relative to the nearest local player, turned so their left is the speakers' left.
	 */
	public static Vec3 relocate(SoundInstance s, Vec3 pos, Vec3 listener) {
		if (!Split.active() || s.isRelative() || s.getAttenuation() == SoundInstance.Attenuation.NONE) return pos;
		LocalPlayer p1 = Split.playerOf(Split.P1), nearest = null;
		// Only players in the dimension the sound is playing in: the same coordinates in the Nether are somewhere else.
		Ctx source = OWNERS.getOrDefault(s, Split.P1);
		LocalPlayer sourcePlayer = Split.playerOf(source);
		ResourceKey<Level> dimension = sourcePlayer != null ? sourcePlayer.level().dimension() : null;
		double best = Double.MAX_VALUE;
		for (Ctx c : Split.all()) {
			LocalPlayer player = Split.playerOf(c);
			if (player == null || (dimension != null && !player.level().dimension().equals(dimension))) continue;
			double d = player.getEyePosition().distanceToSqr(pos);
			if (d < best) {
				best = d;
				nearest = player;
			}
		}
		if (p1 == null || nearest == null || nearest == p1) return pos;
		moved++;
		Vec3 off = pos.subtract(nearest.getEyePosition());
		double a = Math.toRadians(p1.getYRot() - nearest.getYRot()), cos = Math.cos(a), sin = Math.sin(a);
		return listener.add(off.x * cos - off.z * sin, off.y, off.x * sin + off.z * cos);
	}
}

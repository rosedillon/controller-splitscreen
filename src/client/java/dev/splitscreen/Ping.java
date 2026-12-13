package dev.splitscreen;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * "Over here": a marker on whatever a player is looking at, shown in every player's view in their colour with how
 * far away it is, for ten seconds. Off screen or behind you, it waits at the edge of the view on the side it's on.
 */
final class Ping {
	/** Each seat's colour: blue, red, green, yellow. */
	static final int[] COLOURS = {0xFF5B9BFF, 0xFFFF5555, 0xFF55DD55, 0xFFFFD84A};
	private static final int REACH = 128, LASTS = 200;

	private record Mark(Vec3 at, ResourceKey<Level> dimension, String name, int colour, long until) {}

	/** One per seat: a new ping moves the old one. */
	private static final Map<Integer, Mark> MARKS = new HashMap<>();

	private Ping() {}

	/** The quick wheel's Ping, with c current. */
	static void drop(Ctx c) {
		Minecraft mc = Minecraft.getInstance();
		var player = mc.player;
		if (player == null) return;
		HitResult hit = player.pick(REACH, 1F, false);
		Vec3 eye = player.getEyePosition(), end = eye.add(player.getViewVector(1F).scale(REACH));
		Vec3 at = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
		// A mob or player in front of the block wins: "look at this creeper".
		var mob = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player, eye, at,
			player.getBoundingBox().expandTowards(at.subtract(eye)).inflate(1), e -> !e.isSpectator() && e.isPickable(), eye.distanceToSqr(at));
		if (mob != null) at = mob.getEntity().position().add(0, mob.getEntity().getBbHeight(), 0);
		MARKS.put(c.slot, new Mark(at, player.level().dimension(), c.name(), COLOURS[c.slot % 4], Split.ticks() + LASTS));
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.5F, 0.6F));
		for (Ctx other : Split.all()) {
			if (other != c && other.pad != null && other.onPad() && other.profile().rumble) other.pad.rumble(0.15F, 0.3F, 120); // a nudge: look
		}
	}

	/** Every live ping in this view, from Gfx.hud. */
	static void draw(GuiGraphicsExtractor g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || MARKS.isEmpty()) return;
		MARKS.values().removeIf(m -> m.until() < Split.ticks());
		Font font = mc.font;
		for (Mark m : MARKS.values()) {
			if (!m.dimension().equals(mc.player.level().dimension())) continue;
			Vec3 p = mc.gameRenderer.projectPointToScreen(m.at());
			double nx = p.x, ny = p.y;
			boolean behind = p.z > 1;
			if (behind) { // the projection mirrors points behind the camera
				nx = -nx;
				ny = -ny;
			}
			boolean off = behind || Math.abs(nx) > 1 || Math.abs(ny) > 1;
			if (off) { // pin it to the edge, in the direction it lies
				double scale = Math.max(Math.abs(nx), Math.abs(ny));
				if (behind && scale < 1e-6) ny = -1;
				else {
					nx /= scale;
					ny /= scale;
				}
			}
			int margin = 12;
			int x = (int) Math.clamp((nx + 1) / 2 * width, margin, width - margin), y = (int) Math.clamp((1 - ny) / 2 * height, margin, height - margin - 10);
			String label = m.name() + " " + (int) Math.round(mc.player.position().distanceTo(m.at())) + "m";
			// A diamond in the player's colour with a dark rim, and their name and the distance under it.
			diamond(g, x, y, 6, 0xFF000000);
			diamond(g, x, y, 5, m.colour());
			int w = font.width(label), lx = Math.clamp(x - w / 2, 3, Math.max(3, width - w - 3)); // kept inside the view at its edges
			g.fill(lx - 2, y + 8, lx + w + 2, y + 18, 0x90000000);
			g.text(font, label, lx, y + 9, m.colour());
		}
	}

	private static void diamond(GuiGraphicsExtractor g, int x, int y, int r, int colour) {
		for (int dy = -r; dy <= r; dy++) {
			int half = r - Math.abs(dy);
			g.fill(x - half, y + dy, x + half + 1, y + dy + 1, colour);
		}
	}
}

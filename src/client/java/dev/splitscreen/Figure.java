package dev.splitscreen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A standing player figure in a box, drawn by the game's own player renderer, so capes and slim arms come out right. */
public final class Figure {
	/** Figures that can be on screen at once (see GuiRendererMixin). */
	public static final int SLOTS = 6;
	/** Which renderer slot each figure drawn this frame uses, by its render state. */
	private static final java.util.Map<net.minecraft.client.renderer.entity.state.EntityRenderState, Integer> SLOT_OF = new java.util.WeakHashMap<>();

	private Figure() {}

	public static int slotOf(net.minecraft.client.renderer.entity.state.EntityRenderState state) {
		Integer slot = SLOT_OF.get(state);
		return slot != null ? slot : -1;
	}

	/**
	 * slot keeps figures shown together apart: give each one on a screen a different number below SLOTS. yaw is degrees turned from facing the viewer (180 shows the back); time drives the idle sway and the cape,
	 * in ticks.
	 */
	static void draw(GuiGraphicsExtractor g, int slot, PlayerSkin skin, int x0, int y0, int x1, int y1, float yaw, float time) {
		AvatarRenderState s = new AvatarRenderState();
		SLOT_OF.put(s, Math.floorMod(slot, SLOTS));
		s.entityType = EntityTypes.PLAYER;
		s.skin = skin;
		s.boundingBoxWidth = 0.6F;
		s.boundingBoxHeight = 1.8F;
		s.eyeHeight = 1.62F;
		s.bodyRot = 180F + yaw;
		s.ageInTicks = time;
		s.capeLean = 4F + (float) Math.sin(time * 0.08F) * 2F; // a gentle flutter
		s.capeFlap = 0F;
		float size = (y1 - y0) / 2.25F;
		Quaternionf tilt = new Quaternionf().rotateX((float) Math.toRadians(-6));
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
		g.entity(s, size, new Vector3f(0, 0.9F + 0.06F, 0), rotation, tilt, x0, y0, x1, y1);
	}
}

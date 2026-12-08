package dev.splitscreen;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The quick wheel, painted as Minecraft pixel art at the GUI's own pixel size: n window-grey segments around a
 * round centre, each with the black rim and light-and-shade bevel of an inventory window. The selected segment
 * gets a white rim, like a highlighted button.
 */
final class Wheel {
	static final float INNER = 0.42F;
	private static final Map<String, Identifier> MADE = new HashMap<>();

	private Wheel() {}

	/** The wheel, size gui pixels across, with one segment selected. */
	static Identifier texture(int n, int size, int selected) {
		String key = n + "x" + size + "s" + selected;
		Identifier id = MADE.get(key);
		if (id != null) return id;
		NativeImage image = new NativeImage(size, size, true);
		paint(image, n, size, selected);
		id = Identifier.fromNamespaceAndPath("splitscreen", "wheel/" + key.toLowerCase(java.util.Locale.ROOT));
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "splitscreen wheel", image));
		if (MADE.size() > 64) forget(); // a long session through many window sizes
		MADE.put(key, id);
		return id;
	}

	private static void forget() {
		for (Identifier id : MADE.values()) Minecraft.getInstance().getTextureManager().release(id);
		MADE.clear();
	}

	private static final int BLACK = 0xFF000000, WHITE = 0xFFFFFFFF;

	private static void paint(NativeImage image, int n, int size, int selected) {
		float c = size / 2F, outer = c - 0.5F, inner = outer * INNER, gap = 2F;
		float disc = inner - gap - 1;
		double step = 2 * Math.PI / n;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				float dx = x + 0.5F - c, dy = y + 0.5F - c;
				float r = (float) Math.sqrt(dx * dx + dy * dy);
				int argb = 0;
				if (r <= disc) { // the centre, where the label goes: a round window
					argb = shade(disc - r, dx / r, dy / r, false);
				} else if (r >= inner && r <= outer) {
					double a = Math.atan2(dx, -dy); // 0 at the top, clockwise
					if (a < 0) a += 2 * Math.PI;
					int k = Math.floorMod((int) Math.floor((a + step / 2) / step), n);
					double d = a - k * step;
					if (d > Math.PI) d -= 2 * Math.PI;
					if (d < -Math.PI) d += 2 * Math.PI;
					float side = (float) ((step / 2 - Math.abs(d)) * r) - gap / 2; // pixels in from the segment's sides
					float out = outer - r, in = r - inner;
					if (side >= 0) {
						// Which edge is nearest decides the bevel: the way out of the segment across it.
						float nx, ny, dist;
						if (out <= in && out <= side) {
							dist = out;
							nx = dx / r;
							ny = dy / r;
						} else if (in <= side) {
							dist = in;
							nx = -dx / r;
							ny = -dy / r;
						} else {
							dist = side;
							double edgeAngle = k * step + Math.signum(d) * step / 2;
							float sgn = (float) Math.signum(d);
							nx = (float) Math.cos(edgeAngle) * sgn;
							ny = (float) Math.sin(edgeAngle) * sgn;
						}
						argb = shade(dist, nx, ny, k == selected);
					}
				}
				image.setPixel(x, y, argb);
			}
		}
	}

	/** One pixel of a window, dist pixels in from its edge, whose way out across that edge is (nx, ny). */
	private static int shade(float dist, float nx, float ny, boolean lit) {
		if (dist < 1) return lit ? WHITE : BLACK;
		if (dist < 3) return nx + ny < 0 ? Gfx.LIGHT : Gfx.SHADE; // light comes from the top left
		return lit ? 0xFFDADADA : Gfx.PANEL;
	}
}

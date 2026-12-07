package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.splitscreen.Split;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;

/**
 * TVs crop the edges of the picture (overscan), which can cut off the hotbar. The bottom of the HUD
 * (hotbar, hearts, food, XP, the action bar and chat) is drawn a little higher, by the "HUD height"
 * setting. The crosshair and everything else stays put.
 */
@Mixin(Hud.class)
abstract class HudLiftMixin {
	@WrapMethod(method = {"extractHotbarAndDecorations", "extractOverlayMessage", "extractChat"})
	private void ss$lift(GuiGraphicsExtractor g, DeltaTracker delta, Operation<Void> original) {
		int lift = Split.hudLift();
		if (lift == 0) {
			original.call(g, delta);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(0, -lift);
		try {
			original.call(g, delta);
		} finally {
			g.pose().popMatrix();
		}
	}
}

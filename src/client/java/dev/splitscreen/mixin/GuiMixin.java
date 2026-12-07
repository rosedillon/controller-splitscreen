package dev.splitscreen.mixin;

import dev.splitscreen.Split;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drawn on top of each player's screen: their name tag, the join prompt, and their controller cursor. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private GuiRenderState guiRenderState;

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void ss$overlay(DeltaTracker delta, boolean shouldRenderLevel, boolean resourcesLoaded, CallbackInfo ci) {
		var c = Split.current();
		var screen = ((Gui) (Object) this).screen();
		int x = (int) c.cursorX, y = (int) c.cursorY;
		GuiGraphicsExtractor g = new GuiGraphicsExtractor(this.minecraft, this.guiRenderState, x, y);
		g.nextStratum();
		Split.drawOverlay(g, screen);
	}
}

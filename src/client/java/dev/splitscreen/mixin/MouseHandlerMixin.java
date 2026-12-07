package dev.splitscreen.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.splitscreen.Ctx;
import dev.splitscreen.Split;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Menus see the current player's controller cursor; touching the real mouse hands control back to it. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Inject(method = "getScaledXPos(Lcom/mojang/blaze3d/platform/Window;)D", at = @At("HEAD"), cancellable = true)
	private void ss$cursorX(Window window, CallbackInfoReturnable<Double> cir) {
		Ctx c = Split.current();
		if (c.cursorOn) cir.setReturnValue(c.cursorX);
		else if (Split.inExtra()) cir.setReturnValue(-1000.0); // extra players have no mouse: don't let player 1's hover their menus
	}

	@Inject(method = "getScaledYPos(Lcom/mojang/blaze3d/platform/Window;)D", at = @At("HEAD"), cancellable = true)
	private void ss$cursorY(Window window, CallbackInfoReturnable<Double> cir) {
		Ctx c = Split.current();
		if (c.cursorOn) cir.setReturnValue(c.cursorY);
		else if (Split.inExtra()) cir.setReturnValue(-1000.0);
	}

	// The OS mouse belongs to player 1. Extra players' menus (and the pause menu's own
	// "Back to Game", which grabs directly) must not grab or free it.
	@Inject(method = {"grabMouse", "releaseMouse"}, at = @At("HEAD"), cancellable = true)
	private void ss$notYourMouse(CallbackInfo ci) {
		if (Split.inExtra()) ci.cancel();
	}

	@Inject(method = "onMove", at = @At("HEAD"))
	private void ss$mouseMoved(long handle, double x, double y, double xrel, double yrel, CallbackInfo ci) {
		Split.mouseMoved();
	}
}

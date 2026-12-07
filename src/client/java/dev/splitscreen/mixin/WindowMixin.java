package dev.splitscreen.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.splitscreen.Ctx;
import dev.splitscreen.Split;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While splitscreen is on, the "window" each player sees is its own viewport. */
@Mixin(Window.class)
abstract class WindowMixin {
	@Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
	private void ss$width(CallbackInfoReturnable<Integer> cir) {
		Ctx.View v = Split.view();
		if (v != null) cir.setReturnValue(v.w());
	}

	@Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
	private void ss$height(CallbackInfoReturnable<Integer> cir) {
		Ctx.View v = Split.view();
		if (v != null) cir.setReturnValue(v.h());
	}

	@Inject(method = "getScreenWidth", at = @At("HEAD"), cancellable = true)
	private void ss$screenWidth(CallbackInfoReturnable<Integer> cir) {
		Ctx.View v = Split.view();
		if (v != null) cir.setReturnValue(v.screenW());
	}

	@Inject(method = "getScreenHeight", at = @At("HEAD"), cancellable = true)
	private void ss$screenHeight(CallbackInfoReturnable<Integer> cir) {
		Ctx.View v = Split.view();
		if (v != null) cir.setReturnValue(v.screenH());
	}

	@Inject(method = "getGuiScaledWidth", at = @At("HEAD"), cancellable = true)
	private void ss$guiWidth(CallbackInfoReturnable<Integer> cir) {
		Ctx.View v = Split.view();
		if (v != null) cir.setReturnValue(v.guiW());
	}

	@Inject(method = "getGuiScaledHeight", at = @At("HEAD"), cancellable = true)
	private void ss$guiHeight(CallbackInfoReturnable<Integer> cir) {
		Ctx.View v = Split.view();
		if (v != null) cir.setReturnValue(v.guiH());
	}

	@Inject(method = "getGuiScale", at = @At("HEAD"), cancellable = true)
	private void ss$guiScale(CallbackInfoReturnable<Integer> cir) {
		Ctx.View v = Split.view();
		if (v != null) cir.setReturnValue(v.guiScale());
	}
}

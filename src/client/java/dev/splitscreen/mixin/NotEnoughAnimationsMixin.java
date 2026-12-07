package dev.splitscreen.mixin;

import dev.splitscreen.Split;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Not Enough Animations smooths arms, legs and body turns against its own tick clock, which it advances
 * every time a ClientLevel ticks. Each extra player has their own level, so with two players the clock ran
 * at double speed and the smoothing snapped once a tick instead of gliding. Only player 1's tick counts.
 * Does nothing when Not Enough Animations isn't installed.
 */
@Pseudo
@Mixin(targets = "dev.tr7zw.notenoughanimations.logic.PlayerTransformer", remap = false)
abstract class NotEnoughAnimationsMixin {
	@Inject(method = "nextTick", at = @At("HEAD"), cancellable = true, require = 0)
	private void ss$oncePerTick(CallbackInfo ci) {
		if (Split.inExtra()) ci.cancel();
	}
}

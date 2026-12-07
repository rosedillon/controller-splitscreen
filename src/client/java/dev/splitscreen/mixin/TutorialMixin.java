package dev.splitscreen.mixin;

import dev.splitscreen.Split;
import net.minecraft.client.tutorial.Tutorial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The tutorial is one shared object and player 1's (it lives in options.txt). Extra players feeding it
 * would advance player 1's steps, tick it once more per player, and pop its toasts in the wrong view.
 */
@Mixin(Tutorial.class)
abstract class TutorialMixin {
	@Inject(method = {"onInput", "onMouse", "onLookAt", "onDestroyBlock", "onOpenInventory", "onGetItem", "onInventoryAction", "tick"}, at = @At("HEAD"), cancellable = true)
	private void ss$player1Only(CallbackInfo ci) {
		if (Split.inExtra()) ci.cancel();
	}
}

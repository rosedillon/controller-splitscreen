package dev.splitscreen.mixin;

import dev.splitscreen.Audio;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.resources.sounds.TickableSoundInstance;

/** Every player's world copy plays sounds; a sound two of them play at once is only kept once. */
@Mixin(SoundManager.class)
abstract class SoundManagerMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void ss$dedupe(SoundInstance instance, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (Audio.duplicate(instance)) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		else {
			Audio.started(instance);
			Audio.felt(instance);
		}
	}

	@Inject(method = "queueTickingSound", at = @At("HEAD"))
	private void ss$track(TickableSoundInstance instance, CallbackInfo ci) {
		Audio.started(instance);
	}
}

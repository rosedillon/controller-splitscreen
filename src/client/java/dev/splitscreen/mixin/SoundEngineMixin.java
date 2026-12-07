package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.audio.ListenerTransform;
import dev.splitscreen.Audio;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Sounds near another local player are heard as if from that player's ears. */
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
	@Shadow
	public abstract ListenerTransform getListenerTransform();

	@ModifyExpressionValue(method = "play", at = @At(value = "NEW", target = "net/minecraft/world/phys/Vec3"))
	private Vec3 ss$place(Vec3 pos, @Local(argsOnly = true) SoundInstance instance) {
		return Audio.relocate(instance, pos, this.getListenerTransform().position());
	}

	@ModifyExpressionValue(method = "tickInGameSound", at = @At(value = "NEW", target = "net/minecraft/world/phys/Vec3"))
	private Vec3 ss$follow(Vec3 pos, @Local TickableSoundInstance instance) {
		return Audio.relocate(instance, pos, this.getListenerTransform().position());
	}
}

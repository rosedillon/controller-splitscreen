package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.splitscreen.Split;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	// ---- tick: player 1 ticks as normal, then each extra player ticks again inside its own context ----

	@Inject(method = "tick", at = @At("HEAD"))
	private void ss$tickStart(CallbackInfo ci) {
		Split.onTickStart();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void ss$tickEnd(CallbackInfo ci) {
		Split.onTickEnd();
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/MusicManager;tick()V"))
	private void ss$musicOnce(MusicManager music, Operation<Void> original) {
		if (!Split.inExtra()) original.call(music);
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;tick(Z)V"))
	private void ss$soundOnce(SoundManager sound, boolean paused, Operation<Void> original) {
		if (!Split.inExtra()) original.call(sound, paused);
	}

	// ---- frame: extract and render every player into its own target, then present the tiled result ----

	@Inject(method = "renderFrame", at = @At("HEAD"), cancellable = true)
	private void ss$noNestedFrames(boolean advanceGameTime, CallbackInfo ci) {
		if (Split.inExtra()) ci.cancel(); // e.g. setScreenAndShow from an extra player's packet
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;update(Lnet/minecraft/client/DeltaTracker;)V"))
	private void ss$update(GameRenderer renderer, DeltaTracker delta, Operation<Void> original) {
		Split.updateCamera(original, renderer, delta);
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;extract(Lnet/minecraft/client/DeltaTracker;Z)V"))
	private void ss$extract(GameRenderer renderer, DeltaTracker delta, boolean advance, Operation<Void> original) {
		Split.extractAll(original, renderer, delta, advance);
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render()V"))
	private void ss$render(GameRenderer renderer, Operation<Void> original) {
		Split.renderAll(original, renderer);
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;blitFromTexture(Lcom/mojang/renderpearl/api/commands/CommandEncoder;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"))
	private void ss$present(GpuSurface surface, CommandEncoder encoder, GpuTextureView view, Operation<Void> original) {
		RenderTarget tiled = Split.presentTarget();
		original.call(surface, encoder, tiled != null && tiled.getColorTextureView() != null ? tiled.getColorTextureView() : view);
		Split.presented();
	}

	// ---- leaving: an extra player's disconnect must never take down player 1's world ----

	@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"), cancellable = true)
	private void ss$disconnect(CallbackInfo ci) {
		if (Split.inExtra()) {
			Split.current().leaving = true;
			ci.cancel();
		} else {
			Split.removeAll();
		}
	}

	@Inject(method = "disconnectFromWorld", at = @At("HEAD"), cancellable = true)
	private void ss$disconnectFromWorld(CallbackInfo ci) {
		if (Split.inExtra()) {
			Split.current().leaving = true;
			ci.cancel();
		}
	}

	@WrapOperation(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;stop()V"))
	private void ss$keepSound(SoundManager sound, Operation<Void> original) {
		if (!Split.inExtra()) original.call(sound);
	}

	// An extra player changing their own GUI scale re-lays out the views instead of resizing the real window.
	@Inject(method = "resizeGui", at = @At("HEAD"), cancellable = true)
	private void ss$resizeGui(CallbackInfo ci) {
		if (Split.inExtra()) {
			Split.relayout();
			ci.cancel();
		}
	}

	// Chat with friends only, and blocking, are about strangers: players on this couch are never hidden from each other.
	@Inject(method = {"isBlocked", "isFriendOnlyRestricted"}, at = @At("HEAD"), cancellable = true)
	private void ss$localPlayersChat(java.util.UUID id, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (Split.isLocalPlayer(id)) cir.setReturnValue(false);
	}

	// One player's pause menu pauses everyone with "Pause everyone" on, and no one otherwise.
	@WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;isPausing()Z"))
	private boolean ss$pause(Gui gui, Operation<Boolean> original) {
		return Split.pausing(original.call(gui));
	}
}

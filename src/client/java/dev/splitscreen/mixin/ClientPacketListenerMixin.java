package dev.splitscreen.mixin;

import dev.splitscreen.Split;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Chat signing keys belong to player 1's signed-in account. An extra player is an offline profile with
 * a different UUID, so sending player 1's key from their connection fails the server's signature check
 * ("Invalid signature for profile public key") and kicks them straight after joining. Extra players
 * get no chat session, like any offline player.
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Inject(method = "prepareKeyPair", at = @At("HEAD"), cancellable = true)
	private void ss$noKeyForExtras(CallbackInfo ci) {
		if (Split.isExtraConnection(((ListenerConnectionAccessor) this).ss$connection())) ci.cancel();
	}
}

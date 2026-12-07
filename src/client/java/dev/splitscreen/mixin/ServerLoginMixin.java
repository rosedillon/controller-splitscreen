package dev.splitscreen.mixin;

import com.mojang.authlib.GameProfile;
import dev.splitscreen.Skins;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** An offline player logging in to the integrated server gets the skin Skins found for their name, if any. */
@Mixin(ServerLoginPacketListenerImpl.class)
abstract class ServerLoginMixin {
	@ModifyArg(
		method = "handleHello",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerLoginPacketListenerImpl;startClientVerification(Lcom/mojang/authlib/GameProfile;)V")
	)
	private GameProfile ss$borrowSkin(GameProfile profile) {
		return Skins.apply(profile);
	}
}

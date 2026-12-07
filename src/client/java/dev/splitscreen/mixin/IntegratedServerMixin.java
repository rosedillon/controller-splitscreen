package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.UUIDUtil;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import dev.splitscreen.Split;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The server sets everyone's view distance from the render distance option, read on its own thread.
 * Render distance is per player, so that read could catch an extra player's value mid-swap and flip
 * the whole server between the two every few ticks. It follows player 1's only.
 */
@Mixin(IntegratedServer.class)
abstract class IntegratedServerMixin {
	@ModifyExpressionValue(method = "tickServer", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", ordinal = 0))
	private int ss$player1ViewDistance(int distance) {
		int p1 = Split.p1RenderDistance;
		return p1 > 0 ? Math.max(2, p1) : distance;
	}

	/** Hosting as a local profile (Split.p1Local): that profile owns the world, with its cheats and LAN controls. */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/server/IntegratedServer;setSingleplayerProfile(Lcom/mojang/authlib/GameProfile;)V"))
	private GameProfile ss$hostAs(GameProfile account) {
		String local = Split.p1Local();
		Split.hostingAs = local;
		Split.prepareHostSkin();
		return local != null ? UUIDUtil.createOfflineProfile(local) : account;
	}
}

package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.splitscreen.Split;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Player 1 logs in to the world they host as the local profile picked on the title screen, if any. */
@Mixin(Minecraft.class)
abstract class SingleplayerHelloMixin {
	@WrapOperation(method = "doWorldLoad", at = @At(value = "NEW", target = "net/minecraft/network/protocol/login/ServerboundHelloPacket"))
	private ServerboundHelloPacket ss$helloAs(String name, UUID id, Operation<ServerboundHelloPacket> original) {
		String local = Split.hostingAs;
		return local != null ? original.call(local, UUIDUtil.createOfflinePlayerUUID(local)) : original.call(name, id);
	}
}

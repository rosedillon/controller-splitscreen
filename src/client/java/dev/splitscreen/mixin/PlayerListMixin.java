package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.splitscreen.Split;
import java.util.UUID;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The world's owner loads the player data of whoever first hosted it (level.dat remembers their UUID).
 * Someone hosting as a local profile loads their own instead, so they never get the account's inventory.
 */
@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	@ModifyExpressionValue(method = "loadPlayerData", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/WorldData;getSinglePlayerUUID()Ljava/util/UUID;"))
	private UUID ss$ownData(UUID host) {
		return Split.hostingAs != null ? null : host;
	}
}

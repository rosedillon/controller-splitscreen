package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.splitscreen.Looks;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Local profiles wear their own skin picture and chosen cape, in every view. */
@Mixin(PlayerInfo.class)
abstract class PlayerInfoMixin {
	@ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
	private PlayerSkin ss$dress(PlayerSkin skin) {
		return Looks.dress(((PlayerInfo) (Object) this).getProfile().name(), skin);
	}
}

package dev.splitscreen.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers the world being played, for the title screen's Continue: every way into a world (opened or new) ends here. */
@Mixin(Minecraft.class)
abstract class WorldLoadMixin {
	@Inject(method = "doWorldLoad", at = @At("HEAD"))
	private void ss$remember(LevelStorageSource.LevelStorageAccess access, net.minecraft.server.packs.repository.PackRepository packs,
		net.minecraft.server.WorldStem stem, java.util.Optional<net.minecraft.world.level.gamerules.GameRules> rules, boolean fresh, CallbackInfo ci) {
		dev.splitscreen.Split.opening(access.getLevelId());
	}
}

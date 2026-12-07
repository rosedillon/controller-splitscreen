package dev.splitscreen.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.network.Connection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Accessor("rightClickDelay") int ss$rightClickDelay();
	@Accessor("rightClickDelay") void ss$setRightClickDelay(int value);
	@Accessor("missTime") int ss$missTime();
	@Accessor("missTime") void ss$setMissTime(int value);
	@Accessor("pendingConnection") @Nullable Connection ss$pendingConnection();
	@Accessor("pendingConnection") void ss$setPendingConnection(@Nullable Connection value);
	@Accessor("gui") @Mutable void ss$setGui(Gui value);
	@Accessor("gameRenderer") @Mutable void ss$setGameRenderer(GameRenderer value);
	@Accessor("levelRenderer") @Mutable void ss$setLevelRenderer(LevelRenderer value);
	@Accessor("levelExtractor") @Mutable void ss$setLevelExtractor(LevelExtractor value);
	@Accessor("particleEngine") @Mutable void ss$setParticleEngine(ParticleEngine value);
	@Accessor("user") @Mutable void ss$setUser(User value);
	@Invoker("updateLevelInEngines") void ss$updateLevelInEngines(@Nullable ClientLevel level, boolean stopSound);
	@Invoker("pick") void ss$pick(float partialTicks);
}

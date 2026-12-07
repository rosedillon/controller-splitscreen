package dev.splitscreen.mixin;

import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Maps a queued packet's listener back to its connection, and so to the player it belongs to. */
@Mixin({ClientCommonPacketListenerImpl.class, ClientHandshakePacketListenerImpl.class})
public interface ListenerConnectionAccessor {
	@Accessor("connection") Connection ss$connection();
}

package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.splitscreen.Ctx;
import dev.splitscreen.Split;
import net.minecraft.network.PacketListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Every queued packet is handled as the player whose connection received it. */
@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
abstract class PacketProcessorMixin {
	@Shadow @Final private PacketListener listener;

	@WrapMethod(method = "handle")
	private void ss$handleAsOwner(Operation<Void> original) {
		if (!(this.listener instanceof ListenerConnectionAccessor a)) {
			original.call(); // server-side listener (the integrated server shares this class): not ours
			return;
		}
		Ctx owner = Split.owner(a.ss$connection());
		if (owner != null) Split.run(owner, () -> original.call());
		// null: a player who already left; their late packets would otherwise land on player 1
	}
}

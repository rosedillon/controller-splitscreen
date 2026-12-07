package dev.splitscreen.mixin;

import dev.splitscreen.Split;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Left stick walks at the speed it is tilted, not the keyboard's all-or-nothing. */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void ss$analogMove(CallbackInfo ci) {
		float[] move = Split.analogMove();
		if (move != null) this.moveVector = new Vec2(move[0], move[1]);
	}
}

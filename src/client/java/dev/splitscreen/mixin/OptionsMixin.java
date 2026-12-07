package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.splitscreen.Split;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;

/** options.txt is player 1's. An extra player saving keeps their view options in their profile instead. */
@Mixin(Options.class)
abstract class OptionsMixin {
	@WrapMethod(method = "save")
	private void ss$save(Operation<Void> original) {
		Split.saveOptions(() -> original.call());
	}
}

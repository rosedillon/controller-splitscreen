package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.splitscreen.Controls;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * "Press Left Shift to dismount", tutorial toasts and the like name a key. For someone on a controller they
 * name the button instead, as that player has it bound.
 */
@Mixin(KeyMapping.class)
abstract class KeyNameMixin {
	@ModifyReturnValue(method = "getTranslatedKeyMessage", at = @At("RETURN"))
	private Component ss$buttonName(Component key) {
		Component button = Controls.buttonName((KeyMapping) (Object) this);
		return button != null ? button : key;
	}
}

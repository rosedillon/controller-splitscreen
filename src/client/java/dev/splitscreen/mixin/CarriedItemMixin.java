package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.splitscreen.Split;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;

/**
 * On a controller the pointer sits dead centre on a slot, and so would the item you're holding, hiding
 * the slot's own item. Hold it up and to the right instead, so both show as it moves from slot to slot.
 */
@Mixin(AbstractContainerScreen.class)
abstract class CarriedItemMixin {
	private static final int OFFSET = 6;

	@WrapMethod(method = "extractCarriedItem")
	private void ss$holdAside(GuiGraphicsExtractor g, int mouseX, int mouseY, Operation<Void> original) {
		if (Split.current().cursorOn) original.call(g, mouseX + OFFSET, mouseY - OFFSET);
		else original.call(g, mouseX, mouseY);
	}
}

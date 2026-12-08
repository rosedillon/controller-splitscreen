package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.splitscreen.Split;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;

/** While a console screen (crafting, trading...) is up, it stands in for the inventory window: only the dimmed world shows behind it. */
@Mixin(Screen.class)
abstract class ContainerHideMixin {
	@WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
	private void ss$hideUnderCrafting(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, Operation<Void> original) {
		Screen self = (Screen) (Object) this;
		if (self instanceof AbstractContainerScreen<?> && Split.current().inConsole()) {
			g.nextStratum();
			self.extractTransparentBackground(g);
			return;
		}
		original.call(g, mouseX, mouseY, a);
	}
}

package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.splitscreen.Split;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** One "Splitscreen..." button in the pause menu's own column, right under "Back to Game". */
@Mixin(PauseScreen.class)
abstract class PauseScreenMixin {
	@WrapOperation(
		method = "createPauseMenu",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;ILnet/minecraft/client/gui/layouts/LayoutSettings;)Lnet/minecraft/client/gui/layouts/LayoutElement;", ordinal = 0)
	)
	private LayoutElement ss$splitscreenButton(GridLayout.RowHelper rows, LayoutElement backToGame, int span, LayoutSettings settings, Operation<LayoutElement> original) {
		LayoutElement added = original.call(rows, backToGame, span, settings);
		rows.addChild(Split.menuButton((PauseScreen) (Object) this), 2);
		return added;
	}
}

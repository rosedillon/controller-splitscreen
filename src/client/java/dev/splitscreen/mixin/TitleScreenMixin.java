package dev.splitscreen.mixin;

import dev.splitscreen.Split;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Set up controllers before loading a world. */
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
	private TitleScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void ss$controllers(CallbackInfo ci) {
		this.addRenderableWidget(Split.controllersButton(this, 4, 4));
		this.addRenderableWidget(Split.whoButton(this, 4, 28));
		var resume = Split.continueButton(this);
		if (resume != null) {
			this.addRenderableWidget(resume);
			this.setInitialFocus(resume); // A on a controller starts it
		}
	}
}

package dev.splitscreen.mixin;

import dev.splitscreen.Split;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The layout switch and the controller manager, in the pause menu where mouse and controller players can both reach them. */
@Mixin(PauseScreen.class)
abstract class PauseScreenMixin extends Screen {
	@Shadow @Final private boolean showPauseMenu;

	private PauseScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void ss$buttons(CallbackInfo ci) {
		if (!this.showPauseMenu) return;
		this.addRenderableWidget(Button.builder(Split.layoutLabel(), b -> {
			Split.toggleLayout();
			b.setMessage(Split.layoutLabel());
		}).bounds(4, 4, 150, 20).build());
		this.addRenderableWidget(Split.controllersButton(this, 4, 28));
		this.addRenderableWidget(Split.settingsButton(this, 4, 52));
		this.addRenderableWidget(Button.builder(Split.hudLiftLabel(), b -> {
			Split.cycleHudLift();
			b.setMessage(Split.hudLiftLabel());
		}).bounds(4, 76, 150, 20).build());
	}
}

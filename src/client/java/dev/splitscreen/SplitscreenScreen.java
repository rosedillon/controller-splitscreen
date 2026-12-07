package dev.splitscreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/** Every splitscreen option in one place, behind a single button in the pause menu. */
final class SplitscreenScreen extends OptionsSubScreen {
	SplitscreenScreen(Screen last) {
		super(last, Minecraft.getInstance().options, Component.literal("Splitscreen"));
	}

	@Override
	protected void addOptions() {
		Button swap = Button.builder(Split.swapLabel(), b -> Split.swapViews()).width(150).build();
		swap.active = Split.active();
		Button layout = Button.builder(Split.layoutLabel(), b -> {
			Split.toggleLayout();
			b.setMessage(Split.layoutLabel());
			swap.setMessage(Split.swapLabel());
		}).width(150).build();
		this.list.addSmall(layout, swap);
		this.list.addSmall(Split.controllersButton(this, 0, 0), Split.settingsButton(this, 0, 0));
		Button hud = Button.builder(Split.hudLiftLabel(), b -> {
			Split.cycleHudLift();
			b.setMessage(Split.hudLiftLabel());
		}).width(150).build();
		CycleButton<Boolean> pause = CycleButton.onOffBuilder(Settings.pauseEveryone())
			.create(Component.literal("Pause everyone"), (b, v) -> Settings.setPauseEveryone(v));
		this.list.addSmall(hud, pause);
	}
}

package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/** Every official cape as a button: quicker on a controller than cycling through two dozen. */
final class CapeScreen extends OptionsSubScreen {
	private final Profile p;

	CapeScreen(Screen last, Profile p) {
		super(last, Minecraft.getInstance().options, Component.literal(p.name + "'s cape"));
		this.p = p;
	}

	@Override
	protected void addOptions() {
		List<AbstractWidget> buttons = new ArrayList<>();
		buttons.add(this.choice(Profile.CAPE_ACCOUNT));
		buttons.add(this.choice(Profile.CAPE_NONE));
		for (Looks.Cape c : Looks.CAPES) buttons.add(this.choice(c.hash()));
		this.list.addSmall(buttons);
	}

	private Button choice(String value) {
		String label = Looks.capeLabel(value);
		boolean on = value.equals(this.p.cape);
		return Button.builder(Component.literal(on ? "> " + label + " <" : label), b -> {
			this.p.cape = value;
			this.p.save();
			this.onClose();
		}).width(150).build();
	}
}

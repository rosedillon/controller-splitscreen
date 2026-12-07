package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** What a new player sees first: pick a profile (and with it, your inventory) or make one. */
final class ProfileScreen extends OptionsSubScreen {
	private final Ctx c;

	ProfileScreen(Ctx c) {
		super(null, Minecraft.getInstance().options, Component.literal("Player " + (c.slot + 1) + ": who's playing?"));
		this.c = c;
	}

	@Override
	protected void addOptions() {
		List<String> names = Profile.names();
		if (!names.isEmpty()) {
			this.list.addHeader(Component.literal("Your profile keeps your inventory in each world"));
			List<AbstractWidget> buttons = new ArrayList<>();
			for (String name : names) {
				Button b = Button.builder(Component.literal(name), x -> Split.connect(this.c, Profile.get(name))).width(150).build();
				b.active = Split.nameFree(name);
				buttons.add(b);
			}
			this.list.addSmall(buttons);
		}
		this.list.addHeader(Component.literal("New profile"));
		EditBox name = new EditBox(this.font, 150, 20, Component.literal("Name"));
		name.setMaxLength(16);
		Button create = Button.builder(Component.literal("Create"), x -> Split.connect(this.c, Profile.create(name.getValue()))).width(150).build();
		name.setResponder(v -> create.active = Profile.validName(v) && Split.nameFree(v));
		name.setValue(this.suggestion(names));
		this.list.addSmall(name, create);
	}

	/** PlayerN for this slot, which is also the name players had before profiles existed. */
	private String suggestion(List<String> names) {
		for (int n = this.c.slot + 1; ; n++) {
			String name = "Player" + n;
			if (!names.contains(name) && Split.nameFree(name)) return name;
		}
	}

	@Override
	protected void addFooter() {
		this.layout.addToFooter(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).width(200).build());
	}

	/** Cancel (or B) takes this player back out of splitscreen. */
	@Override
	public void onClose() {
		this.c.leaving = true;
	}
}

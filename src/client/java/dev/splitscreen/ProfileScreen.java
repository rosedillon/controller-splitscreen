package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Pick a profile (and with it, your inventory) or make one. A new player sees it first; player 1 opens
 * it from the title screen, where the signed-in account is offered too.
 */
final class ProfileScreen extends OptionsSubScreen {
	private final int slot;
	private final @Nullable String account;
	private final Predicate<String> free;
	/** The profile's name, or null for the account. */
	private final Consumer<@Nullable String> pick;
	private final Runnable cancel;

	ProfileScreen(@Nullable Screen parent, Component title, int slot, @Nullable String account, Predicate<String> free,
		Consumer<@Nullable String> pick, Runnable cancel) {
		super(parent, Minecraft.getInstance().options, title);
		this.slot = slot;
		this.account = account;
		this.free = free;
		this.pick = pick;
		this.cancel = cancel;
	}

	@Override
	protected void addOptions() {
		if (this.account != null) {
			this.list.addHeader(Component.literal("Your account (needed for servers)"));
			this.list.addSmall(Button.builder(Component.literal(this.account), x -> this.pick.accept(null)).width(150).build(), null);
		}
		List<String> names = Profile.names();
		if (!names.isEmpty()) {
			this.list.addHeader(Component.literal("Your profile keeps your inventory in each world"));
			List<AbstractWidget> buttons = new ArrayList<>();
			for (String name : names) {
				Button b = Button.builder(Component.literal(name), x -> this.pick.accept(name)).width(150).build();
				b.active = this.free.test(name);
				buttons.add(b);
			}
			this.list.addSmall(buttons);
		}
		this.list.addHeader(Component.literal("New profile"));
		EditBox name = new EditBox(this.font, 150, 20, Component.literal("Name"));
		name.setMaxLength(16);
		Button create = Button.builder(Component.literal("Create"), x -> {
			Profile.create(name.getValue());
			this.pick.accept(name.getValue());
		}).width(150).build();
		name.setResponder(v -> create.active = Profile.validName(v) && this.free.test(v) && !v.equalsIgnoreCase(this.account));
		name.setValue(this.suggestion(names));
		this.list.addSmall(name, create);
	}

	/** PlayerN for this slot, which is also the name players had before profiles existed. */
	private String suggestion(List<String> names) {
		for (int n = this.slot + 1; ; n++) {
			String name = "Player" + n;
			if (!names.contains(name) && this.free.test(name)) return name;
		}
	}

	@Override
	protected void addFooter() {
		this.layout.addToFooter(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).width(200).build());
	}

	/** Cancel (or B): a new player goes back out of splitscreen, player 1 back to the title screen. */
	@Override
	public void onClose() {
		this.cancel.run();
	}
}

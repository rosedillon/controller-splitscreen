package dev.splitscreen;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.jspecify.annotations.Nullable;

/** One player's look speed, rumble, button icons and button mapping. Saved to their profile. */
final class PlayerSettingsScreen extends OptionsSubScreen {
	private static final String[] ICONS = {
		"Match controller", "Generic", "PlayStation 5", "PlayStation 4", "PlayStation 3", "Xbox One", "Xbox 360", "Switch Joy-Cons", "Switch Pro", "GameCube", "Steam"
	};

	private final Ctx self = Split.current();
	private final Ctx c;
	private final Profile p;
	private final Map<Controls.Bind, Button> binds = new EnumMap<>(Controls.Bind.class);
	private Controls.@Nullable Bind waiting;
	private boolean armed;

	PlayerSettingsScreen(Screen last, Ctx c) {
		super(last, Minecraft.getInstance().options, Component.literal(c.profile().name + "'s settings"));
		this.c = c;
		this.p = c.profile();
	}

	@Override
	protected void addOptions() {
		Profile p = this.p;
		AbstractSliderButton look = new AbstractSliderButton(0, 0, 150, 20, Component.empty(), (p.sensitivity - 0.25) / 2.75) {
			{
				this.updateMessage();
			}

			@Override
			protected void updateMessage() {
				this.setMessage(Component.literal("Look speed: " + Math.round(this.speed() * 100) + "%"));
			}

			@Override
			protected void applyValue() {
				p.sensitivity = this.speed();
			}

			private float speed() {
				return (float) (0.25 + this.value * 2.75);
			}
		};
		CycleButton<Boolean> invert = CycleButton.onOffBuilder(p.invertY).create(Component.literal("Invert look"), (b, v) -> p.invertY = v);
		CycleButton<Boolean> rumble = CycleButton.onOffBuilder(p.rumble).create(Component.literal("Rumble"), (b, v) -> p.rumble = v);
		CycleButton<Integer> icons = CycleButton.<Integer>builder(i -> Component.literal(ICONS[i + 1]), p.icons)
			.withValues(-1, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9)
			.create(Component.literal("Icons"), (b, v) -> p.icons = v);
		this.list.addSmall(look, invert);
		this.list.addSmall(rumble, icons);
		CycleButton<Boolean> sprint = CycleButton.onOffBuilder(p.toggleSprint).create(Component.literal("Toggle sprint"), (b, v) -> {
			p.toggleSprint = v;
			this.c.sprintToggled = false; // start from "not sprinting" either way
		});
		CycleButton<Boolean> sneak = CycleButton.onOffBuilder(p.toggleSneak).create(Component.literal("Toggle sneak"), (b, v) -> {
			p.toggleSneak = v;
			this.c.sneakToggled = false;
		});
		this.list.addSmall(sprint, sneak);
		Button skin = Button.builder(Component.literal("Skin and cape..."), b -> this.minecraft.gui.setScreen(new LookScreen(this, this.p))).build();
		skin.active = this.p != Profile.DEFAULT;
		this.list.addBig(skin);

		if (this.c == Split.current()) {
			this.list.addHeader(Component.literal("View"));
			this.list.addSmall(ViewOptions.options(this.options));
		} else {
			this.list.addHeader(Component.literal("View: open this from " + this.c.name() + "'s own pause menu"));
		}

		this.list.addHeader(Component.literal(this.c.pad != null ? "Buttons: pick one, then press the new button" : "Buttons: connect a controller to change them"));
		this.binds.clear();
		Button previous = null;
		for (Controls.Bind b : Controls.Bind.values()) {
			Button button = Button.builder(Component.empty(), x -> {
				this.waiting = b;
				this.armed = false;
				this.self.capturing = true;
			}).width(150).build();
			button.active = this.c.pad != null;
			this.binds.put(b, button);
			if (previous == null) {
				previous = button;
			} else {
				this.list.addSmall(previous, button);
				previous = null;
			}
		}
		if (previous != null) this.list.addSmall(previous, null);
		this.list.addBig(Button.builder(Component.literal("Reset buttons"), x -> p.resetBinds()).build());
		this.refresh();
	}

	@Override
	public void tick() {
		Pad pad = this.c.pad;
		if (this.waiting != null && pad != null) {
			if (!this.armed) {
				this.armed = true; // ignore the press that picked the action
			} else if (pad.firstPressed() >= 0) {
				this.p.setBind(this.waiting, pad.firstPressed());
				this.waiting = null;
				this.self.capturing = false;
			}
		}
		this.refresh();
	}

	private void refresh() {
		int style = Gfx.style(this.c);
		this.binds.forEach((b, button) -> button.setMessage(
			this.waiting == b ? Component.literal("Press a button...") : Component.literal(b.label + "  ").append(Gfx.button(this.p.bind(b), style))
		));
	}

	@Override
	public void removed() {
		this.self.capturing = false;
		this.p.save();
		super.removed();
	}
}

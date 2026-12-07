package dev.splitscreen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Every player and their controller. Press any button on a controller to see whose it is; pick a
 * player's controller button, then press a button on the controller they should have (swapping if
 * it was someone else's).
 */
final class ControllersScreen extends OptionsSubScreen {
	private record Row(Ctx c, Button pad, Button settings) {}

	private final Ctx self = Split.current();
	private final List<Row> rows = new ArrayList<>();
	private final Map<Pad, Integer> flash = new HashMap<>();
	private @Nullable Button spare;
	private @Nullable Ctx waiting;
	private boolean armed;
	private int padCount;

	ControllersScreen(@Nullable Screen last) {
		super(last, Minecraft.getInstance().options, Component.literal("Controllers"));
	}

	@Override
	protected void addOptions() {
		this.rows.clear();
		this.padCount = Split.pads().size();
		for (Ctx c : Split.all()) {
			this.list.addHeader(Component.literal("Player " + (c.slot + 1)).withColor(Gfx.COLORS[c.slot]));
			Button pad = Button.builder(Component.empty(), b -> {
				this.waiting = c;
				this.armed = false;
				this.self.capturing = true;
			}).width(150).build();
			Button settings = Button.builder(Component.empty(), b -> this.minecraft.gui.setScreen(new PlayerSettingsScreen(this, c))).width(150).build();
			this.list.addSmall(pad, settings);
			this.rows.add(new Row(c, pad, settings));
		}
		this.list.addHeader(Component.literal("Not in use"));
		this.spare = Button.builder(Component.empty(), b -> {}).build();
		this.spare.active = false;
		this.list.addBig(this.spare);
		this.refresh();
	}

	@Override
	public void tick() {
		List<Pad> pads = Split.pads();
		if (this.rows.size() != Split.all().size() || pads.size() != this.padCount) {
			this.minecraft.gui.setScreen(new ControllersScreen(this.lastScreen)); // someone joined or left, or a pad came or went
			return;
		}
		this.flash.replaceAll((p, t) -> t - 1);
		for (Pad pad : pads) if (pad.anyPressed()) this.flash.put(pad, 12);
		if (this.waiting != null) {
			if (!this.armed) {
				this.armed = true; // ignore the press that picked the player
			} else {
				for (Pad pad : pads) {
					if (!pad.anyPressed()) continue;
					Split.assign(this.waiting, pad);
					this.waiting = null;
					this.self.capturing = false;
					break;
				}
			}
		}
		this.refresh();
	}

	private void refresh() {
		for (Row row : this.rows) {
			Ctx c = row.c();
			row.pad().setMessage(Component.literal(
				this.waiting == c ? "Press a button on it..."
					: c.pad != null ? this.label(c.pad)
					: c == Split.P1 ? "Keyboard and mouse" : "No controller"
			));
			row.settings().setMessage(Component.literal(c.profile != null ? c.profile.name + "'s settings" : "Picking a profile"));
			row.settings().active = c.profile != null;
		}
		List<String> spare = new ArrayList<>();
		for (Pad pad : Split.pads()) if (Split.ownerOf(pad) == null) spare.add(this.label(pad));
		if (this.spare != null) this.spare.setMessage(Component.literal(spare.isEmpty() ? "No spare controllers" : String.join(", ", spare)));
	}

	/** The controller's name, with arrows around it for a moment after any of its buttons is pressed. */
	private String label(Pad pad) {
		String name = this.font.plainSubstrByWidth(pad.name, 120);
		return this.flash.getOrDefault(pad, 0) > 0 ? "> " + name + " <" : name;
	}

	@Override
	public void removed() {
		this.self.capturing = false;
		super.removed();
	}
}

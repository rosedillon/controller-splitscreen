package dev.splitscreen;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * One player's settings, saved to their profile, in three tabs (LB and RB switch): how the controller feels,
 * which button does what, and their own view.
 */
final class PlayerSettingsScreen extends OptionsSubScreen {
	private static final String[] ICONS = {
		"Match controller", "Generic", "PlayStation 5", "PlayStation 4", "PlayStation 3", "Xbox One", "Xbox 360", "Switch Joy-Cons", "Switch Pro", "GameCube", "Steam"
	};
	private static final String[] TABS = {"Controller", "Buttons", "Wheel", "View"};

	private final Ctx self = Split.current();
	private final Ctx c;
	private final Profile p;
	private final Map<Controls.Bind, Button> binds = new EnumMap<>(Controls.Bind.class);
	private Controls.@Nullable Bind waiting;
	private boolean armed;
	private int tab;
	private final TabLabel[] tabButtons = new TabLabel[TABS.length];

	PlayerSettingsScreen(Screen last, Ctx c) {
		this(last, c, 0);
	}

	private PlayerSettingsScreen(Screen last, Ctx c, int tab) {
		super(last, Minecraft.getInstance().options, Component.literal(c.profile().name + "'s settings"));
		this.c = c;
		this.p = c.profile();
		this.tab = tab;
		this.layout.setHeaderHeight(56);
	}

	@Override
	protected void init() {
		this.layout.removeChildren(); // a tab switch builds the screen again
		super.init();
	}

	@Override
	protected void addTitle() {
		LinearLayout header = LinearLayout.vertical().spacing(6);
		header.defaultCellSetting().alignHorizontallyCenter();
		header.addChild(new StringWidget(this.title, this.font));
		LinearLayout row = LinearLayout.horizontal().spacing(0);
		for (int i = 0; i < TABS.length; i++) this.tabButtons[i] = row.addChild(new TabLabel(i, Math.min(96, (this.width - 24) / TABS.length)));
		header.addChild(row);
		this.layout.addToHeader(header);
	}

	/** A tab, drawn as Minecraft draws the tabs on its world creation screen. */
	private final class TabLabel extends net.minecraft.client.gui.components.AbstractButton {
		private static final net.minecraft.client.gui.components.WidgetSprites SPRITES = new net.minecraft.client.gui.components.WidgetSprites(
			net.minecraft.resources.Identifier.withDefaultNamespace("widget/tab_selected"),
			net.minecraft.resources.Identifier.withDefaultNamespace("widget/tab"),
			net.minecraft.resources.Identifier.withDefaultNamespace("widget/tab_selected_highlighted"),
			net.minecraft.resources.Identifier.withDefaultNamespace("widget/tab_highlighted"));
		private final int t;

		TabLabel(int t, int width) {
			super(0, 0, width, 24, Component.literal(TABS[t]));
			this.t = t;
		}

		@Override
		public void onPress(net.minecraft.client.input.InputWithModifiers input) {
			PlayerSettingsScreen.this.switchTab(this.t);
		}

		@Override
		protected void extractContents(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
			boolean on = this.t == PlayerSettingsScreen.this.tab;
			g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, SPRITES.get(on, this.isHoveredOrFocused()), this.getX(), this.getY(), this.width, this.height);
			var font = Minecraft.getInstance().font;
			int textY = this.getY() + (on ? 0 : 3) + (this.height - 8) / 2 - 1;
			g.centeredText(font, this.getMessage(), this.getX() + this.width / 2, textY, on ? 0xFFFFFFFF : 0xFFA0A0A0);
			if (on) {
				int w = Math.min(font.width(this.getMessage()), this.width - 4);
				g.fill(this.getX() + (this.width - w) / 2, this.getBottom() - 2, this.getX() + (this.width + w) / 2, this.getBottom() - 1, 0xFFFFFFFF);
			}
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}
	}

	private void switchTab(int t) {
		if (t == this.tab) return;
		this.self.capturing = false;
		this.waiting = null;
		this.tab = Math.floorMod(t, TABS.length);
		this.rebuildWidgets();
		this.setFocused(this.tabButtons[this.tab]);
	}

	/** LB and RB arrive as Ctrl+Tab and Ctrl+Shift+Tab, as on any tabbed screen. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.shortcutKey() == Menus.TAB[1] && (event.modifiers() & com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL) != 0) {
			this.switchTab(this.tab + (event.hasShiftDown() ? -1 : 1));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected void addOptions() {
		switch (this.tab) {
			case 0 -> this.controllerTab();
			case 1 -> this.buttonsTab();
			case 2 -> this.wheelTab();
			default -> this.viewTab();
		}
		this.refresh();
	}

	private void controllerTab() {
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
		CycleButton<Boolean> rumble = CycleButton.onOffBuilder(p.rumble).create(Component.literal("Rumble"), (b, v) -> {
			p.rumble = v;
			if (v && this.c.pad != null) this.c.pad.rumble(0.5F, 0.5F, 180); // a taste of it
		});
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
		CycleButton<Boolean> hints = CycleButton.onOffBuilder(p.contextHints).create(Component.literal("Button hints"), (b, v) -> p.contextHints = v);
		CycleButton<Boolean> doll = CycleButton.onOffBuilder(p.paperDoll).create(Component.literal("Paper doll"), (b, v) -> p.paperDoll = v);
		this.list.addSmall(hints, doll);
		CycleButton<Boolean> console = CycleButton.onOffBuilder(p.consoleScreens).create(Component.literal("Console screens"), (b, v) -> p.consoleScreens = v);
		this.list.addSmall(console, null);
	}

	private void buttonsTab() {
		this.list.addHeader(Component.literal(this.c.pad != null ? "Pick an action, then press its new button" : "Connect a controller to change these"));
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
		this.list.addBig(Button.builder(Component.literal("Reset to defaults"), x -> this.p.resetBinds()).build());
	}

	/** Which actions are on this player's quick wheel. */
	private void wheelTab() {
		this.list.addHeader(Component.literal("What your quick wheel shows"));
		CycleButton<Boolean> previous = null;
		for (String action : Radial.actions()) {
			CycleButton<Boolean> b = CycleButton.onOffBuilder(!this.p.wheelOff.contains(action)).create(Component.literal(action), (x, on) -> {
				if (on) this.p.wheelOff.remove(action);
				else this.p.wheelOff.add(action);
				this.c.lastRadial = 0;
			});
			if (previous == null) previous = b;
			else {
				this.list.addSmall(previous, b);
				previous = null;
			}
		}
		if (previous != null) this.list.addSmall(previous, null);
	}

	private void viewTab() {
		if (this.c == Split.current()) {
			this.list.addSmall(ViewOptions.options(this.options));
		} else {
			this.list.addHeader(Component.literal("Open this from " + this.c.name() + "'s own pause menu"));
			this.list.addHeader(Component.literal("to change their view"));
		}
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
			this.waiting == b ? Component.literal("Press a button...").withStyle(ChatFormatting.YELLOW) : Component.literal(b.label + "  ").append(Gfx.button(this.p.bind(b), style))
		));
	}

	@Override
	public void removed() {
		this.self.capturing = false;
		this.p.save();
		super.removed();
	}
}

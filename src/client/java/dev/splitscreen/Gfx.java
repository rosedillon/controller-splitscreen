package dev.splitscreen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** Drawing with Controllable's art (MIT, MrCrayfish): button icons, the menu cursor and the controller toast. */
public final class Gfx {
	private static final FontDescription BUTTONS = new FontDescription.Resource(id("buttons"));
	private static final Identifier CONTROLLER = id("textures/gui/controller.png");
	private static final Identifier TOAST = id("toast/connection");
	/** Name tag colours for players 1 to 4. */
	static final int[] COLORS = {0xFF4F9DFF, 0xFFFF5A5A, 0xFF5AD66F, 0xFFFFC93C};

	private Gfx() {}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("splitscreen", path);
	}

	/** Column in buttons.png for a Pad button. SDL's first eleven buttons are already in Controllable's order. */
	private static int column(int b) {
		if (b <= 10) return b; // A B X Y, back, guide, start, sticks, bumpers
		if (b <= 14) return b + 2; // d-pad
		if (b == Pad.LT) return 11;
		if (b == Pad.RT) return 12;
		if (b >= 16 && b <= 19) return b + 2; // paddles
		if (b == 20) return 22; // touchpad
		return 17; // misc
	}

	/** A button's icon as text, so it fits in labels and messages. */
	static MutableComponent button(int b, int style) {
		return Component.literal(String.valueOf((char) (0xE000 + style * 31 + column(b))))
			.withStyle(s -> s.withFont(BUTTONS).withColor(ChatFormatting.WHITE));
	}

	/** Which icons a player sees: their own choice, or whatever controller they're holding. */
	static int style(Ctx c) {
		Profile p = c.profile();
		if (p.icons >= 0) return p.icons;
		return c.pad != null ? c.pad.iconStyle() : 0;
	}

	/**
	 * The controller's highlight: a thin outline around the slot or button it's on, so nothing covers the
	 * items (Minecraft's own hover shading shows too). A small dot on screens with nothing to snap to.
	 */
	static void cursor(GuiGraphicsExtractor g, net.minecraft.client.gui.screens.Screen screen, int x, int y) {
		int[] r = Menus.highlightRect(screen, x, y);
		if (r == null) g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFFFFF);
		else g.outline(r[0], r[1], r[2], r[3], 0xFFFFFFFF);
	}

	/**
	 * What each button does in an inventory, along the bottom of the player's view (or the top, if the
	 * inventory reaches the bottom). The least important hints go first when the view is narrow.
	 */
	static void inventoryHints(GuiGraphicsExtractor g, Ctx c, AbstractContainerScreen<?> screen) {
		Font font = Minecraft.getInstance().font;
		boolean holding = !screen.getMenu().getCarried().isEmpty();
		boolean creative = screen instanceof CreativeModeInventoryScreen;
		java.util.List<Object[]> hints = new java.util.ArrayList<>();
		hints.add(new Object[] {Pad.A, holding ? "Place" : "Pick up"});
		hints.add(new Object[] {Pad.X, holding ? "Place one" : "Take half"});
		hints.add(new Object[] {Pad.B, "Close"});
		if (!holding) hints.add(new Object[] {Pad.Y, "Quick move"});
		hints.add(new Object[] {Pad.RT, "Drop one"});
		hints.add(creative ? new Object[] {Pad.RB, "Next tab"} : new Object[] {Pad.RB, "Drop stack"});
		int style = style(c), room = screen.width - 8;
		MutableComponent line = Component.empty();
		for (Object[] h : hints) {
			MutableComponent next = line.copy().append(line.getSiblings().isEmpty() ? "" : "   ").append(button((Integer) h[0], style)).append(" " + h[1]);
			if (font.width(next) > room) break;
			line = next;
		}
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) screen;
		int w = font.width(line), x = (screen.width - w) / 2;
		int bottom = screen.height - 14 - Split.hudLift();
		int y = acc.ss$topPos() + acc.ss$imageHeight() <= bottom - 2 ? bottom : acc.ss$topPos() >= 16 ? 2 : -1;
		if (y < 0) return; // the inventory fills the view: no room without covering slots
		g.fill(x - 4, y - 2, x + w + 4, y + 11, 0xA0000000);
		g.text(font, line, x, y, 0xFFFFFFFF);
	}

	/** Name and colour in the corner of each view, and a join prompt while a spare controller is plugged in. */
	static void hud(GuiGraphicsExtractor g, Ctx c) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) return;
		Font font = mc.font;
		if (Split.active()) {
			String name = c.profile().name.isEmpty() ? "Player " + (c.slot + 1) : c.profile().name;
			g.fill(2, 2, 6 + font.width(name) + 4, 14, 0x90000000);
			g.fill(2, 2, 4, 14, COLORS[c.slot]);
			g.text(font, name, 7, 4, 0xFFFFFFFF);
		}
		Pad spare = c == Split.P1 ? Split.joinablePad() : null;
		if (spare != null) {
			Component hint = Component.literal("Press ").append(button(Pad.START, spare.iconStyle())).append(" to join");
			int w = font.width(hint), x = mc.getWindow().getGuiScaledWidth() - w - 6, y = mc.getWindow().getGuiScaledHeight() - 16 - Split.hudLift(); // up with the hotbar, clear of the TV's edge
			g.fill(x - 3, y - 2, x + w + 3, y + 12, 0x90000000);
			g.text(font, hint, x, y, 0xFFFFFFFF);
		}
	}

	/** Over a player's whole view while their controller is gone. */
	static void reconnect(GuiGraphicsExtractor g, Ctx c, int width, int height) {
		Font font = Minecraft.getInstance().font;
		g.nextStratum();
		g.fill(0, 0, width, height, 0xC0000000);
		g.blit(RenderPipelines.GUI_TEXTURED, CONTROLLER, width / 2 - 10, height / 2 - 30, 20, 43, 20, 16, 256, 256);
		g.centeredText(font, Component.literal("Controller disconnected").withStyle(ChatFormatting.BOLD), width / 2, height / 2 - 8, COLORS[c.slot]);
		g.centeredText(font, "Turn a controller on and press any button", width / 2, height / 2 + 6, 0xFFDDDDDD);
	}

	/** Controllable's connection toast. */
	static final class PadToast implements Toast {
		private final Component name, message;
		private Visibility visibility = Visibility.HIDE;

		PadToast(Pad pad, boolean connected, String detail) {
			this.name = Component.literal(pad.name);
			this.message = Component.literal(connected ? "Connected" : "Disconnected")
				.withStyle(connected ? ChatFormatting.BLUE : ChatFormatting.RED, ChatFormatting.BOLD)
				.append(Component.literal(detail).withStyle(ChatFormatting.GRAY).withStyle(s -> s.withBold(false)));
		}

		@Override
		public Visibility getWantedVisibility() {
			return this.visibility;
		}

		@Override
		public void update(ToastManager manager, long age) {
			this.visibility = age < 4000L * manager.getNotificationDisplayTimeMultiplier() ? Visibility.SHOW : Visibility.HIDE;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor g, Font font, long age) {
			g.blitSprite(RenderPipelines.GUI_TEXTURED, TOAST, 0, 0, 160, 32);
			g.blit(RenderPipelines.GUI_TEXTURED, CONTROLLER, 8, 8, 20, 43, 20, 16, 256, 256);
			g.text(font, font.plainSubstrByWidth(this.name.getString(), 120), 35, 7, 0xFFFFFFFF, false);
			g.text(font, this.message, 35, 18, 0xFFFFFFFF, false);
		}
	}
}

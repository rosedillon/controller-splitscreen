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

/** Drawing: Controllable's art (MIT, MrCrayfish) for button icons and the controller toast, and Minecraft's own window style for panels and slots. */
public final class Gfx {
	private static final FontDescription BUTTONS = new FontDescription.Resource(id("buttons"));
	private static final Identifier CONTROLLER = id("textures/gui/controller.png");
	private static final Identifier TOAST = id("toast/connection");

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

	private static final Identifier POINTER = Identifier.fromNamespaceAndPath("splitscreen", "container/pointer"),
		SMALL_POINTER = Identifier.fromNamespaceAndPath("splitscreen", "container/small_pointer");

	/**
	 * Legacy4J's console pointer, 16 gui pixels square on the point: its sharper art when the view is 1080 window
	 * pixels tall (Legacy4J's FHD), its small one otherwise. Minecraft's own hover shading marks the slot.
	 */
	static void cursor(GuiGraphicsExtractor g, net.minecraft.client.gui.screens.Screen screen, int x, int y) {
		boolean fhd = Math.round(Minecraft.getInstance().getWindow().getHeight() / 180F) * 180 == 1080;
		g.blitSprite(RenderPipelines.GUI_TEXTURED, fhd ? POINTER : SMALL_POINTER, x - 8, y - 8, 16, 16);
	}

	// Minecraft's container colours: the grey of every inventory window, its bevels, and its slots.
	static final int PANEL = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, SHADE = 0xFF555555, DARK = 0xFF373737, SLOT = 0xFF8B8B8B, LABEL = 0xFF404040;

	/** A raised window, as behind every inventory: black rim with rounded corners, light top left, shaded bottom right. */
	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x + 2, y, x + w - 2, y + 1, 0xFF000000);
		g.fill(x + 2, y + h - 1, x + w - 2, y + h, 0xFF000000);
		g.fill(x, y + 2, x + 1, y + h - 2, 0xFF000000);
		g.fill(x + w - 1, y + 2, x + w, y + h - 2, 0xFF000000);
		g.fill(x + 1, y + 1, x + 2, y + 2, 0xFF000000);
		g.fill(x + w - 2, y + 1, x + w - 1, y + 2, 0xFF000000);
		g.fill(x + 1, y + h - 2, x + 2, y + h - 1, 0xFF000000);
		g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, 0xFF000000);
		g.fill(x + 1, y + 2, x + w - 1, y + h - 2, PANEL);
		g.fill(x + 2, y + 1, x + w - 2, y + h - 1, PANEL);
		g.fill(x + 2, y + 1, x + w - 3, y + 3, LIGHT);
		g.fill(x + 1, y + 2, x + 3, y + h - 3, LIGHT);
		g.fill(x + 3, y + h - 3, x + w - 2, y + h - 1, SHADE);
		g.fill(x + w - 3, y + 3, x + w - 1, y + h - 2, SHADE);
	}

	/** A sunken area inside a window: dark top left, light bottom right. */
	static void recess(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0xFFA6A6A6);
		g.fill(x, y, x + w - 1, y + 1, DARK);
		g.fill(x, y, x + 1, y + h - 1, DARK);
		g.fill(x + 1, y + h - 1, x + w, y + h, LIGHT);
		g.fill(x + w - 1, y + 1, x + w, y + h, LIGHT);
	}

	/** An item slot of any size, in the slot grey or another body colour. */
	static void slot(GuiGraphicsExtractor g, int x, int y, int size, int body) {
		g.fill(x, y, x + size, y + size, body);
		g.fill(x, y, x + size - 1, y + 1, DARK);
		g.fill(x, y, x + 1, y + size - 1, DARK);
		g.fill(x + 1, y + size - 1, x + size, y + size, LIGHT);
		g.fill(x + size - 1, y + 1, x + size, y + size, LIGHT);
	}

	/** A screen's window: a raised panel with its title in label grey along the top. */
	static void window(GuiGraphicsExtractor g, Font font, Component title, int x, int y, int w, int h) {
		panel(g, x, y, w, h);
		label(g, font, title, x + w / 2, y + 7, w - 16);
	}

	/** The console editions' selection frame: dark, light and mid green-grey rings around something chosen. */
	static void selection(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.outline(x - 1, y - 1, w + 2, h + 2, 0xFF2A3128);
		g.outline(x, y, w, h, 0xFFA1B29D);
		g.outline(x + 1, y + 1, w - 2, h - 2, 0xFFA1B29D);
		g.outline(x + 2, y + 2, w - 4, h - 4, 0xFF434F41);
	}

	/** Red for warnings on a grey window, where bright red would glare. */
	static final int WARNING = 0xFFAA0000;

	/** Text in the dark grey Minecraft uses for labels inside a window, without a shadow. */
	static void label(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int maxW) {
		var line = font.split(text, maxW).getFirst();
		g.text(font, line, cx - font.width(line) / 2, y, LABEL, false);
	}

	/**
	 * What each button does in an inventory, along the bottom of the player's view (or the top, if the
	 * inventory reaches the bottom). The least important hints go first when the view is narrow.
	 */
	static void inventoryHints(GuiGraphicsExtractor g, Ctx c, AbstractContainerScreen<?> screen) {
		java.util.List<Object[]> hints = c.profile().contextHints ? Hints.inventory(c, screen) : fixedHints(c, screen);
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) screen;
		int bottom = screen.height - 14 - Split.hudLift();
		int y = acc.ss$topPos() + acc.ss$imageHeight() <= bottom - 3 ? bottom : acc.ss$topPos() >= 18 ? 4 : -1;
		if (y < 0) return; // the inventory fills the view: no room without covering slots
		hintBar(g, c, screen.width / 2, y, screen.width, hints);
	}

	/** The same hints whatever the pointer is on, for players who turn the changing ones off. */
	private static java.util.List<Object[]> fixedHints(Ctx c, AbstractContainerScreen<?> screen) {
		boolean holding = !screen.getMenu().getCarried().isEmpty();
		java.util.List<Object[]> hints = new java.util.ArrayList<>();
		hints.add(new Object[] {Pad.A, holding ? "Place" : "Pick up"});
		String console = Station.name(c, screen);
		if (console != null && !holding) hints.add(new Object[] {Pad.LT, console});
		hints.add(new Object[] {Pad.B, "Close"});
		hints.add(new Object[] {Pad.X, holding ? "Place one" : "Take half"});
		if (!holding) hints.add(new Object[] {Pad.Y, "Quick move"});
		hints.add(new Object[] {Pad.RT, "Drop one"});
		hints.add(screen instanceof CreativeModeInventoryScreen ? new Object[] {Pad.RB, "Next tab"} : new Object[] {Pad.RB, "Drop stack"});
		return hints;
	}

	/**
	 * A row of button hints, {button, label} pairs (or {int[] buttons, label} for a pair like LB RB), centred
	 * on cx in white with a shadow, as the console menus show them. Hints that don't fit in room are left
	 * off the end, so put the important ones first. Returns the row's width.
	 */
	static int hintBar(GuiGraphicsExtractor g, Ctx c, int cx, int y, int room, java.util.List<Object[]> hints) {
		Font font = Minecraft.getInstance().font;
		int style = style(c);
		MutableComponent line = Component.empty();
		boolean first = true;
		for (Object[] h : hints) {
			MutableComponent icons = Component.empty();
			if (h[0] instanceof int[] several) for (int b : several) icons.append(button(b, style));
			else icons.append(button((Integer) h[0], style));
			MutableComponent next = line.copy().append(first ? "" : "    ").append(icons).append(" " + h[1]);
			if (font.width(next) > room - 8) break;
			line = next;
			first = false;
		}
		if (first) return 0;
		int w = font.width(line);
		g.text(font, line, cx - w / 2, y, 0xFFFFFFFF, true);
		return w;
	}

	/** Name and colour in the corner of each view, and a join prompt while a spare controller is plugged in. */
	static void hud(GuiGraphicsExtractor g, Ctx c) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) return;
		Ping.draw(g, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
		Font font = mc.font;
		int top = 2;
		if (Split.active() && Settings.nameTags()) {
			String name = c.profile().name.isEmpty() ? "Player " + (c.slot + 1) : c.profile().name;
			g.fill(2, 2, font.width(name) + 8, 14, 0x90000000); // a name tag's backing
			g.text(font, name, 5, 4, 0xFFFFFFFF);
			top = 16;
		}
		top = coords(g, c, top);
		paperDoll(g, c, top);
		Pad spare = c == Split.P1 ? Split.joinablePad() : null;
		if (c.onPad() && c.profile().contextHints) Hints.drawWorld(g, c, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), spare != null ? 16 : 0);
		if (spare != null) {
			Component hint = Component.literal("Press ").append(button(Pad.START, spare.iconStyle())).append(" to join");
			int w = font.width(hint), x = mc.getWindow().getGuiScaledWidth() - w - 6, y = mc.getWindow().getGuiScaledHeight() - 16 - Split.hudLift(); // up with the hotbar, clear of the TV's edge
			g.fill(x - 3, y - 2, x + w + 3, y + 12, 0x90000000);
			g.text(font, hint, x, y, 0xFFFFFFFF);
		}
	}

	/** A cut-down F3 for one view: where you are, which way you face and the biome. Returns the y below it. */
	private static int coords(GuiGraphicsExtractor g, Ctx c, int top) {
		Minecraft mc = Minecraft.getInstance();
		var player = mc.player;
		if (!c.coords || player == null || mc.level == null) return top;
		var pos = player.blockPosition();
		var dir = player.getDirection();
		String biome = mc.level.getBiome(pos).unwrapKey()
			.map(k -> Component.translatable(net.minecraft.util.Util.makeDescriptionId("biome", k.identifier())).getString()).orElse("?");
		String[] lines = {
			"X " + pos.getX() + "  Y " + pos.getY() + "  Z " + pos.getZ(),
			"Facing " + dir.getName().substring(0, 1).toUpperCase(java.util.Locale.ROOT) + dir.getName().substring(1),
			biome
		};
		int w = 0;
		for (String s : lines) w = Math.max(w, mc.font.width(s));
		int y = top + 2;
		g.fill(2, y - 2, w + 8, y + lines.length * 10 + 1, 0x90000000);
		for (String s : lines) {
			g.text(mc.font, s, 5, y, 0xFFFFFFFF);
			y += 10;
		}
		return y + 2;
	}

	/**
	 * The console editions' paper doll: a small figure of you in the top left corner while you sneak, sprint, swim,
	 * glide or fly, so you can see what you're doing. It stays a second after you stop.
	 */
	private static void paperDoll(GuiGraphicsExtractor g, Ctx c, int top) {
		var player = Minecraft.getInstance().player;
		if (player == null || !c.profile().paperDoll || player.isSpectator()) return;
		boolean busy = !player.isPassenger() && (player.isCrouching() || player.isSprinting() || player.isSwimming() || player.isFallFlying() || player.getAbilities().flying);
		long now = Split.ticks();
		if (busy) c.dollUntil = now + 20;
		if (now >= c.dollUntil) return;
		int x0 = 6, y0 = top + 2, x1 = x0 + 30, y1 = y0 + 48;
		// Turned a little, as the consoles show it, by pretending the mouse is off to the right.
		net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, 20, 0.0625F, x1 + 30, y0 + 14, player);
	}

	/** Over a player's whole view while their controller is gone: a small window saying so. */
	static void reconnect(GuiGraphicsExtractor g, Ctx c, int width, int height) {
		Font font = Minecraft.getInstance().font;
		g.nextStratum();
		g.fill(0, 0, width, height, 0xA0000000);
		Component line = Component.literal("Turn a controller on and press any button");
		int w = Math.min(width - 8, font.width(line) + 24), h = 56;
		int x = (width - w) / 2, y = (height - h) / 2;
		window(g, font, Component.literal("Controller disconnected"), x, y, w, h);
		g.blit(RenderPipelines.GUI_TEXTURED, CONTROLLER, width / 2 - 10, y + 19, 20, 43, 20, 16, 256, 256);
		label(g, font, line, width / 2, y + 40, w - 8);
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

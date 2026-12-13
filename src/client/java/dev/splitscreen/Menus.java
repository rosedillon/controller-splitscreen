package dev.splitscreen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.splitscreen.mixin.CreativeScreenInvoker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import dev.splitscreen.mixin.SliderAccessor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.jspecify.annotations.Nullable;

/**
 * Controller menus. Ordinary screens use vanilla's own arrow-key focus (which already knows about lists,
 * scrolling and tabs), with sliders moved straight from left and right. Inventories get the console
 * pointer: the stick moves it freely, a light tilt hops to the next slot, it settles onto a slot when let go,
 * and the d-pad hops from slot to slot. Timings, speeds and dead zones follow Legacy4J (Wilyicaro/Legacy-Minecraft).
 */
final class Menus {
	// {scancode, keycode}: screens check the first, text boxes the second.
	static final int[] UP = {InputConstants.KEY_UP, 0x40000052}, DOWN = {InputConstants.KEY_DOWN, 0x40000051},
		LEFT = {InputConstants.KEY_LEFT, 0x40000050}, RIGHT = {InputConstants.KEY_RIGHT, 0x4000004F},
		ENTER = {InputConstants.KEY_RETURN, 0x0D}, BACKSPACE = {InputConstants.KEY_BACKSPACE, 0x08},
		ESCAPE = {InputConstants.KEY_ESCAPE, 0x1B}, TAB = {InputConstants.KEY_TAB, 0x09};
	private static final int[][] ARROWS = {UP, DOWN, LEFT, RIGHT};
	/** Legacy4J's dead zones: the left stick as a d-pad, and the right stick scrolling. */
	private static final float STICK_NAV = 0.25F, STICK_SCROLL = 0.34F;

	private Menus() {}

	/** A screen with its own uses for the face buttons (Y to edit, X to delete...), asked first. */
	interface PadScreen {
		/** True if it used a press this tick. */
		boolean pad(Ctx c, Pad pad);
	}

	static void key(Screen screen, int[] key, int mods) {
		KeyEvent event = new KeyEvent(key[0], key[1], mods);
		screen.keyPressed(event);
		screen.keyReleased(event);
	}

	/** 0 up, 1 down, 2 left, 3 right, or -1. Fires on press, then repeats while held, like a held key. */
	static int direction(Ctx c, Pad pad) {
		return direction(c, pad, true);
	}

	/** The same, from the d-pad alone when the stick has another job. */
	static int direction(Ctx c, Pad pad, boolean stick) {
		int d = rawDirection(pad, stick);
		if (d != c.navDir) {
			c.navDir = d;
			c.navHold = 0;
			return d;
		}
		if (d < 0) return -1;
		return Layout.repeats(++c.navHold) ? d : -1;
	}

	private static int rawDirection(Pad pad, boolean stick) {
		float lx = stick ? pad.lx() : 0, ly = stick ? pad.ly() : 0;
		boolean pushed = Math.max(Math.abs(lx), Math.abs(ly)) >= STICK_NAV;
		boolean stickX = pushed && Math.abs(lx) >= Math.abs(ly), stickY = pushed && !stickX;
		return pad.down(Pad.UP) || (stickY && ly < 0) ? 0
			: pad.down(Pad.DOWN) || (stickY && ly > 0) ? 1
			: pad.down(Pad.LEFT) || (stickX && lx < 0) ? 2
			: pad.down(Pad.RIGHT) || (stickX && lx > 0) ? 3 : -1;
	}

	/** Once per tick while c has a screen open. */
	static void tick(Ctx c, Pad pad, Screen screen) {
		if (c.navScreen != screen) { // a new screen: start fresh
			c.navScreen = screen;
			c.navDir = rawDirection(pad, true); // a direction still held from before (d-pad left opens chat) doesn't count
			c.navHold = Integer.MIN_VALUE; // ...and doesn't repeat either, until it's let go
			c.wasHoldingLeft = false;
			c.keyboard = wantsKeyboard(screen) && c.onPad() ? new Keyboard() : null; // not for player 1 on a real keyboard
			c.cursorOn = false;
			// A crafting table, stonecutter, loom or trader opens straight into its console screen; an inventory
			// only when the quick wheel's Crafting asked.
			boolean auto = !(screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) || c.craftNext;
			c.craftNext = false;
			c.console = auto && c.onPad() && screen instanceof AbstractContainerScreen<?> s ? Station.open(c, s) : null;
			return; // the press that opened this screen (Start to join, say) isn't meant for it
		}
		if (c.keyboard != null) {
			c.keyboard.tick(c, pad, screen);
			return;
		}
		if (c.capturing) return;
		scroll(c, pad, screen);
		if (c.console != null && screen instanceof AbstractContainerScreen<?> s) {
			c.cursorOn = false;
			if (pad.pressed(Pad.LT)) c.console = null; // back to the ordinary window
			else c.console.tick(pad, s);
			if (pad.pressed(Pad.B) || pad.pressed(Pad.START)) back(screen);
			return;
		}
		List<int[]> points = screen instanceof AbstractContainerScreen<?> ? points(screen) : null;
		if (points != null || widgets(screen).isEmpty()) pointer(c, pad, screen, points);
		else focus(c, pad, screen);
		if (pad.pressed(Pad.B) || pad.pressed(Pad.START)) back(screen);
	}

	private static void back(Screen screen) {
		sound("back");
		key(screen, ESCAPE, 0);
	}

	/** The right stick scrolls a notch at a time, repeating while held, like Legacy4J. */
	private static void scroll(Ctx c, Pad pad, Screen screen) {
		float rx = pad.rx(), ry = pad.ry();
		if (Math.abs(ry) < STICK_SCROLL || Math.abs(ry) <= Math.abs(rx)) {
			c.scrollHold = 0;
			return;
		}
		if (!Layout.repeats(c.scrollHold++)) return;
		double[] at = scrollPoint(c, screen);
		screen.mouseScrolled(at[0], at[1], 0, ry < 0 ? 1 : -1);
		sound("scroll");
	}

	/** Chat, signs and books are nothing but typing, so their keyboard opens by itself. */
	private static boolean wantsKeyboard(Screen screen) {
		return screen instanceof ChatScreen || screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen;
	}

	// ---- ordinary screens: vanilla focus navigation ----

	private static void focus(Ctx c, Pad pad, Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		c.cursorOn = false;
		if (screen instanceof PadScreen own && own.pad(c, pad)) return;
		int dir = direction(c, pad);
		GuiEventListener was = focused(screen);
		if (dir >= 2 && was instanceof AbstractSliderButton slider && slider.active) {
			// Left and right move a slider straight away, a notch per press and faster when held.
			mc.setLastInputType(InputType.KEYBOARD_ARROW);
			slide(slider, dir == 3, c.navHold > 40 ? 5 : c.navHold > 20 ? 2 : 1);
			dir = -1;
		}
		if (dir >= 0) {
			mc.setLastInputType(InputType.KEYBOARD_ARROW); // shows the focus outline
			// A focused text box would keep left/right to move its caret, trapping the d-pad. On a controller
			// it's typed in with the on-screen keyboard (A), so the d-pad always moves between widgets.
			if (was instanceof AbstractWidget box && isText(box) && box.active) {
				box.active = false;
				try {
					key(screen, ARROWS[dir], 0);
				} finally {
					box.active = true;
				}
			} else {
				key(screen, ARROWS[dir], 0);
			}
			if (focused(screen) != was) tick(1.6F);
		}
		if (pad.pressed(Pad.A)) {
			mc.setLastInputType(InputType.KEYBOARD_ARROW);
			GuiEventListener focused = focused(screen);
			if (focused == null) key(screen, DOWN, 0); // nothing picked yet: pick the first thing
			else if (focused instanceof AbstractSliderButton) {} // left and right already move it
			else if (isText(focused)) c.keyboard = new Keyboard();
			else key(screen, ENTER, 0);
		}
		// Tabbed screens (world creation, some options) switch tabs with Ctrl+Tab.
		if (pad.pressed(Pad.RB)) key(screen, TAB, InputConstants.MOD_CONTROL);
		if (pad.pressed(Pad.LB)) key(screen, TAB, InputConstants.MOD_CONTROL | InputConstants.MOD_SHIFT);
	}

	/** Move a slider to its next different value (one chunk of render distance, one percent of volume), n times. */
	private static void slide(AbstractSliderButton slider, boolean right, int n) {
		var acc = (SliderAccessor) slider;
		boolean was = acc.ss$canChange();
		acc.ss$setCanChange(true);
		int[] key = right ? RIGHT : LEFT;
		KeyEvent event = new KeyEvent(key[0], key[1], 0);
		try {
			for (int k = 0; k < n; k++) {
				String before = slider.getMessage().getString();
				// Each key press moves it a pixel's worth; keep going until what it says changes.
				for (int i = 0; i < slider.getWidth() && slider.getMessage().getString().equals(before); i++) slider.keyPressed(event);
			}
		} finally {
			acc.ss$setCanChange(was);
		}
		sound("scroll");
	}

	/** The console's sound for moving through a menu. */
	static void tick(float pitch) {
		sound("focus");
	}

	/**
	 * One of Legacy4J's console menu sounds (assets/splitscreen/sounds.json): focus, back, scroll, craft_fail, space,
	 * backspace, shift_lock, shift_unlock or screenshot. Played as Legacy4J plays them, with a slight random pitch.
	 */
	static void sound(String name) {
		var random = net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom();
		Minecraft.getInstance().getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(
			net.minecraft.resources.Identifier.fromNamespaceAndPath("splitscreen", name), net.minecraft.sounds.SoundSource.UI, 1F,
			1F + (random.nextFloat() - 0.5F) / 10, random, false, 0, net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE, 0, 0, 0, true));
	}

	static @Nullable GuiEventListener focused(ContainerEventHandler parent) {
		GuiEventListener f = parent.getFocused();
		while (f instanceof ContainerEventHandler h && h.getFocused() != null) f = h.getFocused();
		return f;
	}

	static boolean isText(@Nullable GuiEventListener e) {
		return e instanceof EditBox || e instanceof MultiLineEditBox;
	}

	/** Where scrolling should happen when there is no cursor: on the focused widget, or the middle. */
	static double[] scrollPoint(Ctx c, Screen screen) {
		if (c.cursorOn) return new double[] {c.cursorX, c.cursorY};
		if (focused(screen) instanceof AbstractWidget w) return new double[] {w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0};
		return new double[] {screen.width / 2.0, screen.height / 2.0};
	}

	// ---- inventories: jump between slots and buttons ----

	/** Leaf widgets you can press. */
	static List<AbstractWidget> widgets(ContainerEventHandler parent) {
		List<AbstractWidget> out = new ArrayList<>();
		collect(parent, out);
		return out;
	}

	private static void collect(ContainerEventHandler parent, List<AbstractWidget> out) {
		for (GuiEventListener child : parent.children()) {
			if (child instanceof ContainerEventHandler h) collect(h, out);
			else if (child instanceof AbstractWidget w && w.visible && w.active) out.add(w);
		}
	}

	/** Centres of every visible slot and button. */
	private static List<int[]> points(Screen screen) {
		List<int[]> points = new ArrayList<>();
		if (screen instanceof AbstractContainerScreen<?> s) {
			var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) s;
			for (Slot slot : s.getMenu().slots) {
				if (slot.isActive()) points.add(new int[] {acc.ss$leftPos() + slot.x + 8, acc.ss$topPos() + slot.y + 8});
			}
		}
		for (AbstractWidget w : widgets(screen)) {
			// The recipe book can't be used from a controller (LT's crafting does its job), so don't stop on its button.
			if (screen instanceof net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen<?> && w instanceof net.minecraft.client.gui.components.ImageButton) continue;
			points.add(new int[] {w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2});
		}
		return points;
	}

	/** {x, y, width, height} of the slot or button at a point, one pixel outside it, or null for neither. */
	static int @Nullable [] highlightRect(Screen screen, int x, int y) {
		if (screen instanceof AbstractContainerScreen<?> s) {
			var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) s;
			for (Slot slot : s.getMenu().slots) {
				int sx = acc.ss$leftPos() + slot.x, sy = acc.ss$topPos() + slot.y;
				if (slot.isActive() && x >= sx && x < sx + 16 && y >= sy && y < sy + 16) return new int[] {sx - 1, sy - 1, 18, 18};
			}
		}
		for (AbstractWidget w : widgets(screen)) {
			if (w.isMouseOver(x, y)) return new int[] {w.getX() - 1, w.getY() - 1, w.getWidth() + 2, w.getHeight() + 2};
		}
		return null;
	}

	private static void pointer(Ctx c, Pad pad, Screen screen, @Nullable List<int[]> points) {
		boolean used = pad.firstPressed() >= 0 || Math.abs(pad.lx()) > 0.5F || Math.abs(pad.ly()) > 0.5F;
		if (c == Split.P1 && !c.cursorOn && !used) return; // player 1 is on the mouse until they touch the controller
		if (!c.cursorOn) { // first look: start on the first hotbar slot, else the slot nearest the middle
			int[] start = firstHotbarSlot(screen);
			if (start == null) start = points != null && !points.isEmpty() ? nearest(points, screen.width / 2.0, screen.height / 2.0) : new int[] {screen.width / 2, screen.height / 2};
			moveTo(c, screen, start);
		}
		int dir = direction(c, pad, false); // the stick moves the pointer freely, in moveCursor
		// Legacy4J: a light tilt over a slot, still light 50 ms (a tick) later, hops to the next slot once.
		float lx = pad.lx(), ly = pad.ly(), tilt = Math.max(Math.abs(lx), Math.abs(ly));
		c.tilt = tilt >= STICK_NAV ? c.tilt + 1 : 0;
		if (dir < 0 && c.tilt == 2 && tilt >= 0.3625F && tilt < 0.475F && highlightRect(screen, (int) c.cursorX, (int) c.cursorY) != null) {
			dir = Math.abs(lx) >= Math.abs(ly) ? (lx < 0 ? 2 : 3) : (ly < 0 ? 0 : 1);
		}
		int[] next = dir >= 0 && points != null ? Layout.step(points, (int) c.cursorX, (int) c.cursorY, dir) : null;
		if (next != null) {
			moveTo(c, screen, next);
			tick(1.8F);
		}

		if (pad.pressed(Pad.A)) {
			boolean text = screen.getChildAt(c.cursorX, c.cursorY).filter(Menus::isText).isPresent();
			screen.mouseClicked(button(c, InputConstants.MOUSE_BUTTON_LEFT, 0), false);
			if (text) c.keyboard = new Keyboard(); // e.g. the anvil's name box
			else c.wasHoldingLeft = true;
		}
		if (pad.released(Pad.A) && c.wasHoldingLeft) {
			screen.mouseReleased(button(c, InputConstants.MOUSE_BUTTON_LEFT, 0));
			c.wasHoldingLeft = false;
		}
		if (pad.pressed(Pad.X)) click(c, screen, InputConstants.MOUSE_BUTTON_RIGHT, 0); // half a stack, or place one
		if (pad.pressed(Pad.Y)) click(c, screen, InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT); // quick move
		boolean creative = screen instanceof CreativeModeInventoryScreen;
		if (screen instanceof AbstractContainerScreen<?> s) {
			if (pad.pressed(Pad.RT)) drop(c, s, false); // one of the item under the highlight
			if (pad.pressed(Pad.RB) && !creative) drop(c, s, true); // the whole stack, like Ctrl+Q
			if (pad.pressed(Pad.LT) && s.getMenu().getCarried().isEmpty()) {
				c.console = Station.open(c, s);
				if (c.console != null) c.cursorOn = false;
			}
		}
		if (creative && (pad.pressed(Pad.LB) || pad.pressed(Pad.RB))) {
			List<CreativeModeTab> tabs = CreativeModeTabs.tabs();
			int i = tabs.indexOf(CreativeScreenInvoker.ss$selectedTab());
			((CreativeScreenInvoker) screen).ss$selectTab(tabs.get(Math.floorMod(i + (pad.pressed(Pad.RB) ? 1 : -1), tabs.size())));
		}
	}

	/**
	 * Drop one, or the whole stack, of what's under the highlight, or of what's being carried. Done as the slot
	 * click itself rather than a pretend Q press, which depended on the drop key's binding and on Ctrl (Cmd on a Mac).
	 */
	private static void drop(Ctx c, AbstractContainerScreen<?> screen, boolean all) {
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) screen;
		if (!screen.getMenu().getCarried().isEmpty()) {
			acc.ss$slotClicked(null, -999, all ? 0 : 1, net.minecraft.world.inventory.ContainerInput.PICKUP); // a click outside the window
			return;
		}
		Slot slot = slotAt(screen, (int) c.cursorX, (int) c.cursorY);
		if (slot != null && slot.hasItem()) acc.ss$slotClicked(slot, slot.index, all ? 1 : 0, net.minecraft.world.inventory.ContainerInput.THROW);
	}

	static @Nullable Slot slotAt(AbstractContainerScreen<?> s, int x, int y) {
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) s;
		for (Slot slot : s.getMenu().slots) {
			int sx = acc.ss$leftPos() + slot.x, sy = acc.ss$topPos() + slot.y;
			if (slot.isActive() && x >= sx && x < sx + 16 && y >= sy && y < sy + 16) return slot;
		}
		return null;
	}

	private static void moveTo(Ctx c, Screen screen, int[] p) {
		c.pointerMoving = false;
		double dx = p[0] - c.cursorX, dy = p[1] - c.cursorY;
		c.cursorOn = true;
		c.cursorX = p[0];
		c.cursorY = p[1];
		screen.mouseMoved(c.cursorX, c.cursorY);
		if (c.wasHoldingLeft) screen.mouseDragged(button(c, InputConstants.MOUSE_BUTTON_LEFT, 0), dx, dy); // spreading a stack across slots
	}

	/** The middle of the player's first hotbar slot, if this window shows it. */
	private static int @Nullable [] firstHotbarSlot(Screen screen) {
		if (!(screen instanceof AbstractContainerScreen<?> s)) return null;
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) s;
		for (Slot slot : s.getMenu().slots) {
			if (slot.isActive() && slot.getContainerSlot() == 0 && slot.container instanceof net.minecraft.world.entity.player.Inventory) {
				return new int[] {acc.ss$leftPos() + slot.x + 8, acc.ss$topPos() + slot.y + 8};
			}
		}
		return null;
	}

	/**
	 * Where the pointer may go: Legacy4J's limit, the window plus 20 across and 10 down so a click can still land
	 * outside it. Creative's tabs sit above and below the window, as Legacy4J's tab offsets allow for.
	 */
	private static int[] limits(Screen screen) {
		if (!(screen instanceof AbstractContainerScreen<?> s)) return new int[] {0, 0, screen.width - 1, screen.height - 1};
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) s;
		int x0 = acc.ss$leftPos(), y0 = acc.ss$topPos(), x1 = x0 + acc.ss$imageWidth(), y1 = y0 + acc.ss$imageHeight();
		int padY = screen instanceof CreativeModeInventoryScreen ? 32 : 10;
		return new int[] {Math.max(0, x0 - 20), Math.max(0, y0 - padY), Math.min(screen.width - 1, x1 + 20), Math.min(screen.height - 1, y1 + padY)};
	}

	private static int[] nearest(List<int[]> points, double x, double y) {
		int[] best = points.getFirst();
		for (int[] p : points) if (dist(p, x, y) < dist(best, x, y)) best = p;
		return best;
	}

	private static double dist(int[] p, double x, double y) {
		return (p[0] - x) * (p[0] - x) + (p[1] - y) * (p[1] - y);
	}

	/**
	 * The stick moves the pointer, every frame so it's smooth, with Legacy4J's speeds (Layout.pointer). Let go over
	 * a slot or button and it settles onto its middle.
	 */
	static void moveCursor(Ctx c, Pad pad, Screen screen, float ticks) {
		if (!c.cursorOn || c.console != null) return;
		if (!(screen instanceof AbstractContainerScreen<?>) && !widgets(screen).isEmpty()) return; // focus screens
		double[] move = Layout.pointer(pad.lx(), pad.ly(), ticks * 50);
		if (move[0] == 0 && move[1] == 0) {
			if (c.pointerMoving) {
				c.pointerMoving = false;
				int[] r = highlightRect(screen, (int) c.cursorX, (int) c.cursorY);
				if (r != null) moveTo(c, screen, new int[] {r[0] + r[2] / 2, r[1] + r[3] / 2});
			}
			return;
		}
		c.pointerMoving = true;
		int[] lim = limits(screen);
		double x = Math.clamp(c.cursorX + move[0], lim[0], lim[2]), y = Math.clamp(c.cursorY + move[1], lim[1], lim[3]);
		double dx = x - c.cursorX, dy = y - c.cursorY;
		c.cursorX = x;
		c.cursorY = y;
		screen.mouseMoved(c.cursorX, c.cursorY);
		if (c.wasHoldingLeft) screen.mouseDragged(button(c, InputConstants.MOUSE_BUTTON_LEFT, 0), dx, dy); // spreading a stack across slots
	}

	private static void click(Ctx c, Screen screen, int button, int mods) {
		screen.mouseClicked(button(c, button, mods), false);
		screen.mouseReleased(button(c, button, mods));
	}

	private static MouseButtonEvent button(Ctx c, int button, int mods) {
		return new MouseButtonEvent(c.cursorX, c.cursorY, new MouseButtonInfo(button, mods));
	}
}

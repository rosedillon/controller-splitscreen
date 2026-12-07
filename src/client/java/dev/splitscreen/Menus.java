package dev.splitscreen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.splitscreen.mixin.CreativeScreenInvoker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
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
 * Controller menus with no free cursor. Ordinary screens use vanilla's own arrow-key focus (which
 * already knows about lists, scrolling, sliders and tabs); inventories get a highlight that jumps
 * from slot to slot. Only a screen with nothing to select at all falls back to a free cursor.
 */
final class Menus {
	// {scancode, keycode}: screens check the first, text boxes the second.
	static final int[] UP = {InputConstants.KEY_UP, 0x40000052}, DOWN = {InputConstants.KEY_DOWN, 0x40000051},
		LEFT = {InputConstants.KEY_LEFT, 0x40000050}, RIGHT = {InputConstants.KEY_RIGHT, 0x4000004F},
		ENTER = {InputConstants.KEY_RETURN, 0x0D}, BACKSPACE = {InputConstants.KEY_BACKSPACE, 0x08},
		ESCAPE = {InputConstants.KEY_ESCAPE, 0x1B}, TAB = {InputConstants.KEY_TAB, 0x09};
	private static final int[][] ARROWS = {UP, DOWN, LEFT, RIGHT};
	private static final float CURSOR_SPEED = 8F; // free-cursor fallback, gui pixels per tick

	private Menus() {}

	static void key(Screen screen, int[] key, int mods) {
		KeyEvent event = new KeyEvent(key[0], key[1], mods);
		screen.keyPressed(event);
		screen.keyReleased(event);
	}

	/** 0 up, 1 down, 2 left, 3 right, or -1. Fires on press, then repeats while held, like a held key. */
	static int direction(Ctx c, Pad pad) {
		int d = rawDirection(pad);
		if (d != c.navDir) {
			c.navDir = d;
			c.navHold = 0;
			return d;
		}
		if (d < 0) return -1;
		c.navHold++;
		return c.navHold >= 8 && c.navHold % 3 == 0 ? d : -1;
	}

	private static int rawDirection(Pad pad) {
		float lx = pad.lx(), ly = pad.ly();
		boolean stickX = Math.abs(lx) > 0.5F && Math.abs(lx) >= Math.abs(ly), stickY = Math.abs(ly) > 0.5F && !stickX;
		return pad.down(Pad.UP) || (stickY && ly < 0) ? 0
			: pad.down(Pad.DOWN) || (stickY && ly > 0) ? 1
			: pad.down(Pad.LEFT) || (stickX && lx < 0) ? 2
			: pad.down(Pad.RIGHT) || (stickX && lx > 0) ? 3 : -1;
	}

	/** Once per tick while c has a screen open. */
	static void tick(Ctx c, Pad pad, Screen screen) {
		if (c.navScreen != screen) { // a new screen: start fresh
			c.navScreen = screen;
			c.navDir = rawDirection(pad); // a direction still held from before (d-pad left opens chat) doesn't count
			c.navHold = Integer.MIN_VALUE; // ...and doesn't repeat either, until it's let go
			c.wasHoldingLeft = false;
			c.keyboard = wantsKeyboard(screen) ? new Keyboard() : null;
			c.cursorOn = false;
			return; // the press that opened this screen (Start to join, say) isn't meant for it
		}
		if (c.keyboard != null) {
			c.keyboard.tick(c, pad, screen);
			return;
		}
		if (c.capturing) return;
		List<int[]> points = screen instanceof AbstractContainerScreen<?> ? points(screen) : null;
		if (points != null || widgets(screen).isEmpty()) pointer(c, pad, screen, points);
		else focus(c, pad, screen);
		if (pad.pressed(Pad.B) || pad.pressed(Pad.START)) key(screen, ESCAPE, 0);
	}

	/** Chat, signs and books are nothing but typing, so their keyboard opens by itself. */
	private static boolean wantsKeyboard(Screen screen) {
		return screen instanceof ChatScreen || screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen;
	}

	// ---- ordinary screens: vanilla focus navigation ----

	private static void focus(Ctx c, Pad pad, Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		c.cursorOn = false;
		int dir = direction(c, pad);
		if (dir >= 0) {
			mc.setLastInputType(InputType.KEYBOARD_ARROW); // shows the focus outline
			// A focused text box would keep left/right to move its caret, trapping the d-pad. On a controller
			// it's typed in with the on-screen keyboard (A), so the d-pad always moves between widgets.
			if (focused(screen) instanceof AbstractWidget box && isText(box) && box.active) {
				box.active = false;
				try {
					key(screen, ARROWS[dir], 0);
				} finally {
					box.active = true;
				}
			} else {
				key(screen, ARROWS[dir], 0);
			}
		}
		if (pad.pressed(Pad.A)) {
			mc.setLastInputType(InputType.KEYBOARD_ARROW);
			GuiEventListener focused = focused(screen);
			if (focused == null) key(screen, DOWN, 0); // nothing picked yet: pick the first thing
			else if (isText(focused)) c.keyboard = new Keyboard();
			else key(screen, ENTER, 0);
		}
		// Tabbed screens (world creation, some options) switch tabs with Ctrl+Tab.
		if (pad.pressed(Pad.RB)) key(screen, TAB, InputConstants.MOD_CONTROL);
		if (pad.pressed(Pad.LB)) key(screen, TAB, InputConstants.MOD_CONTROL | InputConstants.MOD_SHIFT);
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
		for (AbstractWidget w : widgets(screen)) points.add(new int[] {w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2});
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
		if (points != null && !points.isEmpty()) {
			int[] here = nearest(points, c.cursorOn ? c.cursorX : screen.width / 2.0, c.cursorOn ? c.cursorY : screen.height / 2.0);
			if (!c.cursorOn || here[0] != (int) c.cursorX || here[1] != (int) c.cursorY) moveTo(c, screen, here); // first look, or the layout moved
			int dir = direction(c, pad);
			int[] next = dir >= 0 ? Layout.step(points, (int) c.cursorX, (int) c.cursorY, dir) : null;
			if (next != null) moveTo(c, screen, next);
		} else if (!c.cursorOn) { // nothing to snap to: a free cursor, moved in frame()
			c.cursorOn = true;
			c.cursorX = screen.width / 2.0;
			c.cursorY = screen.height / 2.0;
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
		if (pad.pressed(Pad.RT)) drop(screen, 0); // one of the item under the highlight
		if (pad.pressed(Pad.RB) && !creative) drop(screen, InputConstants.MOD_CONTROL); // the whole stack, like Ctrl+Q
		if (creative && (pad.pressed(Pad.LB) || pad.pressed(Pad.RB))) {
			List<CreativeModeTab> tabs = CreativeModeTabs.tabs();
			int i = tabs.indexOf(CreativeScreenInvoker.ss$selectedTab());
			((CreativeScreenInvoker) screen).ss$selectTab(tabs.get(Math.floorMod(i + (pad.pressed(Pad.RB) ? 1 : -1), tabs.size())));
		}
	}

	private static void drop(Screen screen, int mods) {
		int key = InputConstants.getKey(Minecraft.getInstance().options.keyDrop.saveString()).getValue();
		screen.keyPressed(new KeyEvent(key, 0, mods));
	}

	private static void moveTo(Ctx c, Screen screen, int[] p) {
		double dx = p[0] - c.cursorX, dy = p[1] - c.cursorY;
		c.cursorOn = true;
		c.cursorX = p[0];
		c.cursorY = p[1];
		screen.mouseMoved(c.cursorX, c.cursorY);
		if (c.wasHoldingLeft) screen.mouseDragged(button(c, InputConstants.MOUSE_BUTTON_LEFT, 0), dx, dy); // spreading a stack across slots
	}

	private static int[] nearest(List<int[]> points, double x, double y) {
		int[] best = points.getFirst();
		for (int[] p : points) if (dist(p, x, y) < dist(best, x, y)) best = p;
		return best;
	}

	private static double dist(int[] p, double x, double y) {
		return (p[0] - x) * (p[0] - x) + (p[1] - y) * (p[1] - y);
	}

	/** Free-cursor fallback, every frame. */
	static void moveCursor(Ctx c, Pad pad, Screen screen, float ticks) {
		if (!c.cursorOn || screen instanceof AbstractContainerScreen<?> || !widgets(screen).isEmpty()) return;
		double dx = pad.lx() * CURSOR_SPEED * ticks, dy = pad.ly() * CURSOR_SPEED * ticks;
		if (dx == 0 && dy == 0) return;
		c.cursorX = Math.clamp(c.cursorX + dx, 0, screen.width - 1);
		c.cursorY = Math.clamp(c.cursorY + dy, 0, screen.height - 1);
		screen.mouseMoved(c.cursorX, c.cursorY);
		if (c.wasHoldingLeft) screen.mouseDragged(button(c, InputConstants.MOUSE_BUTTON_LEFT, 0), dx, dy);
	}

	private static void click(Ctx c, Screen screen, int button, int mods) {
		screen.mouseClicked(button(c, button, mods), false);
		screen.mouseReleased(button(c, button, mods));
	}

	private static MouseButtonEvent button(Ctx c, int button, int mods) {
		return new MouseButtonEvent(c.cursorX, c.cursorY, new MouseButtonInfo(button, mods));
	}
}

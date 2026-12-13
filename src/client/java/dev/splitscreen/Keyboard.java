package dev.splitscreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.network.chat.Component;

/**
 * An on-screen keyboard inside one player's own view, so typing never covers anyone else's screen.
 * It types into whatever the screen behind it has focused, the same way a real keyboard would.
 */
final class Keyboard {
	private static final String[] KEYS = {"1234567890", "qwertyuiop", "asdfghjkl'", "zxcvbnm,./"};
	private static final String[] SHIFTED = {"!@#$%^&*()", "QWERTYUIOP", "ASDFGHJKL\"", "ZXCVBNM-:?"};
	private static final String[] BOTTOM = {"Shift", "Space", "Delete", "Done"};
	private static final int[] BOTTOM_START = {0, 2, 6, 8}, BOTTOM_WIDTH = {2, 4, 2, 2}; // in key columns, out of 10

	private int row = 1, col; // start on "q"
	private boolean shift;

	void tick(Ctx c, Pad pad, Screen screen) {
		switch (Menus.direction(c, pad)) {
			case 0 -> this.row = Math.floorMod(this.row - 1, 5);
			case 1 -> this.row = Math.floorMod(this.row + 1, 5);
			case 2 -> this.col = this.row == 4 ? BOTTOM_START[Math.floorMod(bottomKey() - 1, 4)] : Math.floorMod(this.col - 1, 10);
			case 3 -> this.col = this.row == 4 ? BOTTOM_START[Math.floorMod(bottomKey() + 1, 4)] : Math.floorMod(this.col + 1, 10);
			default -> {}
		}
		if (this.row == 4) this.col = BOTTOM_START[bottomKey()];

		if (pad.pressed(Pad.A)) {
			if (this.row < 4) type(screen, (this.shift ? SHIFTED : KEYS)[this.row].charAt(this.col));
			else switch (bottomKey()) {
				case 0 -> this.shift();
				case 1 -> this.space(screen);
				case 2 -> this.backspace(screen);
				default -> c.keyboard = null;
			}
		}
		if (pad.pressed(Pad.X)) this.backspace(screen);
		if (pad.pressed(Pad.Y)) this.space(screen);
		if (pad.pressed(Pad.LT)) this.shift();
		if (pad.pressed(Pad.LB)) Menus.key(screen, Menus.LEFT, 0);
		if (pad.pressed(Pad.RB)) Menus.key(screen, Menus.RIGHT, 0);
		if (pad.pressed(Pad.START)) Menus.key(screen, Menus.ENTER, 0); // send the chat message, next sign line...
		if (pad.pressed(Pad.B)) {
			Menus.sound("back");
			c.keyboard = null;
		}
	}

	private void shift() {
		this.shift = !this.shift;
		Menus.sound(this.shift ? "shift_lock" : "shift_unlock");
	}

	private void space(Screen screen) {
		type(screen, ' ');
		Menus.sound("space");
	}

	private void backspace(Screen screen) {
		Menus.key(screen, Menus.BACKSPACE, 0);
		Menus.sound("backspace");
	}

	private int bottomKey() {
		for (int k = 3; k >= 0; k--) if (this.col >= BOTTOM_START[k]) return k;
		return 0;
	}

	private void type(Screen screen, char ch) {
		screen.charTyped(new CharacterEvent(ch));
		if (this.shift && Character.isLetter(ch)) this.shift = false; // one capital, like a phone
	}

	/** Keys are Minecraft's own buttons. */
	private static final net.minecraft.resources.Identifier KEY = net.minecraft.resources.Identifier.withDefaultNamespace("widget/button"),
		KEY_LIT = net.minecraft.resources.Identifier.withDefaultNamespace("widget/button_highlighted");

	void draw(GuiGraphicsExtractor g, Ctx c, Screen screen) {
		Font font = Minecraft.getInstance().font;
		int keyW = Math.min(24, (screen.width - 12) / 10), keyH = 16, gap = 2;
		int w = keyW * 10, h = 5 * (keyH + gap) + 26;
		int x = (screen.width - w) / 2;
		var focused = Menus.focused(screen);
		// Stay out of the way of the box being typed in (chat lives at the bottom).
		boolean top = focused instanceof AbstractWidget fw && fw.getY() > screen.height / 2;
		int y = top ? 8 : screen.height - h - 12;
		g.nextStratum();
		Gfx.panel(g, x - 6, y - 6, w + 12, h + 16);

		if (focused instanceof EditBox box) { // what you've typed so far, since the box itself may be hidden
			String text = font.plainSubstrByWidth(box.getValue(), w - 12, true) + "_";
			g.fill(x, y, x + w, y + 14, 0xFFA0A0A0); // a text box, as Minecraft draws one
			g.fill(x + 1, y + 1, x + w - 1, y + 13, 0xFF000000);
			g.text(font, text, x + 4, y + 3, 0xFFE0E0E0);
		}
		int ky = y + 18;
		for (int r = 0; r < 5; r++) {
			for (int k = 0; k < (r < 4 ? 10 : 4); k++) {
				int start = r < 4 ? k : BOTTOM_START[k], span = r < 4 ? 1 : BOTTOM_WIDTH[k];
				int kx = x + start * keyW;
				boolean selected = r == this.row && (r < 4 ? k == this.col : k == bottomKey());
				boolean on = r == 4 && k == 0 && this.shift;
				g.blitSprite(RenderPipelines.GUI_TEXTURED, selected ? KEY_LIT : KEY, kx, ky, span * keyW, keyH);
				String label = r < 4 ? String.valueOf((this.shift ? SHIFTED : KEYS)[r].charAt(k)) : BOTTOM[k];
				g.centeredText(font, label, kx + span * keyW / 2, ky + 4, on ? 0xFFFFFF55 : 0xFFFFFFFF);
			}
			ky += keyH + gap;
		}
		int style = Gfx.style(c);
		Component hints = Component.empty()
			.append(Gfx.button(Pad.X, style)).append(" Delete  ")
			.append(Gfx.button(Pad.Y, style)).append(" Space  ")
			.append(Gfx.button(Pad.START, style)).append(" Enter  ")
			.append(Gfx.button(Pad.B, style)).append(" Close");
		g.text(font, hints, x + w / 2 - font.width(hints) / 2, ky + 1, Gfx.LABEL, false);
	}
}

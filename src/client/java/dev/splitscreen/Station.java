package dev.splitscreen;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A console-edition screen standing in for a vanilla window on a controller: crafting, the stonecutter, the loom
 * and trading. Each is one window in Minecraft's own grey, with a row of choices along the top, what the choice
 * takes and makes bottom left, and the player's inventory bottom right. Everything it does is ordinary slot
 * clicks and the window's own buttons, as if done by hand, so it works on any server.
 */
abstract class Station {
	/** The window at full size: its tabs above, the row of choices, and the two panels under it. */
	static final int PW = 352, PH = 165, TAB_H = 24, ROW_Y = 22, BTN = 24, LOW_Y = 56, LOW_H = 102, LEFT_W = 164, RIGHT_X = 175, RIGHT_W = 170;
	static final int GREY_SLOT = 0xFF6E6E6E, RED_SLOT = 0xFFD13838;
	private static final int REPEAT_DELAY = 8, REPEAT_EVERY = 4;

	protected final Ctx c;
	protected int ticks, flash, lastMade = -100;
	private int heldFor;
	private @Nullable Component note;
	private int noteAt;

	Station(Ctx c) {
		this.c = c;
	}

	abstract void tick(Pad pad, AbstractContainerScreen<?> screen);

	abstract void draw(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen);

	/** The console screen for a window, if it has one and the player wants them: crafting (not in creative), stonecutter, loom, trading. */
	static @Nullable Station open(Ctx c, AbstractContainerScreen<?> s) {
		if (!c.profile().consoleScreens) return null;
		AbstractContainerMenu menu = s.getMenu();
		if (Crafting.available(s)) return new Crafting(c, (AbstractCraftingMenu) menu);
		if (menu instanceof StonecutterMenu m) return new Stonecutting(c, m);
		if (menu instanceof LoomMenu m) return new Weaving(c, m);
		if (menu instanceof MerchantMenu m) return new Trading(c, m);
		return null;
	}

	/** What LT calls the console screen from the ordinary window, or null if there isn't one. */
	static @Nullable String name(Ctx c, AbstractContainerScreen<?> s) {
		if (!c.profile().consoleScreens) return null;
		AbstractContainerMenu menu = s.getMenu();
		if (Crafting.available(s)) return "Crafting";
		if (menu instanceof StonecutterMenu) return "Stonecutter";
		if (menu instanceof LoomMenu) return "Loom";
		if (menu instanceof MerchantMenu) return "Trading";
		return null;
	}

	// ---- input ----

	/** A press of A, or a repeat while it's held: time to make one more. */
	protected boolean wantOne(Pad pad) {
		if (pad.down(Pad.A)) this.heldFor++;
		else this.heldFor = 0;
		boolean want = pad.pressed(Pad.A) || (this.heldFor > REPEAT_DELAY && (this.heldFor - REPEAT_DELAY) % REPEAT_EVERY == 0);
		return want && this.ticks - this.lastMade >= REPEAT_EVERY;
	}

	/** Say why something can't be done, with the console's "can't" sound. */
	protected void fail(Component text) {
		this.say(text);
		Menus.sound("craft_fail");
	}

	protected void say(Component text) {
		this.note = text;
		this.noteAt = this.ticks;
	}

	/** Something said in the last two seconds, shown in place of the usual status line. */
	protected @Nullable Component note() {
		return this.note != null && this.ticks - this.noteAt < 40 ? this.note : null;
	}

	protected static void moved() {
		Menus.tick(1.8F);
	}

	/** A sound, a flash on the result and a tap of rumble for each thing made. */
	protected void made() {
		this.lastMade = this.ticks;
		this.flash = 6;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 1.0F + (float) Math.random() * 0.2F, 0.5F));
		if (this.c.pad != null && this.c.profile().rumble) this.c.pad.rumble(0.15F, 0.3F, 60);
	}

	// ---- slots ----

	static void click(AbstractContainerMenu menu, int slot, int button, ContainerInput input) {
		Minecraft mc = Minecraft.getInstance();
		mc.gameMode.handleContainerInput(menu.containerId, slot, button, input, mc.player);
	}

	/** The window's own button (a stonecutter recipe, a loom pattern), here and on the server, as a click on it does. */
	static void button(AbstractContainerMenu menu, int id) {
		Minecraft mc = Minecraft.getInstance();
		if (menu.clickMenuButton(mc.player, id)) mc.gameMode.handleInventoryButtonClick(menu.containerId, id);
	}

	/** The player's 36 inventory slots in this window (not armour or the offhand). */
	static List<Slot> inventory(AbstractContainerMenu menu) {
		return menu.slots.stream().filter(s -> s.container instanceof Inventory && s.getContainerSlot() < Inventory.INVENTORY_SIZE).toList();
	}

	/** How many of an item the player has. */
	static int count(AbstractContainerMenu menu, java.util.function.Predicate<ItemStack> what) {
		int n = 0;
		for (Slot s : inventory(menu)) if (!s.getItem().isEmpty() && what.test(s.getItem())) n += s.getItem().getCount();
		return n;
	}

	/** Empty a slot back into the inventory. False if it's still full: there was no room. */
	static boolean clear(AbstractContainerMenu menu, Slot slot) {
		if (slot.hasItem()) click(menu, slot.index, 0, ContainerInput.QUICK_MOVE);
		return !slot.hasItem();
	}

	/** Take as many as can be made from a result slot (a shift-click). False if none fit in the inventory. */
	static boolean takeAll(AbstractContainerMenu menu, Slot result) {
		ItemStack made = result.getItem().copy();
		if (made.isEmpty()) return false;
		int before = count(menu, s -> ItemStack.isSameItemSameComponents(s, made));
		click(menu, result.index, 0, ContainerInput.QUICK_MOVE);
		return count(menu, s -> ItemStack.isSameItemSameComponents(s, made)) > before;
	}

	/** Put one (or a whole stack) of something from the inventory into a slot. False if there's none. */
	static boolean put(AbstractContainerMenu menu, java.util.function.Predicate<ItemStack> what, Slot target, boolean one) {
		for (Slot from : inventory(menu)) {
			if (from.getItem().isEmpty() || !what.test(from.getItem())) continue;
			click(menu, from.index, 0, ContainerInput.PICKUP);
			click(menu, target.index, one ? 1 : 0, ContainerInput.PICKUP);
			if (!menu.getCarried().isEmpty()) click(menu, from.index, 0, ContainerInput.PICKUP); // the rest goes back
			return true;
		}
		return false;
	}

	/**
	 * Take what a result slot holds into the inventory, once: pick it up and put it down where it stacks, or in an
	 * empty slot. False if there's nothing to take or nowhere to put it.
	 */
	static boolean takeOne(AbstractContainerMenu menu, Slot result) {
		ItemStack made = result.getItem();
		if (made.isEmpty()) return false;
		Slot to = null;
		for (Slot s : inventory(menu)) {
			ItemStack there = s.getItem();
			if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, made) && there.getCount() + made.getCount() <= there.getMaxStackSize()) {
				to = s;
				break;
			}
		}
		if (to == null) for (Slot s : inventory(menu)) if (s.getItem().isEmpty()) {
			to = s;
			break;
		}
		if (to == null) return false;
		click(menu, result.index, 0, ContainerInput.PICKUP);
		click(menu, to.index, 0, ContainerInput.PICKUP);
		return true;
	}

	static boolean holding(AbstractContainerMenu menu) {
		return !menu.getCarried().isEmpty();
	}

	// ---- drawing ----

	/**
	 * Start drawing the window: shrunk to fit a small view (never grown, so Minecraft's pixels stay sharp), centred,
	 * with room for its tabs above and the button hints below. Draw at (0, 0) to (PW, PH), then call end().
	 * Returns where the hints go, in screen coordinates.
	 */
	static int begin(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen, int tabs) {
		g.nextStratum();
		// The hints go under the window, and both stay above the hotbar and hearts, which show through.
		var hud = Minecraft.getInstance().gui.hud;
		int hintH = 14, room = screen.height - (hud.isHidden() ? 0 : 40 + Split.hudLift());
		float s = Math.min(1F, Math.min((screen.width - 8) / (float) PW, (room - 10 - hintH) / (float) (PH + tabs)));
		float ox = (screen.width - PW * s) / 2F;
		float oy = Math.max(4F, (room - hintH - (PH + tabs) * s) / 2F) + tabs * s;
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(s);
		return Math.round(oy + PH * s) + 5;
	}

	static void end(GuiGraphicsExtractor g) {
		g.pose().popMatrix();
	}

	/** The window with its two sunken panels and the inventory in the right-hand one. */
	static void frame(GuiGraphicsExtractor g, Font font) {
		Gfx.panel(g, 0, 0, PW, PH);
		Gfx.recess(g, 7, LOW_Y, LEFT_W, LOW_H);
		Gfx.recess(g, RIGHT_X, LOW_Y, RIGHT_W, LOW_H);
		var player = Minecraft.getInstance().player;
		Gfx.label(g, font, Component.translatable("container.inventory"), RIGHT_X + RIGHT_W / 2, LOW_Y + 6, RIGHT_W - 8);
		if (player == null) return;
		Inventory inv = player.getInventory();
		int x0 = RIGHT_X + (RIGHT_W - 9 * 18) / 2, y0 = LOW_Y + 18;
		for (int i = 0; i < 36; i++) {
			int col = i % 9, row = i < 9 ? 3 : i / 9 - 1;
			int sx = x0 + col * 18, sy = y0 + row * 18 + (i < 9 ? 4 : 0); // the hotbar last, a little apart
			Gfx.slot(g, sx, sy, 18, Gfx.SLOT);
			ItemStack st = inv.getItem(i);
			if (!st.isEmpty()) {
				g.item(st, sx + 1, sy + 1);
				g.itemDecorations(font, st, sx + 1, sy + 1);
			}
		}
	}

	/** A row of tabs above the window, each with an item icon; the chosen one stands taller and joins the window. */
	static void tabs(GuiGraphicsExtractor g, List<ItemStack> icons, int chosen, boolean behind) {
		int tabW = Math.min(40, (PW - 12) / Math.max(1, icons.size()));
		for (int t = 0; t < icons.size(); t++) {
			if ((t == chosen) == behind) continue;
			int tx = 6 + t * tabW;
			boolean on = t == chosen;
			tab(g, tx, on ? -TAB_H : -TAB_H + 4, tabW - 2, TAB_H, on);
			g.item(icons.get(t), tx + (tabW - 2 - 16) / 2, on ? -TAB_H + 5 : -TAB_H + 9);
		}
	}

	/** Draw the tabs behind the window, then the window, then the chosen tab over its top edge. */
	static void frameWithTabs(GuiGraphicsExtractor g, Font font, List<ItemStack> icons, int chosen) {
		tabs(g, icons, chosen, true);
		frame(g, font);
		tabs(g, icons, chosen, false);
	}

	private static void tab(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean on) {
		int body = on ? Gfx.PANEL : 0xFF9C9C9C, light = on ? Gfx.LIGHT : 0xFFD1D1D1;
		g.fill(x + 2, y, x + w - 2, y + 1, 0xFF000000);
		g.fill(x, y + 2, x + 1, y + h, 0xFF000000);
		g.fill(x + w - 1, y + 2, x + w, y + h, 0xFF000000);
		g.fill(x + 1, y + 1, x + 2, y + 2, 0xFF000000);
		g.fill(x + w - 2, y + 1, x + w - 1, y + 2, 0xFF000000);
		g.fill(x + 1, y + 2, x + w - 1, y + h + (on ? 3 : 0), body);
		g.fill(x + 2, y + 1, x + w - 2, y + 2, body);
		g.fill(x + 2, y + 1, x + w - 3, y + 3, light);
		g.fill(x + 1, y + 2, x + 3, y + h + (on ? 3 : 0), light);
		g.fill(x + w - 3, y + 3, x + w - 1, y + h + (on ? 1 : 0), Gfx.SHADE);
	}

	/** How many slots fit along the row, where it starts, and the first one shown so the chosen one stays in view. */
	static int rowVisible() {
		return (PW - 24) / BTN;
	}

	static int rowX() {
		return (PW - rowVisible() * BTN) / 2;
	}

	static int rowFirst(int chosen, int size) {
		int visible = rowVisible();
		return Math.clamp(chosen - visible / 2, 0, Math.max(0, size - visible));
	}

	/**
	 * The row of choices: each an item in a slot, grey where it can't be made, the chosen one in the selection
	 * frame. Only the ones in view are asked for. Scroll arrows show at either end when there's more. Returns the
	 * chosen slot's x, or -1.
	 */
	static int row(GuiGraphicsExtractor g, int size, java.util.function.IntFunction<ItemStack> item, java.util.function.IntPredicate can, int chosen, int y) {
		int visible = rowVisible(), rowX = rowX(), first = rowFirst(chosen, size), at = -1;
		for (int k = 0; k < visible && first + k < size; k++) {
			int i = first + k, bx = rowX + k * BTN;
			boolean ok = can.test(i);
			Gfx.slot(g, bx, y, BTN, ok ? Gfx.SLOT : GREY_SLOT);
			g.item(item.apply(i), bx + 4, y + 4);
			if (!ok) g.fill(bx + 1, y + 1, bx + BTN - 1, y + BTN - 1, 0x806E6E6E);
			if (i == chosen) at = bx;
		}
		if (first > 0) arrow(g, rowX - 6, y + BTN / 2, -1);
		if (first + visible < size) arrow(g, rowX + visible * BTN + 5, y + BTN / 2, 1);
		if (at >= 0) Gfx.selection(g, at, y, BTN, BTN);
		return at;
	}

	/** A result slot, 32 across, with its item drawn large and the count at its usual size. */
	void bigSlot(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y, int body) {
		Gfx.slot(g, x, y, 32, body);
		if (!stack.isEmpty()) {
			g.pose().pushMatrix();
			g.pose().translate(x + 4, y + 4);
			g.pose().scale(1.5F);
			g.item(stack, 0, 0);
			g.pose().popMatrix();
			g.itemDecorations(font, stack, x + 14, y + 14);
		}
		if (this.flash > 0) g.fill(x + 1, y + 1, x + 31, y + 31, ((this.flash * 30) << 24) | 0xFFFFFF);
	}

	/** The arrow from what goes in to what comes out, as in the crafting table's window. */
	static void bigArrow(GuiGraphicsExtractor g, int x, int midY) {
		g.fill(x, midY - 2, x + 10, midY + 2, Gfx.SLOT);
		for (int k = 0; k < 7; k++) g.fill(x + 9 + k, midY - 6 + k, x + 10 + k, midY + 6 - k, Gfx.SLOT);
	}

	/** A line of label text centred in the left panel, in red when it's bad news. */
	static void status(GuiGraphicsExtractor g, Font font, Component text, boolean bad, int y) {
		var line = font.split(text, LEFT_W - 8).getFirst();
		g.text(font, line, 7 + LEFT_W / 2 - font.width(line) / 2, y, bad ? Gfx.WARNING : Gfx.LABEL, false);
	}

	/** A small solid triangle pointing up (-1) or down (1). */
	static void triangle(GuiGraphicsExtractor g, int cx, int y, int dir) {
		for (int k = 0; k < 3; k++) {
			int row = dir < 0 ? y + k : y + 2 - k;
			g.fill(cx - 1 - k, row, cx + 1 + k, row + 1, Gfx.LABEL);
		}
	}

	/** A small solid triangle pointing left (-1) or right (1). */
	static void arrow(GuiGraphicsExtractor g, int x, int cy, int dir) {
		for (int k = 0; k < 4; k++) {
			int col = dir < 0 ? x + k : x + 3 - k;
			g.fill(col, cy - 1 - k, col + 1, cy + 1 + k, Gfx.LABEL);
		}
	}

	void hints(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen, int y, List<Object[]> hints) {
		Gfx.hintBar(g, this.c, screen.width / 2, y, screen.width, hints);
	}
}

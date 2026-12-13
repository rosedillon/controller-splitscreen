package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/**
 * The stonecutter, console style: a tab for each kind of stone you're carrying, a row of what it cuts into, and A
 * to cut one (hold to keep going) or Y to cut the whole stack.
 */
final class Stonecutting extends Station {
	/** One thing a stone cuts into: the stonecutter's button for it, and what it makes. */
	private record Cut(int button, ItemStack result) {}

	private record Stone(Item item, List<Cut> cuts) {}

	private final StonecutterMenu menu;
	private List<Stone> stones = List.of();
	private int tab, at;
	/** A cut asked for, waiting on the server: only it knows the recipes, so it fills the result slot a moment later. */
	private boolean waiting, waitingAll;
	private int waitSince;

	Stonecutting(Ctx c, StonecutterMenu menu) {
		super(c);
		this.menu = menu;
		this.refresh();
	}

	/** What the player's stones can become, from the same recipe list the stonecutter itself uses. */
	private void refresh() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Item was = this.stones.isEmpty() ? null : this.stones.get(this.tab).item();
		var recipes = mc.level.recipeAccess().stonecutterRecipes();
		var ctx = SlotDisplayContext.fromLevel(mc.level);
		List<Stone> out = new ArrayList<>();
		List<Slot> sources = new ArrayList<>(inventory(this.menu));
		sources.add(this.menu.getSlot(StonecutterMenu.INPUT_SLOT)); // what's already in it counts too
		for (Slot s : sources) {
			ItemStack st = s.getItem();
			if (st.isEmpty() || out.stream().anyMatch(o -> o.item() == st.getItem())) continue;
			var set = recipes.selectByInput(st);
			if (set.isEmpty()) continue;
			List<Cut> cuts = new ArrayList<>();
			for (int i = 0; i < set.entries().size(); i++) {
				ItemStack result = set.entries().get(i).recipe().optionDisplay().resolveForFirstStack(ctx);
				if (!result.isEmpty()) cuts.add(new Cut(i, result));
			}
			if (!cuts.isEmpty()) out.add(new Stone(st.getItem(), cuts));
		}
		this.stones = out;
		int keep = was == null ? -1 : indexOf(out, was);
		this.tab = keep >= 0 ? keep : Math.min(this.tab, Math.max(0, out.size() - 1));
		if (!out.isEmpty()) this.at = Math.min(this.at, out.get(this.tab).cuts().size() - 1);
	}

	private static int indexOf(List<Stone> stones, Item item) {
		for (int i = 0; i < stones.size(); i++) if (stones.get(i).item() == item) return i;
		return -1;
	}

	@Override
	void tick(Pad pad, AbstractContainerScreen<?> screen) {
		this.ticks++;
		if (this.flash > 0) this.flash--;
		if (this.ticks % 5 == 0) this.refresh();
		if (this.waiting) {
			this.collect();
			return;
		}
		if (this.stones.isEmpty()) return;
		Stone stone = this.stones.get(this.tab);
		int before = this.tab * 1000 + this.at;
		switch (Menus.direction(this.c, pad)) {
			case 2 -> this.at = Math.floorMod(this.at - 1, stone.cuts().size());
			case 3 -> this.at = Math.floorMod(this.at + 1, stone.cuts().size());
			default -> {}
		}
		if (pad.pressed(Pad.LB) || pad.pressed(Pad.RB)) {
			this.tab = Math.floorMod(this.tab + (pad.pressed(Pad.RB) ? 1 : -1), this.stones.size());
			this.at = 0;
		}
		if (before != this.tab * 1000 + this.at) moved();
		stone = this.stones.get(this.tab);
		Cut cut = stone.cuts().get(Math.min(this.at, stone.cuts().size() - 1));
		if (pad.pressed(Pad.Y)) this.cut(stone, cut, true);
		else if (this.wantOne(pad)) this.cut(stone, cut, false);
	}

	/** Stone into the cutter (unless it's already there), the cut chosen, and the result taken: once, or the lot. */
	private void cut(Stone stone, Cut cut, boolean all) {
		if (holding(this.menu)) {
			this.fail(Component.literal("Put down what you're holding first"));
			return;
		}
		Slot input = this.menu.getSlot(StonecutterMenu.INPUT_SLOT), result = this.menu.getSlot(StonecutterMenu.RESULT_SLOT);
		if (input.hasItem() && !input.getItem().is(stone.item()) && !clear(this.menu, input)) {
			this.fail(Component.literal("Your inventory is full"));
			return;
		}
		if (!input.hasItem() && !put(this.menu, s -> s.is(stone.item()), input, false)) {
			this.fail(Component.literal("You've run out"));
			return;
		}
		if (this.menu.getSelectedRecipeIndex() != cut.button()) button(this.menu, cut.button());
		this.waiting = true;
		this.waitingAll = all;
		this.waitSince = this.ticks;
		this.collect();
	}

	/** Once the result is there, take it: once, or the whole stack's worth. */
	private void collect() {
		Slot result = this.menu.getSlot(StonecutterMenu.RESULT_SLOT);
		if (result.getItem().isEmpty()) {
			if (this.ticks - this.waitSince > 20) {
				this.waiting = false;
				this.fail(Component.literal("Can't cut that"));
			}
			return;
		}
		this.waiting = false;
		if (this.waitingAll ? !takeAll(this.menu, result) : !takeOne(this.menu, result)) {
			this.fail(Component.literal("Your inventory is full"));
			return;
		}
		this.made();
	}

	@Override
	void draw(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen) {
		Font font = Minecraft.getInstance().font;
		int hintY = begin(g, screen, TAB_H);
		frameWithTabs(g, font, this.stones.stream().map(s -> new ItemStack(s.item())).toList(), this.tab);
		if (this.stones.isEmpty()) {
			Gfx.label(g, font, Component.translatable("container.stonecutter"), PW / 2, 8, PW - 16);
			Gfx.label(g, font, Component.literal("Nothing you're carrying can be cut"), 7 + LEFT_W / 2, LOW_Y + LOW_H / 2 - 4, LEFT_W - 8);
		} else {
			Stone stone = this.stones.get(this.tab);
			Cut cut = stone.cuts().get(Math.min(this.at, stone.cuts().size() - 1));
			Gfx.label(g, font, Component.translatable("container.stonecutter"), PW / 2, 8, PW - 16);
			row(g, stone.cuts().size(), i -> stone.cuts().get(i).result(), i -> true, this.at, ROW_Y);

			Gfx.label(g, font, cut.result().getHoverName(), 7 + LEFT_W / 2, LOW_Y + 6, LEFT_W - 8);
			int blockW = 20 + 8 + 16 + 8 + 32, x = 7 + (LEFT_W - blockW) / 2, mid = LOW_Y + 18 + 30;
			Gfx.slot(g, x, mid - 10, 20, Gfx.SLOT);
			g.fakeItem(new ItemStack(stone.item()), x + 2, mid - 8);
			bigArrow(g, x + 28, mid);
			this.bigSlot(g, font, cut.result(), x + 52, mid - 16, Gfx.SLOT);
			int have = count(this.menu, s -> s.is(stone.item())) + (this.menu.getSlot(StonecutterMenu.INPUT_SLOT).getItem().is(stone.item()) ? this.menu.getSlot(StonecutterMenu.INPUT_SLOT).getItem().getCount() : 0);
			Component note = this.note();
			status(g, font, note != null ? note : Component.literal("Makes " + cut.result().getCount() + "  ·  You have " + have), false, LOW_Y + LOW_H - 14);
		}
		end(g);
		List<Object[]> hints = new ArrayList<>();
		hints.add(new Object[] {Pad.A, "Cut"});
		hints.add(new Object[] {Pad.B, "Exit"});
		if (this.stones.size() > 1) hints.add(new Object[] {new int[] {Pad.LB, Pad.RB}, "Stone"});
		hints.add(new Object[] {Pad.Y, "Cut stack"});
		hints.add(new Object[] {Pad.LT, "Inventory"});
		this.hints(g, screen, hintY, hints);
	}
}

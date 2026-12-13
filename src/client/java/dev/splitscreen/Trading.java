package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Trading, console style: the trader's offers along the row, what the chosen one costs and gives below, and A to
 * trade once (hold to keep going) or Y to trade as many times as the payment you put up allows.
 */
final class Trading extends Station {
	private static final Identifier XP_BACK = Identifier.withDefaultNamespace("container/villager/experience_bar_background"),
		XP_NOW = Identifier.withDefaultNamespace("container/villager/experience_bar_current"),
		XP_NEXT = Identifier.withDefaultNamespace("container/villager/experience_bar_result");

	private final MerchantMenu menu;
	private int at;

	Trading(Ctx c, MerchantMenu menu) {
		super(c);
		this.menu = menu;
	}

	/** How many of what a cost asks for the player has, counting what's already in the payment slots. */
	private int have(ItemCost cost) {
		int n = count(this.menu, cost::test);
		for (int i = 0; i < 2; i++) {
			ItemStack paid = this.menu.getSlot(i).getItem();
			if (!paid.isEmpty() && cost.test(paid)) n += paid.getCount();
		}
		return n;
	}

	private boolean affordable(MerchantOffer o) {
		if (o.isOutOfStock() || this.have(o.getItemCostA()) < o.getCostA().getCount()) return false;
		return o.getItemCostB().map(b -> this.have(b) >= o.getCostB().getCount()).orElse(true);
	}

	@Override
	void tick(Pad pad, AbstractContainerScreen<?> screen) {
		this.ticks++;
		if (this.flash > 0) this.flash--;
		var offers = this.menu.getOffers();
		if (offers.isEmpty()) return;
		this.at = Math.min(this.at, offers.size() - 1);
		int before = this.at;
		switch (Menus.direction(this.c, pad)) {
			case 2 -> this.at = Math.floorMod(this.at - 1, offers.size());
			case 3 -> this.at = Math.floorMod(this.at + 1, offers.size());
			default -> {}
		}
		if (before != this.at) moved();
		if (pad.pressed(Pad.Y)) this.trade(true);
		else if (this.wantOne(pad)) this.trade(false);
	}

	/** Choose the offer (which moves the payment into place, here and on the server), then take what it gives. */
	private void trade(boolean all) {
		MerchantOffer o = this.menu.getOffers().get(this.at);
		if (o.isOutOfStock()) {
			this.fail(Component.literal("Out of stock"));
			return;
		}
		if (holding(this.menu)) {
			this.fail(Component.literal("Put down what you're holding first"));
			return;
		}
		this.menu.setSelectionHint(this.at);
		this.menu.tryMoveItems(this.at);
		Minecraft.getInstance().getConnection().send(new ServerboundSelectTradePacket(this.at));
		Slot result = this.menu.getSlot(2);
		if (result.getItem().isEmpty()) {
			this.fail(Component.literal("You can't afford that"));
			return;
		}
		if (all ? !takeAll(this.menu, result) : !takeOne(this.menu, result)) {
			this.fail(Component.literal("Your inventory is full"));
			return;
		}
		this.made();
	}

	@Override
	void draw(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen) {
		Font font = Minecraft.getInstance().font;
		int hintY = begin(g, screen, 0);
		frame(g, font);
		int level = this.menu.getTraderLevel();
		Component title = this.menu.showProgressBar() && level > 0
			? Component.translatable("merchant.title", screen.getTitle(), Component.translatable("merchant.level." + level)) : screen.getTitle();
		Gfx.label(g, font, title, PW / 2, 8, PW - 16);
		var offers = this.menu.getOffers();
		if (offers.isEmpty()) {
			Gfx.label(g, font, Component.literal("Nothing to trade yet"), 7 + LEFT_W / 2, LOW_Y + LOW_H / 2 - 4, LEFT_W - 8);
		} else {
			int at = Math.min(this.at, offers.size() - 1);
			MerchantOffer o = offers.get(at);
			row(g, offers.size(), i -> offers.get(i).getResult(), i -> this.affordable(offers.get(i)), at, ROW_Y);

			Gfx.label(g, font, o.getResult().getHoverName(), 7 + LEFT_W / 2, LOW_Y + 6, LEFT_W - 8);
			boolean two = !o.getCostB().isEmpty();
			int blockW = (two ? 42 : 20) + 8 + 16 + 8 + 32, x = 7 + (LEFT_W - blockW) / 2, mid = LOW_Y + 40;
			this.cost(g, font, o.getCostA(), this.have(o.getItemCostA()) >= o.getCostA().getCount(), x, mid - 10);
			if (two) this.cost(g, font, o.getCostB(), o.getItemCostB().map(b -> this.have(b) >= o.getCostB().getCount()).orElse(true), x + 22, mid - 10);
			int ax = x + (two ? 42 : 20) + 8;
			bigArrow(g, ax, mid);
			this.bigSlot(g, font, o.getResult(), ax + 24, mid - 16, Gfx.SLOT);
			if (this.menu.showProgressBar()) this.xp(g, 7 + (LEFT_W - 102) / 2, LOW_Y + 66);
			Component note = this.note();
			boolean can = this.affordable(o);
			Component status = note != null ? note : o.isOutOfStock() ? Component.literal("Out of stock")
				: can ? Component.literal("Trades left: " + (o.getMaxUses() - o.getUses())) : Component.literal("You can't afford that");
			status(g, font, status, note == null && !can, LOW_Y + LOW_H - 14);
		}
		end(g);
		List<Object[]> hints = new ArrayList<>();
		hints.add(new Object[] {Pad.A, "Trade"});
		hints.add(new Object[] {Pad.B, "Exit"});
		hints.add(new Object[] {Pad.Y, "Trade all"});
		hints.add(new Object[] {Pad.LT, "Inventory"});
		this.hints(g, screen, hintY, hints);
	}

	/** One payment: the item and how many, red if you don't have enough. */
	private void cost(GuiGraphicsExtractor g, Font font, ItemStack cost, boolean enough, int x, int y) {
		Gfx.slot(g, x, y, 20, enough ? Gfx.SLOT : RED_SLOT);
		g.fakeItem(cost, x + 2, y + 2);
		g.itemDecorations(font, cost, x + 2, y + 2);
	}

	/** The trader's progress to their next level, with Minecraft's own bar. */
	private void xp(GuiGraphicsExtractor g, int x, int y) {
		int level = this.menu.getTraderLevel(), xp = this.menu.getTraderXp();
		if (level >= 5) return;
		g.blitSprite(RenderPipelines.GUI_TEXTURED, XP_BACK, x, y, 102, 5);
		int min = VillagerData.getMinXpPerLevel(level);
		if (xp < min || !VillagerData.canLevelUp(level)) return;
		float per = 102F / (VillagerData.getMaxXpPerLevel(level) - min);
		int w = Math.min(Mth.floor(per * (xp - min)), 102);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, XP_NOW, 102, 5, 0, 0, x, y, w, 5);
		int future = this.menu.getFutureTraderXp();
		if (future > 0) g.blitSprite(RenderPipelines.GUI_TEXTURED, XP_NEXT, 102, 5, w, 0, x + w, y, Math.min(Mth.floor(future * per), 102 - w), 5);
	}
}

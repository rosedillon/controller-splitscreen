package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BannerPatternTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jspecify.annotations.Nullable;

/**
 * The loom, console style: every pattern along the row, each shown on your banner in your dye. Up and down change
 * the dye, LB and RB the banner, and A weaves it on. Patterns that need a banner pattern item use the one you carry.
 */
final class Weaving extends Station {
	/** A pattern, and the banner pattern item it needs (null for the ones any loom can do). */
	private record Pattern(Holder<BannerPattern> pattern, @Nullable Item needs) {}

	private static final int MAX_LAYERS = 6;

	private final LoomMenu menu;
	private List<ItemStack> banners = List.of();
	private List<Item> dyes = List.of();
	private List<Pattern> patterns = List.of();
	private int banner, dye, at;
	/** After weaving, the banner just made, to carry on with. */
	private @Nullable ItemStack follow;

	Weaving(Ctx c, LoomMenu menu) {
		super(c);
		this.menu = menu;
		this.refresh();
	}

	private List<Slot> sources() {
		List<Slot> out = new ArrayList<>(inventory(this.menu));
		out.add(this.menu.getBannerSlot());
		out.add(this.menu.getDyeSlot());
		out.add(this.menu.getPatternSlot());
		return out;
	}

	private void refresh() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		ItemStack wasBanner = this.follow != null ? this.follow : this.banners.isEmpty() ? null : this.banners.get(this.banner);
		Item wasDye = this.dyes.isEmpty() ? null : this.dyes.get(this.dye);
		List<ItemStack> banners = new ArrayList<>();
		List<Item> dyes = new ArrayList<>();
		List<Item> patternItems = new ArrayList<>();
		for (Slot s : this.sources()) {
			ItemStack st = s.getItem();
			if (st.isEmpty()) continue;
			if (st.getItem() instanceof BannerItem && banners.stream().noneMatch(b -> ItemStack.isSameItemSameComponents(b, st))) banners.add(st.copyWithCount(1));
			if (st.is(ItemTags.LOOM_DYES) && st.has(DataComponents.DYE) && !dyes.contains(st.getItem())) dyes.add(st.getItem());
			if (st.is(ItemTags.LOOM_PATTERNS) && st.has(DataComponents.PROVIDES_BANNER_PATTERNS) && !patternItems.contains(st.getItem())) patternItems.add(st.getItem());
		}
		List<Pattern> patterns = new ArrayList<>();
		mc.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).get(BannerPatternTags.NO_ITEM_REQUIRED)
			.ifPresent(set -> set.forEach(h -> patterns.add(new Pattern(h, null))));
		for (Item item : patternItems) {
			var set = new ItemStack(item).get(DataComponents.PROVIDES_BANNER_PATTERNS);
			if (set != null) set.forEach(h -> patterns.add(new Pattern(h, item)));
		}
		this.banners = banners;
		this.dyes = dyes;
		this.patterns = patterns;
		int b = -1;
		if (wasBanner != null) for (int i = 0; i < banners.size(); i++) if (ItemStack.isSameItemSameComponents(banners.get(i), wasBanner)) b = i;
		if (b >= 0) this.follow = null;
		this.banner = b >= 0 ? b : Math.min(this.banner, Math.max(0, banners.size() - 1));
		this.dye = wasDye != null && dyes.contains(wasDye) ? dyes.indexOf(wasDye) : Math.min(this.dye, Math.max(0, dyes.size() - 1));
		this.at = Math.min(this.at, Math.max(0, patterns.size() - 1));
	}

	private @Nullable ItemStack chosenBanner() {
		return this.banners.isEmpty() ? null : this.banners.get(this.banner);
	}

	private DyeColor colour() {
		if (this.dyes.isEmpty()) return DyeColor.BLACK;
		DyeColor d = new ItemStack(this.dyes.get(this.dye)).get(DataComponents.DYE);
		return d != null ? d : DyeColor.BLACK;
	}

	/** The banner (yours, or a white one to show the pattern on) with one more layer: p in the chosen colour. */
	private ItemStack preview(Pattern p) {
		ItemStack base = this.chosenBanner();
		ItemStack out = base != null ? base.copy() : new ItemStack(Items.BANNER.pick(DyeColor.WHITE));
		BannerPatternLayers had = out.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
		var layers = new BannerPatternLayers.Builder();
		had.layers().forEach(layers::add);
		layers.add(p.pattern(), this.colour());
		out.set(DataComponents.BANNER_PATTERNS, layers.build());
		return out;
	}

	private int layers() {
		ItemStack b = this.chosenBanner();
		return b == null ? 0 : b.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().size();
	}

	/** Why it can't be woven, or null if it can. */
	private @Nullable String missing(Pattern p) {
		if (this.chosenBanner() == null) return "You need a banner";
		if (this.dyes.isEmpty()) return "You need a dye";
		if (this.layers() >= MAX_LAYERS) return "That banner is full";
		return null;
	}

	@Override
	void tick(Pad pad, AbstractContainerScreen<?> screen) {
		this.ticks++;
		if (this.flash > 0) this.flash--;
		if (this.ticks % 5 == 0) this.refresh();
		if (this.patterns.isEmpty()) return;
		int before = this.at * 10000 + this.dye * 100 + this.banner;
		switch (Menus.direction(this.c, pad)) {
			case 0 -> this.dye = this.dyes.isEmpty() ? 0 : Math.floorMod(this.dye - 1, this.dyes.size());
			case 1 -> this.dye = this.dyes.isEmpty() ? 0 : Math.floorMod(this.dye + 1, this.dyes.size());
			case 2 -> this.at = Math.floorMod(this.at - 1, this.patterns.size());
			case 3 -> this.at = Math.floorMod(this.at + 1, this.patterns.size());
			default -> {}
		}
		if (!this.banners.isEmpty() && (pad.pressed(Pad.LB) || pad.pressed(Pad.RB))) {
			this.banner = Math.floorMod(this.banner + (pad.pressed(Pad.RB) ? 1 : -1), this.banners.size());
		}
		if (before != this.at * 10000 + this.dye * 100 + this.banner) moved();
		if (pad.pressed(Pad.A)) this.weave(this.patterns.get(this.at));
	}

	/** The banner, a dye and any pattern item into the loom, the pattern picked, and the new banner taken out. */
	private void weave(Pattern p) {
		String why = this.missing(p);
		if (why != null) {
			this.fail(Component.literal(why));
			return;
		}
		if (holding(this.menu)) {
			this.fail(Component.literal("Put down what you're holding first"));
			return;
		}
		ItemStack banner = this.chosenBanner();
		Item dye = this.dyes.get(this.dye);
		Slot bannerSlot = this.menu.getBannerSlot(), dyeSlot = this.menu.getDyeSlot(), patternSlot = this.menu.getPatternSlot();
		// Anything else in the loom comes out first; with no room for it, weaving would use the wrong thing.
		boolean room = !(bannerSlot.hasItem() && !ItemStack.isSameItemSameComponents(bannerSlot.getItem(), banner)) || clear(this.menu, bannerSlot);
		room &= !(dyeSlot.hasItem() && !dyeSlot.getItem().is(dye)) || clear(this.menu, dyeSlot);
		room &= !(patternSlot.hasItem() && (p.needs() == null || !patternSlot.getItem().is(p.needs()))) || clear(this.menu, patternSlot);
		if (!room) {
			this.fail(Component.literal("Your inventory is full"));
			return;
		}
		if (!bannerSlot.hasItem()) put(this.menu, s -> ItemStack.isSameItemSameComponents(s, banner), bannerSlot, true);
		if (!dyeSlot.hasItem()) put(this.menu, s -> s.is(dye), dyeSlot, true);
		if (p.needs() != null && !patternSlot.hasItem()) put(this.menu, s -> s.is(p.needs()), patternSlot, true);

		List<Holder<BannerPattern>> offered = this.menu.getSelectablePatterns();
		int button = -1;
		for (int i = 0; i < offered.size(); i++) if (offered.get(i).is(p.pattern().unwrapKey().orElseThrow())) button = i;
		if (button < 0) {
			this.fail(Component.literal("The loom can't weave that"));
			return;
		}
		if (this.menu.getSelectedBannerPatternIndex() != button) button(this.menu, button);
		ItemStack made = this.menu.getResultSlot().getItem().copy();
		if (takeOne(this.menu, this.menu.getResultSlot())) {
			this.follow = made.copyWithCount(1); // carry on with the banner just made
			this.made();
		} else {
			this.fail(Component.literal(made.isEmpty() ? "The loom can't weave that" : "Your inventory is full"));
		}
	}

	@Override
	void draw(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen) {
		Font font = Minecraft.getInstance().font;
		int hintY = begin(g, screen, 0);
		frame(g, font);
		Gfx.label(g, font, Component.translatable("container.loom"), PW / 2, 8, PW - 16);
		if (!this.patterns.isEmpty()) {
			Pattern p = this.patterns.get(this.at);
			row(g, this.patterns.size(), i -> this.preview(this.patterns.get(i)), i -> this.missing(this.patterns.get(i)) == null, this.at, ROW_Y);

			DyeColor colour = this.colour();
			Gfx.label(g, font, Component.translatable(p.pattern().value().translationKey() + "." + colour.getName()), 7 + LEFT_W / 2, LOW_Y + 6, LEFT_W - 8);
			// What goes in, top to bottom: banner, dye, and the pattern item if it needs one.
			int x = 7 + 30, y = LOW_Y + 17;
			ItemStack banner = this.chosenBanner();
			Gfx.slot(g, x, y, 20, banner == null ? RED_SLOT : Gfx.SLOT);
			if (banner != null) g.fakeItem(banner, x + 2, y + 2);
			Gfx.slot(g, x, y + 21, 20, this.dyes.isEmpty() ? RED_SLOT : Gfx.SLOT);
			if (!this.dyes.isEmpty()) g.fakeItem(new ItemStack(this.dyes.get(this.dye)), x + 2, y + 23);
			Gfx.slot(g, x, y + 42, 20, Gfx.SLOT);
			if (p.needs() != null) g.fakeItem(new ItemStack(p.needs()), x + 2, y + 44);
			int mid = y + 31;
			bigArrow(g, x + 30, mid);
			this.bigSlot(g, font, this.preview(p), x + 54, mid - 16, Gfx.SLOT);
			Component note = this.note();
			String why = this.missing(p);
			Component status = note != null ? note : why != null ? Component.literal(why) : Component.literal("Layer " + (this.layers() + 1) + " of " + MAX_LAYERS);
			status(g, font, status, note == null && why != null, LOW_Y + LOW_H - 14);
		}
		end(g);
		List<Object[]> hints = new ArrayList<>();
		hints.add(new Object[] {Pad.A, "Weave"});
		hints.add(new Object[] {Pad.B, "Exit"});
		if (this.dyes.size() > 1) hints.add(new Object[] {new int[] {Pad.UP, Pad.DOWN}, "Dye"});
		if (this.banners.size() > 1) hints.add(new Object[] {new int[] {Pad.LB, Pad.RB}, "Banner"});
		hints.add(new Object[] {Pad.LT, "Inventory"});
		this.hints(g, screen, hintY, hints);
	}
}

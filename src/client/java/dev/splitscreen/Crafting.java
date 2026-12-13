package dev.splitscreen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

/**
 * Crafting the way the console editions did it: pick a category, scroll along what it makes, and press A.
 * Everything you could make is listed, greyed out until you have the ingredients. Crafting itself is plain
 * slot clicks (fill the grid, take the result), the same as doing it by hand, so it works for every recipe
 * on any server, not just ones the recipe book has unlocked.
 */
final class Crafting extends Station {
	enum Tab {
		BUILDING("Building", Items.BRICKS), DECORATION("Decoration", Items.PAINTING), UTILITY("Utility", Items.CRAFTING_TABLE),
		REDSTONE("Redstone", Items.REDSTONE), TOOLS("Tools & Transport", Items.IRON_PICKAXE), COMBAT("Combat", Items.IRON_SWORD),
		FOOD("Food", Items.BREAD), MATERIALS("Materials", Items.STICK);

		final String label;
		final ItemStack icon;

		Tab(String label, Item icon) {
			this.label = label;
			this.icon = new ItemStack(icon);
		}
	}

	/** A recipe as a layout: shaped ones on a w by h grid, shapeless ones in any order (w = -1). Empty sets are blanks. */
	record Plan(ItemStack result, int w, int h, List<Set<Item>> slots, Tab tab) {
		boolean fits(int gridW, int gridH) {
			return this.w < 0 ? this.slots.size() <= gridW * gridH : this.w <= gridW && this.h <= gridH;
		}
	}

	/** Recipes for the same kind of thing (every colour of bed), one stop on the strip. */
	record Entry(List<Plan> variants) {}

	private static final int SYNC_WAIT = 20;
	/** Per player: the tab they were on, and where they were in each tab. */
	private static final int[][] MEMORY = new int[Split.MAX_PLAYERS][Tab.values().length + 1];
	private static @Nullable Object cachedFrom;
	private static List<Plan> cached = List.of();

	private final int gridW, gridH;
	private final Map<Tab, List<Entry>> tabs = new LinkedHashMap<>();
	private final List<Tab> shown = new ArrayList<>();
	private int tab, entry, variant;
	private boolean onlyCraftable;
	private Map<Item, Integer> have = Map.of();
	/** craftable() answers for the current inventory; cleared whenever it's counted again. */
	private final Map<Plan, Integer> counts = new java.util.IdentityHashMap<>();
	private int queued;

	Crafting(Ctx c, AbstractCraftingMenu menu) {
		super(c);
		this.gridW = menu.getGridWidth();
		this.gridH = menu.getGridHeight();
		this.rebuild();
		int[] memory = MEMORY[c.slot];
		Tab last = Tab.values()[Math.min(memory[0], Tab.values().length - 1)];
		this.tab = Math.max(0, this.shown.indexOf(last));
		this.entry = this.shown.isEmpty() ? 0 : Math.min(memory[1 + this.current().ordinal()], this.entries().size() - 1);
	}

	/** Crafting can show over this screen: an inventory or crafting table, in survival or adventure. */
	static boolean available(AbstractContainerScreen<?> screen) {
		return screen.getMenu() instanceof AbstractCraftingMenu && !(screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen);
	}

	// ---- recipes ----

	private void rebuild() {
		this.tabs.clear();
		this.shown.clear();
		this.refreshHave();
		Map<String, List<Plan>> groups = new LinkedHashMap<>();
		for (Plan p : plans()) {
			if (!p.fits(this.gridW, this.gridH)) continue;
			String group = p.tab().name() + "/" + groupOf(p);
			groups.computeIfAbsent(group, k -> new ArrayList<>()).add(p);
		}
		Comparator<Plan> byItem = Comparator.comparingInt(p -> BuiltInRegistries.ITEM.getId(p.result().getItem()));
		List<List<Plan>> sorted = new ArrayList<>(groups.values());
		for (List<Plan> g : sorted) g.sort(byItem);
		sorted.sort(Comparator.comparing(g -> g.getFirst(), byItem));
		for (List<Plan> g : sorted) {
			if (this.onlyCraftable) g = g.stream().filter(this::can).toList();
			if (!g.isEmpty()) this.tabs.computeIfAbsent(g.getFirst().tab(), t -> new ArrayList<>()).add(new Entry(g));
		}
		for (Tab t : Tab.values()) if (this.tabs.containsKey(t)) this.shown.add(t);
	}

	/** Recipes with the same name group share a stop (planks, beds); everything else stands alone by its result. */
	private static final Map<Plan, String> GROUPS = new java.util.IdentityHashMap<>();

	private static String groupOf(Plan p) {
		String g = GROUPS.get(p);
		return g != null && !g.isEmpty() ? g : BuiltInRegistries.ITEM.getKey(p.result().getItem()).toString();
	}

	/**
	 * Every crafting recipe: all of them from the world we host (singleplayer, or anyone in splitscreen), or the
	 * recipe book's on someone else's server, which only knows the ones that player has unlocked.
	 */
	private static List<Plan> plans() {
		Minecraft mc = Minecraft.getInstance();
		ContextMap ctx = SlotDisplayContext.fromLevel(mc.level);
		// Tabs follow the creative menu's own groups, which need building for this world's features first.
		if (mc.player != null) CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(), false, mc.level.registryAccess());
		var server = mc.getSingleplayerServer();
		if (server != null) {
			var manager = server.getRecipeManager();
			if (cachedFrom == manager) return cached;
			List<Plan> out = new ArrayList<>();
			GROUPS.clear();
			for (var holder : manager.getRecipes()) {
				if (!(holder.value() instanceof NormalCraftingRecipe recipe)) continue; // shaped and shapeless; not dyeing, fireworks...
				for (RecipeDisplay d : recipe.display()) {
					Plan p = plan(d, ctx, recipe.category());
					if (p != null) {
						out.add(p);
						GROUPS.put(p, recipe.group());
					}
				}
			}
			cachedFrom = manager;
			cached = out;
			return out;
		}
		cachedFrom = null;
		List<Plan> out = new ArrayList<>();
		GROUPS.clear();
		if (mc.player == null) return out;
		int n = 0;
		for (var collection : mc.player.getRecipeBook().getCollections()) {
			String group = "book" + n++;
			for (var e : collection.getRecipes()) {
				Plan p = plan(e.display(), ctx, category(e.category()));
				if (p != null) {
					out.add(p);
					GROUPS.put(p, group);
				}
			}
		}
		return out;
	}

	private static CraftingBookCategory category(RecipeBookCategory c) {
		if (c == RecipeBookCategories.CRAFTING_BUILDING_BLOCKS) return CraftingBookCategory.BUILDING;
		if (c == RecipeBookCategories.CRAFTING_REDSTONE) return CraftingBookCategory.REDSTONE;
		if (c == RecipeBookCategories.CRAFTING_EQUIPMENT) return CraftingBookCategory.EQUIPMENT;
		return CraftingBookCategory.MISC;
	}

	private static @Nullable Plan plan(RecipeDisplay display, ContextMap ctx, CraftingBookCategory category) {
		int w, h;
		List<SlotDisplay> ingredients;
		if (display instanceof ShapedCraftingRecipeDisplay s) {
			w = s.width();
			h = s.height();
			ingredients = s.ingredients();
		} else if (display instanceof ShapelessCraftingRecipeDisplay s) {
			w = -1;
			h = -1;
			ingredients = s.ingredients();
		} else {
			return null;
		}
		ItemStack result = display.result().resolveForFirstStack(ctx);
		if (result.isEmpty()) return null;
		List<Set<Item>> slots = new ArrayList<>(ingredients.size());
		for (SlotDisplay d : ingredients) {
			if (d instanceof SlotDisplay.Empty) {
				slots.add(Set.of());
				continue;
			}
			Set<Item> items = d.resolveForStacks(ctx).stream().map(ItemStack::getItem).collect(Collectors.toUnmodifiableSet());
			if (items.isEmpty()) return null; // an ingredient nothing in this world fits
			slots.add(items);
		}
		return new Plan(result, w, h, slots, tab(result, category));
	}

	/** Creative menu groups, in the order they claim an item that's in several (doors are building before redstone). */
	private static final List<Map.Entry<net.minecraft.resources.ResourceKey<CreativeModeTab>, Tab>> GROUP_TABS = List.of(
		Map.entry(group("food_and_drinks"), Tab.FOOD), Map.entry(group("combat"), Tab.COMBAT),
		Map.entry(group("tools_and_utilities"), Tab.TOOLS), Map.entry(group("building_blocks"), Tab.BUILDING),
		Map.entry(group("natural_blocks"), Tab.BUILDING), Map.entry(group("colored_blocks"), Tab.DECORATION),
		Map.entry(group("functional_blocks"), Tab.UTILITY), Map.entry(group("redstone_blocks"), Tab.REDSTONE),
		Map.entry(group("ingredients"), Tab.MATERIALS)
	);

	private static net.minecraft.resources.ResourceKey<CreativeModeTab> group(String name) {
		return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, net.minecraft.resources.Identifier.withDefaultNamespace(name));
	}

	private static Tab tab(ItemStack result, CraftingBookCategory category) {
		for (var e : GROUP_TABS) {
			CreativeModeTab group = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(e.getKey());
			if (group != null && group.contains(result)) return e.getValue();
		}
		// Not in the creative menu (or a mod's item): go by the recipe book's category instead.
		Item item = result.getItem();
		if (result.has(DataComponents.FOOD)) return Tab.FOOD;
		if (item instanceof BoatItem || item instanceof MinecartItem) return Tab.TOOLS;
		return switch (category) {
			case BUILDING -> Tab.BUILDING;
			case REDSTONE -> Tab.REDSTONE;
			case EQUIPMENT -> Tab.TOOLS;
			case MISC -> item instanceof BlockItem ? Tab.DECORATION : Tab.MATERIALS;
		};
	}

	// ---- what the player has ----

	/** Slots in the player's own inventory (not armour), and the crafting grid, which is emptied before each craft. */
	private List<Slot> sources(AbstractContainerMenu menu) {
		List<Slot> out = new ArrayList<>();
		for (Slot s : menu.slots) {
			if (s.container instanceof Inventory && s.getContainerSlot() < Inventory.INVENTORY_SIZE) out.add(s);
		}
		if (menu instanceof AbstractCraftingMenu crafting) out.addAll(crafting.getInputGridSlots());
		return out;
	}

	private void refreshHave() {
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		Map<Item, Integer> have = new HashMap<>();
		for (Slot s : this.sources(player.containerMenu)) {
			ItemStack st = s.getItem();
			if (!st.isEmpty()) have.merge(st.getItem(), st.getCount(), Integer::sum);
		}
		if (have.equals(this.have)) return; // nothing changed: what could be made still can
		this.have = have;
		this.counts.clear();
		this.cans.clear();
	}

	/**
	 * Which items fill a plan's slots from a stock of items (slot index to item, null where nothing is left), taking
	 * from the stock. The pickiest slots choose first, each from whatever there's most of.
	 */
	private static Item[] fill(Plan p, Map<Item, Integer> stock) {
		Item[] out = new Item[p.slots().size()];
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < out.length; i++) if (!p.slots().get(i).isEmpty()) order.add(i);
		order.sort(Comparator.comparingInt(i -> p.slots().get(i).size()));
		for (int i : order) {
			Item best = null;
			int most = 0;
			for (Item item : p.slots().get(i)) {
				int n = stock.getOrDefault(item, 0);
				if (n > most) {
					most = n;
					best = item;
				}
			}
			if (best != null) {
				stock.merge(best, -1, Integer::sum);
				out[i] = best;
			}
		}
		return out;
	}

	private static boolean complete(Plan p, Item[] filled) {
		for (int i = 0; i < filled.length; i++) if (!p.slots().get(i).isEmpty() && filled[i] == null) return false;
		return true;
	}

	/** can() answers for the current inventory. */
	private final Map<Plan, Boolean> cans = new java.util.IdentityHashMap<>();

	/** Whether a plan can be crafted at all: one try at filling it, cheaper than counting how many times. */
	private boolean can(Plan p) {
		Integer known = this.counts.get(p);
		if (known != null) return known > 0;
		return this.cans.computeIfAbsent(p, x -> complete(x, fill(x, new HashMap<>(this.have))));
	}

	/** How many times a plan can be crafted from what the player has (up to a stack's worth). */
	private int craftable(Plan p) {
		Integer known = this.counts.get(p);
		if (known != null) return known;
		Map<Item, Integer> stock = new HashMap<>(this.have);
		int times = 0;
		while (times < 64 && complete(p, fill(p, stock))) times++;
		this.counts.put(p, times);
		return times;
	}

	// ---- input ----

	private Tab current() {
		return this.shown.get(Math.min(this.tab, this.shown.size() - 1));
	}

	private List<Entry> entries() {
		return this.shown.isEmpty() ? List.of() : this.tabs.get(this.current());
	}

	private @Nullable Plan plan() {
		List<Entry> entries = this.entries();
		if (entries.isEmpty()) return null;
		Entry e = entries.get(Math.min(this.entry, entries.size() - 1));
		return e.variants().get(Math.floorMod(this.variant, e.variants().size()));
	}

	/** Once per tick while crafting is showing, with c current. */
	@Override
	void tick(Pad pad, AbstractContainerScreen<?> screen) {
		this.ticks++;
		this.refreshHave();
		if (this.flash > 0) this.flash--;
		if (this.shown.isEmpty()) return;
		int before = this.entry * 1000 + this.variant + this.tab * 100000;
		switch (Menus.direction(this.c, pad)) {
			case 2 -> this.move(-1);
			case 3 -> this.move(1);
			case 0 -> this.variant--;
			case 1 -> this.variant++;
			default -> {}
		}
		if (pad.pressed(Pad.LB)) this.switchTab(-1);
		if (pad.pressed(Pad.RB)) this.switchTab(1);
		if (pad.pressed(Pad.X)) {
			Plan keep = this.plan();
			this.onlyCraftable = !this.onlyCraftable;
			this.rebuild();
			this.tab = Math.min(this.tab, Math.max(0, this.shown.size() - 1));
			this.entry = 0;
			if (keep != null) this.select(keep);
			this.say(Component.literal(this.onlyCraftable ? "Showing what you can make" : "Showing everything"));
		}
		if (before != this.entry * 1000 + this.variant + this.tab * 100000) {
			this.queued = 0;
			moved();
		}
		this.remember();

		Plan p = this.plan();
		if (p == null) return;
		if (pad.pressed(Pad.Y)) this.queued = this.craftable(p);
		boolean one = this.wantOne(pad);
		if ((one || (this.queued > 0 && this.ticks - this.lastMade >= 4)) && this.synced(screen)) {
			if (this.craft(p, screen)) {
				if (this.queued > 0) this.queued--;
			} else {
				this.queued = 0;
			}
		}
	}

	private void move(int d) {
		int n = this.entries().size();
		this.entry = Math.floorMod(this.entry + d, n);
		this.variant = 0;
	}

	private void switchTab(int d) {
		this.tab = Math.floorMod(this.tab + d, this.shown.size());
		this.entry = Math.min(MEMORY[this.c.slot][1 + this.current().ordinal()], this.entries().size() - 1);
		this.variant = 0;
	}

	private void select(Plan p) {
		for (int t = 0; t < this.shown.size(); t++) {
			List<Entry> list = this.tabs.get(this.shown.get(t));
			for (int i = 0; i < list.size(); i++) {
				int v = list.get(i).variants().indexOf(p);
				if (v >= 0) {
					this.tab = t;
					this.entry = i;
					this.variant = v;
					return;
				}
			}
		}
	}

	/** The test harness: jump to whatever makes this item. */
	void debugSelect(Item result) {
		for (Tab t : this.shown) for (Entry e : this.tabs.get(t)) for (Plan p : e.variants()) {
			if (p.result().is(result)) {
				this.select(p);
				return;
			}
		}
	}

	private void remember() {
		if (this.shown.isEmpty()) return;
		MEMORY[this.c.slot][0] = this.current().ordinal();
		MEMORY[this.c.slot][1 + this.current().ordinal()] = this.entry;
	}

	/**
	 * The last craft has come back from the server: the grid it filled is empty again. Until then our copy of the
	 * inventory is a guess, and filling the grid from a guess could put the wrong things in it.
	 */
	private boolean synced(AbstractContainerScreen<?> screen) {
		if (this.ticks - this.lastMade > SYNC_WAIT) return true;
		if (!(screen.getMenu() instanceof AbstractCraftingMenu menu)) return false;
		for (Slot s : menu.getInputGridSlots()) if (s.hasItem()) return false;
		return true;
	}

	// ---- crafting ----

	/** Fill the grid for one craft and take the result into the inventory. False if it can't be made. */
	private boolean craft(Plan p, AbstractContainerScreen<?> screen) {
		Minecraft mc = Minecraft.getInstance();
		AbstractContainerMenu menu = screen.getMenu();
		if (!(menu instanceof AbstractCraftingMenu crafting) || mc.gameMode == null || mc.player == null) return false;
		if (!menu.getCarried().isEmpty()) {
			this.fail(Component.literal("Put down what you're holding first"));
			return false;
		}
		Map<Item, Integer> stock = new HashMap<>(this.have);
		Item[] items = fill(p, stock);
		if (!complete(p, items)) {
			this.fail(Component.literal("Missing ingredients"));
			return false;
		}

		// The grid's own leftovers go back to the inventory first, so it's empty to fill.
		List<Slot> grid = crafting.getInputGridSlots();
		for (Slot s : grid) if (s.hasItem()) click(menu, s.index, 0, ContainerInput.QUICK_MOVE);
		if (grid.stream().anyMatch(Slot::hasItem)) { // no room for them: filling around them would swap stacks
			this.fail(Component.literal("Your inventory is full"));
			return false;
		}

		// Where each ingredient goes: shaped ones in their pattern from the top left, shapeless ones in order.
		Map<Item, List<Integer>> targets = new LinkedHashMap<>();
		for (int i = 0; i < items.length; i++) {
			if (items[i] == null) continue;
			int pos = p.w() < 0 ? i : (i / p.w()) * this.gridW + i % p.w();
			targets.computeIfAbsent(items[i], k -> new ArrayList<>()).add(grid.get(pos).index);
		}
		// Pick up a stack of each, drop one in each of its spots with right clicks, put the rest back.
		List<Slot> inventory = this.sources(menu).stream().filter(s -> !grid.contains(s)).toList();
		for (var t : targets.entrySet()) {
			List<Integer> spots = new ArrayList<>(t.getValue());
			for (Slot from : inventory) {
				if (spots.isEmpty()) break;
				ItemStack st = from.getItem();
				if (st.isEmpty() || st.getItem() != t.getKey()) continue;
				int take = Math.min(st.getCount(), spots.size());
				click(menu, from.index, 0, ContainerInput.PICKUP);
				for (int k = 0; k < take; k++) click(menu, spots.removeFirst(), 1, ContainerInput.PICKUP);
				click(menu, from.index, 0, ContainerInput.PICKUP);
			}
		}
		click(menu, crafting.getResultSlot().index, 0, ContainerInput.QUICK_MOVE);
		this.made();
		return true;
	}

	// ---- drawing ----

	@Override
	void draw(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen) {
		Font font = Minecraft.getInstance().font;
		int hintY = begin(g, screen, TAB_H);
		this.drawWindow(g, font);
		end(g);
		List<Object[]> hints = new ArrayList<>();
		hints.add(new Object[] {Pad.A, "Craft"});
		hints.add(new Object[] {Pad.B, "Exit"});
		hints.add(new Object[] {new int[] {Pad.LB, Pad.RB}, "Group"});
		hints.add(new Object[] {Pad.Y, "Craft all"});
		hints.add(new Object[] {Pad.X, this.onlyCraftable ? "Show all" : "Can make"});
		hints.add(new Object[] {Pad.LT, "Inventory"});
		this.hints(g, screen, hintY, hints);
	}

	private void drawWindow(GuiGraphicsExtractor g, Font font) {
		frameWithTabs(g, font, this.shown.stream().map(t -> t.icon).toList(), this.tab);
		if (this.shown.isEmpty()) {
			Gfx.label(g, font, Component.literal(this.onlyCraftable ? "You can't make anything yet" : "Nothing to craft here"), PW / 2, 9, PW - 16);
			return;
		}
		List<Entry> entries = this.entries();
		int first = rowFirst(this.entry, entries.size());
		int selX = rowX() + (this.entry - first) * BTN;

		// The group's name, centred unless the chosen recipe's other versions open up over it.
		String title = this.current().label;
		int tw = font.width(title);
		boolean popup = this.entry < entries.size() && entries.get(this.entry).variants().size() > 1;
		int tx = (PW - tw) / 2;
		if (popup && selX + BTN + 4 > tx - 4 && selX - 4 < tx + tw + 4) tx = selX > PW / 2 ? rowX() : rowX() + rowVisible() * BTN - tw;
		g.text(font, title, tx, 8, Gfx.LABEL, false);

		Plan p = this.plan();
		row(g, entries.size(), i -> i == this.entry && p != null ? p.result() : entries.get(i).variants().getFirst().result(),
			i -> entries.get(i).variants().stream().anyMatch(this::can), this.entry, ROW_Y);
		this.drawGrid(g, font, p);

		if (popup && p != null) {
			g.nextStratum(); // above the panels' items
			Entry e = entries.get(this.entry);
			int count = e.variants().size();
			// Other versions of it (every colour of bed) stacked above and below, picked with up and down.
			int fx = selX - 4, fy = ROW_Y - BTN - 10, fw = BTN + 8, fh = BTN * 3 + 20;
			Gfx.panel(g, fx, fy, fw, fh);
			for (int d : new int[] {-1, 0, 1}) {
				Plan other = d == 0 ? p : e.variants().get(Math.floorMod(this.variant + d, count));
				int oy = ROW_Y + d * (BTN + 2);
				Gfx.slot(g, selX, oy, BTN, this.can(other) ? Gfx.SLOT : GREY_SLOT);
				g.item(other.result(), selX + 4, oy + 4);
			}
			Gfx.selection(g, selX, ROW_Y, BTN, BTN);
			triangle(g, selX + BTN / 2, fy + 4, -1);
			triangle(g, selX + BTN / 2, fy + fh - 6, 1);
		}
	}

	/** Bottom left: the recipe's name, the grid as it will be filled, an arrow, and what it makes. */
	private void drawGrid(GuiGraphicsExtractor g, Font font, @Nullable Plan p) {
		if (p == null) return;
		Font f = font;
		int cell = 20, gridPx = this.gridW * cell;
		int blockW = gridPx + 8 + 16 + 8 + 32;
		int gx = 7 + (LEFT_W - blockW) / 2, gy = LOW_Y + 18 + (3 * cell - this.gridH * cell) / 2;
		Component name = p.result().getHoverName();
		Gfx.label(g, f, name, 7 + LEFT_W / 2, LOW_Y + 6, LEFT_W - 8);
		Item[] filled = fill(p, new HashMap<>(this.have));
		for (int row = 0; row < this.gridH; row++) {
			for (int col = 0; col < this.gridW; col++) {
				int sx = gx + col * cell, sy = gy + row * cell;
				int i = -1;
				if (p.w() < 0) i = row * this.gridW + col < p.slots().size() ? row * this.gridW + col : -1;
				else if (col < p.w() && row < p.h()) i = row * p.w() + col;
				Set<Item> options = i >= 0 ? p.slots().get(i) : Set.of();
				boolean missing = !options.isEmpty() && filled[i] == null;
				Gfx.slot(g, sx, sy, cell, missing ? RED_SLOT : Gfx.SLOT);
				if (!options.isEmpty()) g.fakeItem(new ItemStack(filled[i] != null ? filled[i] : cycle(options)), sx + 2, sy + 2);
			}
		}
		int mid = gy + this.gridH * cell / 2;
		int ax = gx + gridPx + 8;
		bigArrow(g, ax, mid);
		int craftable = this.craftable(p);
		this.bigSlot(g, f, p.result(), ax + 24, mid - 16, Gfx.SLOT);

		Component note = this.note();
		Component status;
		if (note != null) status = note;
		else if (this.queued > 0) status = Component.literal("Crafting... " + this.queued + " more");
		else if (craftable > 0) status = Component.literal("You can make " + (craftable >= 64 ? "64+" : String.valueOf(craftable)));
		else status = Component.literal("Missing ").append(this.missingName(p, filled));
		status(g, f, status, note == null && craftable == 0 && this.queued == 0, LOW_Y + LOW_H - 14);
	}

	/** What's missing, by name: the item when there's one choice, or "any Planks" style for a tag. */
	private Component missingName(Plan p, Item[] filled) {
		for (int i = 0; i < filled.length; i++) {
			Set<Item> options = p.slots().get(i);
			if (options.isEmpty() || filled[i] != null) continue;
			Item one = cycle(options);
			return options.size() == 1 ? one.getName(new ItemStack(one)) : Component.literal("any ").append(one.getName(new ItemStack(one)));
		}
		return Component.empty();
	}

	/** One of several items, changing every second, so a tag ingredient shows its options. */
	private Item cycle(Set<Item> options) {
		List<Item> list = options.stream().sorted(Comparator.comparingInt(BuiltInRegistries.ITEM::getId)).toList();
		return list.get((this.ticks / 20) % list.size());
	}
}

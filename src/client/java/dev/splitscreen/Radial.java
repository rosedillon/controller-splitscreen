package dev.splitscreen;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * A quick-action wheel in one player's view. The right stick (or the d-pad's left and right) points at a
 * segment; A picks it, or hold the wheel button, point, and let go. B closes it. The left stick still walks.
 */
final class Radial {
	private record Item(String label, ItemStack icon, Consumer<Radial> action) {
		Item(String label, ItemLike icon, Consumer<Radial> action) {
			this(label, new ItemStack(icon), action);
		}
	}

	private static final List<Item> PHRASES = List.of(
		phrase("Over here!", Items.COMPASS), phrase("Follow me", Items.LEAD), phrase("Wait for me", Items.CLOCK),
		phrase("Need food", Items.BREAD), phrase("Help!", Items.BELL), phrase("Nice!", Items.EMERALD),
		phrase("Let's go", Items.FEATHER), phrase("gg", Items.CAKE)
	);
	private static final List<Item> MAIN = List.of(
		new Item("Crafting", Items.CRAFTING_TABLE, r -> {
			Ctx c = Split.current();
			c.craftNext = true;
			Controls.click(Minecraft.getInstance().options.keyInventory);
		}),
		new Item("Camera", Items.SPYGLASS, r -> Controls.click(Minecraft.getInstance().options.keyTogglePerspective)),
		new Item("Quick chat", Items.OAK_SIGN, r -> r.open("Quick chat", PHRASES)),
		new Item("Ping", Items.TARGET, r -> Ping.drop(Split.current())),
		new Item("Cheats", Items.NETHER_STAR, r -> r.openCheats()),
		new Item("Chat", Items.WRITABLE_BOOK, r -> Controls.click(Minecraft.getInstance().options.keyChat)),
		new Item("Commands", Items.COMMAND_BLOCK, r -> Controls.click(Minecraft.getInstance().options.keyCommand)),
		new Item("Screenshot", Items.PAINTING, r -> screenshot()),
		new Item("Hide HUD", Items.GLASS, r -> Minecraft.getInstance().gui.hud.toggle()),
		new Item("Coordinates", Items.MAP, r -> Split.current().coords ^= true),
		new Item("Advancements", Items.KNOWLEDGE_BOOK, r -> Controls.click(Minecraft.getInstance().options.keyAdvancements)),
		new Item("Skin and cape", Items.LEATHER_CHESTPLATE, r -> {
			Ctx c = Split.current();
			if (c.profile != null || c == Split.P1) Minecraft.getInstance().gui.setScreen(new LookScreen(null, c.profile()));
		}),
		new Item("Drop stack", Items.DROPPER, r -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.gameMode != null && mc.player != null && !mc.player.isSpectator()) mc.gameMode.dropItem(mc.player, true);
		})
	);
	private static final int HOLD_TICKS = 6;

	/** This player's wheel: MAIN without what they've switched off (all of it, if they've switched off everything). */
	private final List<Item> main;
	private List<Item> items;
	private String title = "";
	private int selected;
	private int age, frames;
	private boolean held = true; // opened by pressing the wheel button, which may still be down

	Radial(Ctx c) {
		List<Item> mine = MAIN.stream().filter(i -> !c.profile().wheelOff.contains(i.label())).toList();
		this.main = this.items = mine.isEmpty() ? MAIN : mine;
		this.selected = Math.floorMod(c.lastRadial, this.main.size());
	}

	/** Every action the wheel can hold, for the settings. */
	static List<String> actions() {
		return MAIN.stream().map(Item::label).toList();
	}

	private static Item phrase(String text, ItemLike icon) {
		return new Item(text, icon, r -> say(text));
	}

	private void open(String title, List<Item> sub) {
		this.title = title;
		this.items = sub;
		this.selected = 0;
	}

	// ---- cheats: run on our own world's server, so they work whether or not the world allows cheats ----

	private static String me() {
		var player = Minecraft.getInstance().player;
		return player != null ? player.getName().getString() : "";
	}

	private static void tell(String text) {
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(text));
	}

	private void openCheats() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getSingleplayerServer() == null) {
			tell("Cheats only work in your own worlds");
			return;
		}
		boolean creative = mc.gameMode != null && mc.gameMode.getPlayerMode() == net.minecraft.world.level.GameType.CREATIVE;
		this.open("Cheats", List.of(
			new Item("Teleport to a friend", Items.ENDER_PEARL, r -> r.openFriends()),
			new Item("Bring everyone here", Items.ENDER_EYE, r -> {
				for (String name : friends().keySet()) Stress.command("tp " + name + " " + me());
			}),
			new Item("Make it day", Items.CLOCK, r -> Stress.command("time set day")),
			new Item("Clear weather", Items.SUNFLOWER, r -> Stress.command("weather clear")),
			new Item(creative ? "Survival mode" : "Creative mode", creative ? Items.IRON_PICKAXE : Items.GRASS_BLOCK,
				r -> Stress.command("gamemode " + (creative ? "survival " : "creative ") + me())),
			new Item("Heal and feed", Items.GOLDEN_APPLE, r -> {
				Stress.command("effect give " + me() + " minecraft:instant_health 1 10 true");
				Stress.command("effect give " + me() + " minecraft:saturation 1 20 true");
			}),
			new Item("Game rules", Items.BOOK, r -> r.openRules())
		));
	}

	/** The other local players in the world, by their in-world name, with their label. */
	private static java.util.Map<String, String> friends() {
		java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
		for (Ctx o : Split.all()) {
			var player = Split.playerOf(o);
			if (o != Split.current() && player != null) out.put(player.getName().getString(), o.name());
		}
		return out;
	}

	private void openFriends() {
		var friends = friends();
		if (friends.isEmpty()) {
			tell("Nobody else is playing");
			return;
		}
		List<Item> list = new java.util.ArrayList<>();
		friends.forEach((name, label) -> list.add(new Item(label, Items.PLAYER_HEAD, r -> Stress.command("tp " + me() + " " + name))));
		this.open("Teleport to", list);
	}

	private record Rule(String label, net.minecraft.world.level.gamerules.GameRule<Boolean> rule, ItemLike icon) {}

	private static final List<Rule> RULES = List.of(
		new Rule("Keep inventory", net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, Items.TOTEM_OF_UNDYING),
		new Rule("Daylight cycle", net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, Items.CLOCK),
		new Rule("Weather cycle", net.minecraft.world.level.gamerules.GameRules.ADVANCE_WEATHER, Items.WATER_BUCKET),
		new Rule("Mob spawning", net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS, Items.ZOMBIE_HEAD),
		new Rule("Mob griefing", net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING, Items.CREEPER_HEAD),
		new Rule("Friendly fire", net.minecraft.world.level.gamerules.GameRules.PVP, Items.IRON_SWORD),
		new Rule("Fire damage", net.minecraft.world.level.gamerules.GameRules.FIRE_DAMAGE, Items.FLINT_AND_STEEL),
		new Rule("TNT explodes", net.minecraft.world.level.gamerules.GameRules.TNT_EXPLODES, Items.TNT)
	);

	private void openRules() {
		var server = Minecraft.getInstance().getSingleplayerServer();
		if (server == null) return;
		var rules = server.getGameRules();
		List<Item> list = new java.util.ArrayList<>();
		for (Rule rule : RULES) {
			boolean on = rules.get(rule.rule());
			list.add(new Item(rule.label() + ": " + (on ? "on" : "off"), rule.icon(), r -> {
				server.execute(() -> rules.set(rule.rule(), !on, server));
				tell(rule.label() + " is now " + (on ? "off" : "on"));
			}));
		}
		this.open("Game rules", list);
	}

	/** Once per tick while open, with c current. */
	void tick(Ctx c, Pad pad) {
		this.age++;
		float x = pad.rx(), y = pad.ry();
		int before = this.selected;
		if (x * x + y * y > 0.35F) {
			double angle = Math.atan2(x, -y); // 0 at the top, clockwise
			this.selected = Math.floorMod((int) Math.round(angle / (2 * Math.PI / this.items.size())), this.items.size());
		}
		if (pad.pressed(Pad.RIGHT)) this.selected = Math.floorMod(this.selected + 1, this.items.size());
		if (pad.pressed(Pad.LEFT)) this.selected = Math.floorMod(this.selected - 1, this.items.size());
		if (this.selected != before) Menus.sound("focus");

		int button = c.profile().bind(Controls.Bind.RADIAL);
		boolean releasedAfterHold = this.held && pad.released(button) && this.age > HOLD_TICKS;
		if (!pad.down(button)) this.held = false;
		if (pad.pressed(Pad.A) || releasedAfterHold) {
			this.pick(c);
			return;
		}
		if (pad.pressed(Pad.B) || (pad.pressed(button) && !this.held)) {
			Menus.sound("back");
			c.radial = null;
		}
	}

	private void pick(Ctx c) {
		List<Item> before = this.items;
		if (before == this.main) c.lastRadial = this.selected;
		this.items.get(this.selected).action().accept(this);
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F, 0.4F));
		if (this.items == before) c.radial = null; // done, unless it opened a sub-wheel
		else this.held = false;
	}

	void draw(GuiGraphicsExtractor g, Ctx c, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		int n = this.items.size();
		int d = Math.min(150, Math.min(width, height) * 4 / 5) & ~1; // diameter, gui pixels
		int cx = width / 2, cy = height / 2, x = cx - d / 2, y = cy - d / 2;
		float pop = Math.min(1F, ++this.frames / 6F);
		float s = 0.88F + 0.12F * (1 - (1 - pop) * (1 - pop));

		g.nextStratum();
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(s, s);
		g.pose().translate(-cx, -cy);
		g.blit(RenderPipelines.GUI_TEXTURED, Wheel.texture(n, d, this.selected), x, y, 0, 0, d, d, d, d, d, d);

		float outer = d / 2F - 0.5F, inner = outer * Wheel.INNER, mid = (inner + outer) / 2;
		for (int i = 0; i < n; i++) {
			double a = i * 2 * Math.PI / n;
			float r = i == this.selected ? mid + 1 : mid;
			int ix = cx + (int) Math.round(Math.sin(a) * r), iy = cy - (int) Math.round(Math.cos(a) * r);
			g.item(this.items.get(i).icon(), ix - 8, iy - (i == this.selected ? 9 : 8));
		}

		// The centre: what's selected, in the grey of a window's labels, and how to pick it.
		String label = this.items.get(this.selected).label();
		int room = (int) (inner * 2) - 10;
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(label), Math.max(20, room));
		int ty = cy - lines.size() * 9 / 2 - 4;
		for (var line : lines) {
			g.text(font, line, cx - font.width(line) / 2, ty, Gfx.LABEL, false);
			ty += 9;
		}
		Component a = Component.empty().append(Gfx.button(Pad.A, Gfx.style(c)));
		g.text(font, a, cx - font.width(a) / 2, ty + 1, 0xFFFFFFFF, false);
		g.pose().popMatrix();
		if (this.items != this.main) g.centeredText(font, this.title, cx, y - 11, 0xFFFFFFFF);
	}

	private static void say(String text) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.connection.sendChat(text);
	}

	/** The whole window, every player's view. */
	private static void screenshot() {
		Minecraft mc = Minecraft.getInstance();
		var target = Split.presentTarget() != null ? Split.presentTarget() : mc.gameRenderer.mainRenderTarget();
		Ctx c = Split.current(); // the save finishes on an IO thread, after this player's turn is over
		Menus.sound("screenshot");
		Screenshot.grab(mc.gameDirectory, target, msg -> mc.execute(() -> Split.runIfPresent(c, () -> mc.gui.hud.getChat().addClientSystemMessage(msg))));
	}
}

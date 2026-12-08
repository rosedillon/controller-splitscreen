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
		new Item("Quick chat", Items.OAK_SIGN, r -> r.open(PHRASES)),
		new Item("Chat", Items.WRITABLE_BOOK, r -> Controls.click(Minecraft.getInstance().options.keyChat)),
		new Item("Commands", Items.COMMAND_BLOCK, r -> Controls.click(Minecraft.getInstance().options.keyCommand)),
		new Item("Screenshot", Items.PAINTING, r -> screenshot()),
		new Item("Hide HUD", Items.GLASS, r -> Minecraft.getInstance().gui.hud.toggle()),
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

	private List<Item> items = MAIN;
	private int selected;
	private int age, frames;
	private boolean held = true; // opened by pressing the wheel button, which may still be down

	Radial(int lastPick) {
		this.selected = Math.floorMod(lastPick, MAIN.size());
	}

	private static Item phrase(String text, ItemLike icon) {
		return new Item(text, icon, r -> say(text));
	}

	private void open(List<Item> sub) {
		this.items = sub;
		this.selected = 0;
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
		if (this.selected != before) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.8F, 0.15F));

		int button = c.profile().bind(Controls.Bind.RADIAL);
		boolean releasedAfterHold = this.held && pad.released(button) && this.age > HOLD_TICKS;
		if (!pad.down(button)) this.held = false;
		if (pad.pressed(Pad.A) || releasedAfterHold) {
			this.pick(c);
			return;
		}
		if (pad.pressed(Pad.B) || (pad.pressed(button) && !this.held)) c.radial = null;
	}

	private void pick(Ctx c) {
		List<Item> before = this.items;
		if (before == MAIN) c.lastRadial = this.selected;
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
		if (this.items != MAIN) g.centeredText(font, "Quick chat", cx, y - 11, 0xFFFFFFFF);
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
		Screenshot.grab(mc.gameDirectory, target, msg -> mc.execute(() -> Split.runIfPresent(c, () -> mc.gui.hud.getChat().addClientSystemMessage(msg))));
	}
}

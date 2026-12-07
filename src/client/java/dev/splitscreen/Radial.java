package dev.splitscreen;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * A quick-action wheel in one player's view. The right stick points at an item, A picks it, B (or
 * the radial button again) closes it. The left stick still walks while it's open.
 */
final class Radial {
	private record Item(String label, Consumer<Radial> action) {}

	private static final List<String> PHRASES = List.of("Over here!", "Follow me", "Wait for me", "Need food", "Help!", "Nice!", "Let's go", "gg");
	private static final List<Item> MAIN = List.of(
		new Item("Camera", r -> Controls.click(Minecraft.getInstance().options.keyTogglePerspective)),
		new Item("Screenshot", r -> screenshot()),
		new Item("Chat", r -> Controls.click(Minecraft.getInstance().options.keyChat)),
		new Item("Quick chat", r -> r.items = PHRASES.stream().map(p -> new Item(p, x -> say(p))).toList()),
		new Item("Commands", r -> Controls.click(Minecraft.getInstance().options.keyCommand)),
		new Item("Drop stack", r -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.gameMode != null && mc.player != null && !mc.player.isSpectator()) mc.gameMode.dropItem(mc.player, true);
		}),
		new Item("Advancements", r -> Controls.click(Minecraft.getInstance().options.keyAdvancements)),
		new Item("Hide HUD", r -> Minecraft.getInstance().gui.hud.toggle())
	);

	private List<Item> items = MAIN;
	private int selected = -1;

	/** Once per tick while open, with c current. */
	void tick(Ctx c, Pad pad) {
		float x = pad.rx(), y = pad.ry();
		if (x * x + y * y > 0.4F) {
			double angle = Math.atan2(x, -y); // 0 at the top, clockwise
			this.selected = Math.floorMod((int) Math.round(angle / (2 * Math.PI / this.items.size())), this.items.size());
		}
		if (pad.pressed(Pad.A) && this.selected >= 0) {
			List<Item> before = this.items;
			this.items.get(this.selected).action().accept(this);
			if (this.items == before) c.radial = null; // done, unless it opened a sub-wheel
			else this.selected = -1;
		}
		if (pad.pressed(Pad.B) || pad.pressed(c.profile().bind(Controls.Bind.RADIAL))) c.radial = null;
	}

	void draw(GuiGraphicsExtractor g, Ctx c, int width, int height) {
		Font font = Minecraft.getInstance().font;
		int cx = width / 2, cy = height / 2, radius = Math.min(70, Math.min(width, height) / 3);
		g.nextStratum();
		g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFFFFFFFF);
		for (int i = 0; i < this.items.size(); i++) {
			double a = i * 2 * Math.PI / this.items.size();
			int x = cx + (int) (Math.sin(a) * radius), y = cy - (int) (Math.cos(a) * radius);
			String label = this.items.get(i).label();
			int w = font.width(label) + 10;
			boolean on = i == this.selected;
			g.fill(x - w / 2, y - 8, x + w / 2, y + 8, on ? 0xFFFFFFFF : 0xC0000000);
			g.fill(x - w / 2, y + 7, x + w / 2, y + 8, Gfx.COLORS[c.slot]);
			g.centeredText(font, label, x, y - 4, on ? 0xFF000000 : 0xFFFFFFFF);
		}
		int style = Gfx.style(c);
		Component hint = Component.empty().append(Gfx.button(Pad.A, style)).append(" Pick  ").append(Gfx.button(Pad.B, style)).append(" Close");
		g.centeredText(font, hint, cx, cy + 8, 0xFFCCCCCC); // under the centre, clear of the hotbar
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

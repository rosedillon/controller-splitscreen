package dev.splitscreen;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Pause menu, Splitscreen: everyone who's playing as a card along the top (their figure, name, colour and
 * controller), and everything you'd want to change one press away underneath.
 */
final class SplitscreenScreen extends Screen {
	private final @Nullable Screen last;
	private int cardsTop, cardsBottom, px, py, pw, ph;
	private int ticks;

	SplitscreenScreen(@Nullable Screen last) {
		super(Component.literal("Splitscreen"));
		this.last = last;
	}

	@Override
	protected void init() {
		Ctx me = Split.current();
		this.pw = Math.min(this.width - 8, 340);
		this.ph = this.height - 8;
		this.px = (this.width - this.pw) / 2;
		this.py = 4;
		int bw = Math.min(150, (this.pw - 24) / 2);
		int rows = 4, gridH = rows * 24 - 4;
		int footY = this.py + this.ph - 28;
		int gridY = footY - 8 - gridH;
		this.cardsTop = this.py + 30;
		this.cardsBottom = gridY - 8;
		int x0 = this.width / 2 - bw - 2, x1 = this.width / 2 + 2;

		Button look = Button.builder(Component.literal("Skin, cape and name..."), b -> this.minecraft.gui.setScreen(new LookScreen(this, me.profile())))
			.bounds(x0, gridY, bw, 20).build();
		look.active = me.profile != null || me == Split.P1;
		this.addRenderableWidget(look);
		this.addRenderableWidget(Button.builder(Component.literal("Controller settings..."), b -> this.minecraft.gui.setScreen(new PlayerSettingsScreen(this, me)))
			.bounds(x1, gridY, bw, 20).build());

		Button swap = Button.builder(Split.swapLabel(), b -> Split.swapViews()).bounds(x1, gridY + 24, bw, 20).build();
		swap.active = Split.active();
		this.addRenderableWidget(Button.builder(Split.layoutLabel(), b -> {
			Split.toggleLayout();
			b.setMessage(Split.layoutLabel());
			swap.setMessage(Split.swapLabel());
		}).bounds(x0, gridY + 24, bw, 20).build());
		this.addRenderableWidget(swap);

		this.addRenderableWidget(Button.builder(Component.literal("Controllers..."), b -> this.minecraft.gui.setScreen(new ControllersScreen(this)))
			.bounds(x0, gridY + 48, bw, 20).build());
		this.addRenderableWidget(Button.builder(Split.hudLiftLabel(), b -> {
			Split.cycleHudLift();
			b.setMessage(Split.hudLiftLabel());
		}).bounds(x1, gridY + 48, bw, 20).build());

		CycleButton<Boolean> pause = CycleButton.onOffBuilder(Settings.pauseEveryone())
			.create(x0, gridY + 72, bw, 20, Component.literal("Pause everyone"), (b, v) -> Settings.setPauseEveryone(v));
		this.addRenderableWidget(pause);
		CycleButton<Boolean> names = CycleButton.onOffBuilder(Settings.nameTags())
			.create(x1, gridY + 72, bw, 20, Component.literal("Name in corner"), (b, v) -> Settings.setNameTags(v));
		this.addRenderableWidget(names);

		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(x0, footY, bw * 2 + 4, 20).build());
		this.setInitialFocus(look);
	}

	@Override
	public void tick() {
		this.ticks++;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		Gfx.window(g, this.font, this.title, this.px, this.py, this.pw, this.ph);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractRenderState(g, mouseX, mouseY, a);
		Font font = this.font;
		List<Ctx> all = Split.all();
		String summary = all.size() + (all.size() == 1 ? " player" : " players") + (all.size() > 1 ? "  ·  " + (Settings.vertical() ? "Side by side" : "Top and bottom") : "");
		Gfx.label(g, font, Component.literal(summary), this.width / 2, this.py + 18, this.pw - 16);

		int h = this.cardsBottom - this.cardsTop;
		if (h < 24) return;
		int gap = 6, n = Split.MAX_PLAYERS;
		int cardW = Math.min(96, (this.pw - 16 - gap * (n - 1)) / n);
		int total = cardW * n + gap * (n - 1);
		int x = (this.width - total) / 2;
		Ctx me = Split.current();
		Pad spare = Split.spare();
		boolean canJoin = Minecraft.getInstance().getSingleplayerServer() != null;
		for (int slot = 0; slot < n; slot++) {
			Ctx c = null;
			for (Ctx o : all) if (o.slot == slot) c = o;
			this.card(g, c, slot, x + slot * (cardW + gap), this.cardsTop, cardW, h, c == me, spare, canJoin, a);
		}
	}

	/** One player: a sunken card with their figure, name and controller. Yours has the selection frame. */
	private void card(GuiGraphicsExtractor g, @Nullable Ctx c, int slot, int x, int y, int w, int h, boolean me, @Nullable Pad spare, boolean canJoin, float a) {
		Font font = this.font;
		Gfx.recess(g, x, y, w, h);
		int cx = x + w / 2;
		if (c == null) {
			g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x30000000); // nobody here: a little darker
			Gfx.label(g, font, Component.literal("Player " + (slot + 1)), cx, y + 8, w - 6);
			Component hint;
			if (!canJoin) hint = Component.literal("Join from a world you host");
			else if (spare != null) hint = Component.literal("Press ").append(Gfx.button(Pad.START, spare.iconStyle()));
			else hint = Component.literal("Connect a controller");
			List<net.minecraft.util.FormattedCharSequence> lines = font.split(hint, w - 8);
			int ty = y + h / 2 - lines.size() * 5;
			for (var line : lines) {
				g.text(font, line, cx - font.width(line) / 2, ty, 0xFF505050, false);
				ty += 10;
			}
			return;
		}
		Profile p = c.profile();
		String name = c.profile != null ? p.name : c == Split.P1 ? Split.p1Display() : "Choosing...";
		int textY = y + h - 22;
		if (h >= 70) {
			int fh = textY - y - 8;
			int fw = fh * 3 / 5;
			Figure.draw(g, slot, Looks.preview(Looks.Look.of(p), p == Profile.DEFAULT ? new java.util.UUID(0, slot) : p.id(), c.profile != null ? name : ""), cx - fw / 2, y + 6, cx + fw / 2, textY - 2,
				20F + (float) Math.sin((this.ticks + a + slot * 17) * 0.04F) * 12F, this.ticks + a);
		} else {
			textY = y + 8;
		}
		Gfx.label(g, font, Component.literal(name), cx, textY, w - 6);
		Component device;
		if (c.pad != null) device = Component.empty().append(Gfx.button(Pad.A, c.pad.iconStyle())).append(" " + font.plainSubstrByWidth(c.pad.name, w - 22));
		else if (c == Split.P1) device = Component.literal("Keyboard");
		else device = Component.literal("No controller");
		var line = font.split(device, w - 4).getFirst();
		g.text(font, line, cx - font.width(line) / 2, textY + 11, c.pad == null && c != Split.P1 ? Gfx.WARNING : 0xFF505050, false);
		if (me) Gfx.selection(g, x, y, w, h);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.last);
	}
}

package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/**
 * A profile's look: a figure in the middle wearing the current choice, with the skins (or capes) either side
 * of it shown smaller. Left and right flip through them; on the cape row the figure turns round to show its back.
 */
final class LookScreen extends Screen {
	/** One entry in the skin carousel. */
	private record Skin(String label, String from, String file, boolean slim) {}

	private final @Nullable Screen last;
	private final Profile p;
	private final List<Skin> skins = new ArrayList<>();
	private final List<String> capes = new ArrayList<>();
	private Looks.Look look;
	private int skin, cape;
	private Carousel skinRow, capeRow, armsRow;
	private EditBox nameBox, accountBox;
	private @Nullable Component nameError;
	/** The account name the preview shows, once typing has paused (so each keystroke isn't a lookup). */
	private String previewAccount;
	private int typedAt = -1, ticks;
	private float yaw = 25F;
	private boolean side;
	/** The window, and the sunken stage inside it where the figure stands. */
	private int px, py, pw, ph, sx0, sy0, sx1, sy1;

	LookScreen(@Nullable Screen last, Profile p) {
		super(Component.literal(p.name));
		this.last = last;
		this.p = p;
		this.look = Looks.Look.of(p);
		this.previewAccount = this.accountName();
	}

	@Override
	protected void init() {
		Looks.forget(); // pick up pictures added to the folder since last time
		this.skins.clear();
		this.skins.add(new Skin("Minecraft account", Profile.SKIN_ACCOUNT, "", false));
		for (Looks.Builtin b : Looks.BUILTINS) this.skins.add(new Skin(b.label(), Profile.SKIN_BUILTIN, b.path(), b.skin().model() == net.minecraft.world.entity.player.PlayerModelType.SLIM));
		for (String f : Looks.skinFiles()) this.skins.add(new Skin(f.substring(0, f.length() - 4), Profile.SKIN_FILE, f, false));
		this.capes.clear();
		this.capes.add(Profile.CAPE_NONE);
		this.capes.add(Profile.CAPE_ACCOUNT);
		for (Looks.Cape c : Looks.CAPES) this.capes.add(c.hash());
		this.skin = Math.max(0, this.indexOfSkin());
		this.cape = Math.max(0, this.capes.indexOf(this.look.cape()));

		this.side = this.width >= 380 && this.width > this.height * 1.25F;
		this.pw = Math.min(this.width - 8, this.side ? 440 : 260);
		this.ph = this.height - 8 - 14; // the button hints go under it
		this.px = (this.width - this.pw) / 2;
		this.py = 4;
		int footY = this.py + this.ph - 28;
		int rowW = Math.min(200, this.side ? this.pw / 2 - 20 : this.pw - 20);
		int rows = 4, rowsH = rows * 24;
		int rowX = this.side ? this.px + this.pw / 2 + (this.pw / 2 - rowW) / 2 - 4 : this.px + (this.pw - rowW) / 2;
		int rowY = this.side ? this.py + Math.max(30, (footY - this.py - rowsH) / 2 + 6) : footY - 6 - rowsH;
		this.sx0 = this.px + 8;
		this.sy0 = this.py + 20;
		this.sx1 = this.side ? this.px + this.pw / 2 - 4 : this.px + this.pw - 8;
		this.sy1 = this.side ? footY - 6 : rowY - 14;

		this.nameBox = new EditBox(this.font, rowX, rowY, rowW, 20, Component.literal("Name"));
		this.nameBox.setMaxLength(16);
		this.nameBox.setValue(this.p.name);
		this.nameBox.setHint(Component.literal("Name"));
		this.nameBox.setResponder(this::rename);
		boolean renamable = this.p.local();
		this.nameBox.setEditable(renamable);
		this.nameBox.active = renamable;
		this.addRenderableWidget(this.nameBox);

		this.skinRow = this.addRenderableWidget(new Carousel(rowX, rowY + 24, rowW, "Skin", () -> this.skins.get(this.skin).label(), d -> {
			this.skin = Math.floorMod(this.skin + d, this.skins.size());
			Skin s = this.skins.get(this.skin);
			this.look = this.look.withSkin(s.from(), s.file(), s.from().equals(Profile.SKIN_FILE) ? this.look.slim() : s.slim());
			this.refresh();
		}));
		this.accountBox = new EditBox(this.font, rowX, rowY + 48, rowW, 20, Component.literal("Account"));
		this.accountBox.setMaxLength(16);
		this.accountBox.setValue(this.look.skinAccount().isBlank() ? this.p.name : this.look.skinAccount());
		this.accountBox.setHint(Component.literal("Account name"));
		this.accountBox.setResponder(v -> {
			this.look = new Looks.Look(this.look.skinFrom(), v.trim(), this.look.skinFile(), this.look.slim(), this.look.cape());
			this.typedAt = this.ticks;
		});
		this.addRenderableWidget(this.accountBox);
		this.armsRow = this.addRenderableWidget(new Carousel(rowX, rowY + 48, rowW, "Arms", () -> this.look.slim() ? "Slim" : "Classic", d -> {
			this.look = this.look.withSkin(this.look.skinFrom(), this.look.skinFile(), !this.look.slim());
			this.refresh();
		}));
		this.capeRow = this.addRenderableWidget(new Carousel(rowX, rowY + 72, rowW, "Cape", () -> Looks.capeLabel(this.capes.get(this.cape)), d -> {
			this.cape = Math.floorMod(this.cape + d, this.capes.size());
			this.look = this.look.withCape(this.capes.get(this.cape));
			this.refresh();
		}));

		int bw = Math.min(150, (this.pw - 24) / 2);
		this.addRenderableWidget(Button.builder(Component.literal("Skins folder"), b -> org.lwjgl.sdl.SDLMisc.SDL_OpenURL(Looks.SKINS.toUri().toString()))
			.bounds(this.width / 2 - bw - 4, footY, bw, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(this.width / 2 + 4, footY, bw, 20).build());
		this.refresh();
		this.setInitialFocus(this.skinRow);
	}

	private int indexOfSkin() {
		for (int i = 0; i < this.skins.size(); i++) {
			Skin s = this.skins.get(i);
			if (s.from().equals(this.look.skinFrom()) && (s.from().equals(Profile.SKIN_ACCOUNT) || s.file().equals(this.look.skinFile()))) return i;
		}
		return -1;
	}

	/** The account an account skin is borrowed from: the profile's own name unless another is typed. */
	private String accountName() {
		return this.look.skinAccount().isBlank() ? this.p.name : this.look.skinAccount().trim();
	}

	private void rename(String name) {
		if (name.equals(this.p.name)) {
			this.nameError = null;
		} else if (!Profile.validName(name)) {
			this.nameError = Component.literal("3 to 16 letters, numbers or _");
		} else if (Profile.nameTaken(name, this.p) || !Split.nameFree(name) || name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName())) {
			this.nameError = Component.literal("Someone already has that name");
		} else {
			this.nameError = null;
			this.p.name = name;
		}
	}

	/** Show only the rows that mean something for the chosen skin. */
	private void refresh() {
		String from = this.look.skinFrom();
		this.accountBox.visible = this.accountBox.active = from.equals(Profile.SKIN_ACCOUNT);
		this.armsRow.visible = this.armsRow.active = from.equals(Profile.SKIN_FILE);
		boolean accountCape = from.equals(Profile.SKIN_ACCOUNT);
		if (!accountCape && this.capes.get(this.cape).equals(Profile.CAPE_ACCOUNT)) { // no account to take a cape from
			this.cape = 0;
			this.look = this.look.withCape(Profile.CAPE_NONE);
		}
	}

	@Override
	public void tick() {
		this.ticks++;
		if (this.typedAt >= 0 && this.ticks - this.typedAt > 12) {
			this.typedAt = -1;
			this.previewAccount = this.accountName();
		}
	}

	private PlayerSkin skinFor(Looks.Look l) {
		Looks.Look shown = l.skinFrom().equals(Profile.SKIN_ACCOUNT)
			? new Looks.Look(l.skinFrom(), this.previewAccount, l.skinFile(), l.slim(), l.cape()) : l;
		return Looks.preview(shown, this.p.id(), this.p.name);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractRenderState(g, mouseX, mouseY, a);
		Ctx viewer = Split.current();
		float time = this.ticks + a;
		boolean onCape = this.getFocused() == this.capeRow;
		boolean onSkin = this.getFocused() == this.skinRow || this.getFocused() == this.armsRow;
		float target = onCape ? 160F : 25F;
		this.yaw += (target - this.yaw) * Math.min(1F, 0.25F * Math.max(a, 0.3F));

		// The stage: the big figure, with the neighbouring choices either side.
		int stageX0 = this.sx0, stageX1 = this.sx1;
		int stageY0 = this.sy0 + 4, stageY1 = this.sy1 - 2;
		int cx = (stageX0 + stageX1) / 2;
		int bigH = Math.max(40, stageY1 - stageY0 - 12);
		int bigW = bigH * 3 / 5;
		Figure.draw(g, 0, this.skinFor(this.look), cx - bigW / 2, stageY0, cx + bigW / 2, stageY1 - 4, this.yaw + (float) Math.sin(time * 0.03F) * 6F, time);

		if (onSkin || onCape) {
			int smallH = bigH * 3 / 5, smallW = smallH * 3 / 5;
			// As far out as the stage allows, so both sides show; neither if they'd overlap the big one.
			int gap = Math.min((stageX1 - stageX0) / 2 - smallW / 2 - 6, Math.max(bigW / 2 + smallW / 2 + 10, (stageX1 - stageX0) / 4));
			if (gap < bigW / 2 + smallW / 2 + 4) gap = Integer.MAX_VALUE / 4;
			for (int d : new int[] {-1, 1}) {
				Looks.Look l;
				String label;
				if (onCape) {
					int i = Math.floorMod(this.cape + d, this.capes.size());
					l = this.look.withCape(this.capes.get(i));
					label = Looks.capeLabel(this.capes.get(i));
				} else {
					int i = Math.floorMod(this.skin + d, this.skins.size());
					Skin s = this.skins.get(i);
					l = this.look.withSkin(s.from(), s.file(), s.from().equals(Profile.SKIN_FILE) ? this.look.slim() : s.slim());
					label = s.label();
				}
				int x = cx + d * gap;
				if (x - smallW / 2 < stageX0 + 2 || x + smallW / 2 > stageX1 - 2) continue; // no room
				int y1 = stageY1 - 12, y0 = y1 - smallH;
				Figure.draw(g, d < 0 ? 1 : 2, this.skinFor(l), x - smallW / 2, y0, x + smallW / 2, y1, (onCape ? 160F : 25F) - d * 20F, time);
				Gfx.label(g, this.font, Component.literal(label), x, y1 + 2, smallW + 30);
				Station.arrow(g, cx + d * (bigW / 2 + 6) - (d < 0 ? 4 : 0), (stageY0 + stageY1) / 2, d);
			}
		}

		caption(g, this.nameBox, "Name");
		if (this.accountBox.visible) caption(g, this.accountBox, "Account");
		if (this.nameError != null) {
			g.text(this.font, this.nameError, this.nameBox.getX(), this.nameBox.getY() - 10, Gfx.WARNING, false);
		} else if (!this.p.local()) {
			g.text(this.font, Component.literal("Your account's name"), this.nameBox.getX(), this.nameBox.getY() - 10, Gfx.LABEL, false);
		} else if (Minecraft.getInstance().level != null && !this.p.name.equals(this.p.inWorldAs) && this.p.inWorldAs != null) {
			g.text(this.font, Component.literal("New name shows when you next join"), this.nameBox.getX(), this.nameBox.getY() - 10, Gfx.LABEL, false);
		}
		if (this.look.skinFrom().equals(Profile.SKIN_FILE) && this.skins.stream().noneMatch(s -> s.from().equals(Profile.SKIN_FILE))) {
			Gfx.label(g, this.font, Component.literal("Put skin pictures in the skins folder"), this.skinRow.getX() + this.skinRow.getWidth() / 2, this.capeRow.getBottom() + 4, this.pw - 16);
		}

		if (viewer.onPad()) {
			Gfx.hintBar(g, viewer, this.width / 2, this.py + this.ph + 4, this.width - 8, List.of(
				new Object[] {Pad.LEFT, "Change"}, new Object[] {Pad.A, this.getFocused() instanceof EditBox ? "Type" : "Select"}, new Object[] {Pad.B, "Done"}));
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		Gfx.window(g, this.font, Component.literal(this.p.name), this.px, this.py, this.pw, this.ph);
		Gfx.recess(g, this.sx0, this.sy0, this.sx1 - this.sx0, this.sy1 - this.sy0);
	}

	/** What a text box is for, faint at its right-hand end. */
	private void caption(GuiGraphicsExtractor g, EditBox box, String text) {
		if (box.getValue().length() > 12) return; // a long name runs under it
		g.text(this.font, text, box.getRight() - 6 - this.font.width(text), box.getY() + (box.getHeight() - 8) / 2, 0xFF6A6A6A);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.last);
	}

	@Override
	public void removed() {
		this.look.applyTo(this.p);
		this.p.save();
		Skins.prepare(this.p); // the account to borrow from, for the next join
		super.removed();
	}

	/** A row that flips through choices: left and right (or clicking either half) go back and forth, A goes forward. */
	static final class Carousel extends AbstractButton {
		private final String label;
		private final Supplier<String> value;
		private final IntConsumer step;
		/** What A does, if not "next". */
		private final @Nullable Runnable press;

		Carousel(int x, int y, int width, String label, Supplier<String> value, IntConsumer step) {
			this(x, y, width, label, value, step, null);
		}

		Carousel(int x, int y, int width, String label, Supplier<String> value, IntConsumer step, @Nullable Runnable press) {
			super(x, y, width, 20, Component.empty());
			this.label = label;
			this.value = value;
			this.step = step;
			this.press = press;
		}

		private void go(int d) {
			this.step.accept(d);
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), d < 0 ? 0.9F : 1.1F, 0.4F));
		}

		@Override
		public void onPress(InputWithModifiers input) {
			if (this.press != null) this.press.run();
			else this.go(1);
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			double third = this.getWidth() / 3.0;
			if (this.press != null && event.x() > this.getX() + third && event.x() < this.getRight() - third) this.press.run();
			else this.go(event.x() < this.getX() + this.getWidth() / 2.0 ? -1 : 1);
		}

		@Override
		public void playDownSound(net.minecraft.client.sounds.SoundManager sounds) {
			// go() has its own, pitched by direction
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			if (!this.isActive()) return false;
			if (event.shortcutKey() == Menus.LEFT[1]) {
				this.go(-1);
				return true;
			}
			if (event.shortcutKey() == Menus.RIGHT[1]) {
				this.go(1);
				return true;
			}
			if (event.isSelection()) {
				this.onPress(event);
				return true;
			}
			return false;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
			this.extractDefaultSprite(g);
			var font = Minecraft.getInstance().font;
			int colour = this.active ? 0xFFFFFFFF : 0xFFA0A0A0;
			int midY = this.getY() + (this.height - 8) / 2;
			g.text(font, "<", this.getX() + 6, midY, colour);
			g.text(font, ">", this.getRight() - 6 - font.width(">"), midY, colour);
			String text = this.label.isEmpty() ? this.value.get() : this.label + ": " + this.value.get();
			text = font.plainSubstrByWidth(text, this.width - 30);
			g.centeredText(font, text, this.getX() + this.width / 2, midY, colour);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}

		@Override
		public Component getMessage() {
			return Component.literal(this.label.isEmpty() ? this.value.get() : this.label + ": " + this.value.get());
		}
	}
}

package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Who's playing: a figure for each profile, flipped through with left and right, picked with A. The last
 * stop makes a new one. A new player sees this first; player 1 opens it from the title screen, where the
 * signed-in account is offered too.
 */
final class ProfileScreen extends Screen implements Menus.PadScreen {
	private static final String NEW = "\u0000new";

	private final @Nullable Screen parent;
	private final int slot;
	private final @Nullable String account;
	private final Predicate<String> free;
	/** The profile's key, or null for the account. */
	private final Consumer<@Nullable String> pick;
	private final Runnable cancel;
	/** Profile keys, with "" for the account and NEW for making one. */
	private final List<String> entries = new ArrayList<>();
	private int at;
	private int ticks;
	private LookScreen.Carousel row;
	private Button look, delete, create;
	private EditBox name;
	/** The window, and the sunken stage where the figures stand. */
	private int px, py, pw, ph, stageTop, stageBottom;

	ProfileScreen(@Nullable Screen parent, Component title, int slot, @Nullable String account, Predicate<String> free,
		Consumer<@Nullable String> pick, Runnable cancel) {
		super(title);
		this.parent = parent;
		this.slot = slot;
		this.account = account;
		this.free = free;
		this.pick = pick;
		this.cancel = cancel;
	}

	@Override
	protected void init() {
		String was = this.entries.isEmpty() ? null : this.entries.get(this.at);
		this.entries.clear();
		if (this.account != null) this.entries.add("");
		this.entries.addAll(Profile.names());
		this.entries.add(NEW);
		this.at = was != null && this.entries.contains(was) ? this.entries.indexOf(was) : this.firstFree();

		this.pw = Math.min(this.width - 8, 300);
		this.ph = this.height - 8 - 14; // the button hints go under it
		this.px = (this.width - this.pw) / 2;
		this.py = 4;
		int footY = this.py + this.ph - 28;
		int rowW = Math.min(200, this.pw - 20);
		int x = (this.width - rowW) / 2;
		int y = footY - 4 - 48; // the carousel, then its buttons, then Cancel
		this.stageTop = this.py + 20;
		this.stageBottom = y - 18;
		this.row = this.addRenderableWidget(new LookScreen.Carousel(x, y, rowW, "", this::label, d -> this.at = Math.floorMod(this.at + d, this.entries.size()), this::play));
		int half = (rowW - 4) / 2;
		this.look = this.addRenderableWidget(Button.builder(Component.literal("Look and name..."), b -> this.edit()).bounds(x, y + 24, half, 20).build());
		this.delete = this.addRenderableWidget(Button.builder(Component.literal("Delete..."), b -> this.delete()).bounds(x + half + 4, y + 24, half, 20).build());
		this.name = new EditBox(this.font, x, y + 24, half, 20, Component.literal("Name"));
		this.name.setMaxLength(16);
		this.name.setHint(Component.literal("New name"));
		this.name.setValue(this.suggestion());
		this.addRenderableWidget(this.name);
		this.create = this.addRenderableWidget(Button.builder(Component.literal("Create"), b -> this.make()).bounds(x + half + 4, y + 24, half, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(this.width / 2 - rowW / 2, footY, rowW, 20).build());
		this.refresh();
		this.setInitialFocus(this.row);
	}

	private int firstFree() {
		int last = this.entries.indexOf(Settings.get("lastProfile." + this.slot, "")); // whoever had this seat last time
		if (last >= 0 && this.pickable(this.entries.get(last))) return last;
		for (int i = 0; i < this.entries.size(); i++) if (this.pickable(this.entries.get(i))) return i;
		return this.entries.size() - 1;
	}

	private String entry() {
		return this.entries.get(this.at);
	}

	private boolean pickable(String e) {
		if (e.equals(NEW)) return false;
		if (e.isEmpty()) return true;
		return this.free.test(Profile.get(e).name);
	}

	private String label() {
		String e = this.entry();
		if (e.equals(NEW)) return "New profile";
		if (e.isEmpty()) return this.account + " (account)";
		return Profile.get(e).name;
	}

	private void refresh() {
		String e = this.entry();
		boolean isNew = e.equals(NEW), local = !isNew && !e.isEmpty();
		this.look.visible = !isNew;
		this.look.active = !isNew;
		this.delete.visible = this.delete.active = local && this.free.test(Profile.get(e).name);
		this.name.visible = this.name.active = isNew;
		this.create.visible = isNew;
		String typed = this.name.getValue();
		this.create.active = isNew && Profile.validName(typed) && !Profile.nameTaken(typed, null) && this.free.test(typed) && !typed.equalsIgnoreCase(this.account);
	}

	@Override
	public void tick() {
		this.ticks++;
		this.refresh();
	}

	private void play() {
		String e = this.entry();
		if (e.equals(NEW)) {
			this.setFocused(this.name);
			return;
		}
		if (!this.pickable(e)) return;
		this.pick.accept(e.isEmpty() ? null : e);
	}

	private void make() {
		if (!this.create.active) return;
		Profile.create(this.name.getValue());
		this.pick.accept(this.name.getValue());
	}

	private void edit() {
		String e = this.entry();
		if (e.equals(NEW)) return;
		Profile p = Profile.get(e.isEmpty() ? this.account : e);
		this.minecraft.gui.setScreen(new LookScreen(this, p));
	}

	private void delete() {
		String e = this.entry();
		if (e.isEmpty() || e.equals(NEW) || !this.free.test(Profile.get(e).name)) return;
		Profile p = Profile.get(e);
		this.minecraft.gui.setScreen(new ConfirmScreen(yes -> {
			if (yes) {
				p.delete();
				this.entries.clear(); // start from the first free one again
			}
			this.minecraft.gui.setScreen(this);
		}, Component.literal("Delete " + p.name + "?"), Component.literal("Their settings and look go. Their things stay in each world, and come back if you make a profile called " + p.key + " again."),
			Component.literal("Delete"), CommonComponents.GUI_CANCEL));
	}

	/** PlayerN for this slot, which is also the name players had before profiles existed. */
	private String suggestion() {
		for (int n = this.slot + 1; ; n++) {
			String name = "Player" + n;
			if (!Profile.nameTaken(name, null) && this.free.test(name)) return name;
		}
	}

	@Override
	public boolean pad(Ctx c, Pad pad) {
		if (pad.pressed(Pad.Y) && this.look.active) {
			this.edit();
			return true;
		}
		if (pad.pressed(Pad.X) && this.delete.active) {
			this.delete();
			return true;
		}
		return false;
	}

	private @Nullable Profile profileAt(int i) {
		String e = this.entries.get(Math.floorMod(i, this.entries.size()));
		if (e.equals(NEW)) return null;
		return Profile.get(e.isEmpty() ? this.account : e);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractRenderState(g, mouseX, mouseY, a);
		float time = this.ticks + a;
		int top = this.stageTop + 4, bottom = this.stageBottom - 4;
		int cx = this.width / 2;
		int bigH = Math.max(30, bottom - top);
		int bigW = bigH * 3 / 5;
		Profile p = this.profileAt(this.at);
		if (p != null) {
			Figure.draw(g, 0, Looks.preview(Looks.Look.of(p), p.id(), p.name), cx - bigW / 2, top, cx + bigW / 2, bottom, 20F + (float) Math.sin(time * 0.04F) * 10F, time);
		} else {
			newProfile(g, cx, top, bottom, bigW);
		}
		String e = this.entry();
		Component note = e.equals(NEW) ? Component.literal("Type a name, then Create")
			: !this.pickable(e) ? Component.literal("Already playing")
			: e.isEmpty() ? Component.literal("Your account: needed for servers") : Component.literal("Keeps your things in every world");
		g.text(this.font, note, cx - this.font.width(note) / 2, this.stageBottom + 5, e.equals(NEW) || this.pickable(e) ? Gfx.LABEL : Gfx.WARNING, false);

		int smallH = bigH * 3 / 5, smallW = smallH * 3 / 5;
		for (int d : new int[] {-1, 1}) {
			if (this.entries.size() < 2 || (this.entries.size() == 2 && d < 0)) continue;
			int x = cx + d * (bigW / 2 + smallW / 2 + 24);
			if (x - smallW / 2 < this.px + 10 || x + smallW / 2 > this.px + this.pw - 10) continue; // no room in the stage
			Profile q = this.profileAt(this.at + d);
			int y1 = bottom, y0 = y1 - smallH;
			if (q != null) Figure.draw(g, d < 0 ? 1 : 2, Looks.preview(Looks.Look.of(q), q.id(), q.name), x - smallW / 2, y0, x + smallW / 2, y1, 20F - d * 25F, time);
			else {
				newProfile(g, x, y0, y1, smallW);
			}
			Station.arrow(g, cx + d * (bigW / 2 + 8) - (d < 0 ? 4 : 0), (top + bottom) / 2, d);
		}

		Ctx viewer = Split.current();
		if (viewer.onPad() || this.slot > 0) {
			List<Object[]> hints = new ArrayList<>();
			hints.add(new Object[] {Pad.A, e.equals(NEW) ? "Name it" : "Play"});
			hints.add(new Object[] {Pad.LEFT, "Choose"});
			if (this.look.active) hints.add(new Object[] {Pad.Y, "Look"});
			if (this.delete.active) hints.add(new Object[] {Pad.X, "Delete"});
			hints.add(new Object[] {Pad.B, "Cancel"});
			Gfx.hintBar(g, viewer, this.width / 2, this.py + this.ph + 4, this.width, hints);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		Gfx.window(g, this.font, this.title, this.px, this.py, this.pw, this.ph);
		Gfx.recess(g, this.px + 8, this.stageTop, this.pw - 16, this.stageBottom - this.stageTop);
	}

	/** Where a new profile would stand: an empty slot with a plus in it. */
	private static void newProfile(GuiGraphicsExtractor g, int cx, int top, int bottom, int w) {
		int size = Math.min(w, Math.max(16, (bottom - top) / 3));
		int x = cx - size / 2, y = (top + bottom) / 2 - size / 2;
		Gfx.slot(g, x, y, size, Gfx.SLOT);
		int arm = size / 4;
		g.fill(cx - 1, y + size / 2 - arm, cx + 1, y + size / 2 + arm, Gfx.LABEL);
		g.fill(cx - arm, y + size / 2 - 1, cx + arm, y + size / 2 + 1, Gfx.LABEL);
	}

	/** Cancel (or B): a new player goes back out of splitscreen, player 1 back to the title screen. */
	@Override
	public void onClose() {
		this.cancel.run();
	}
}

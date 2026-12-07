package dev.splitscreen;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * A profile's skin and cape, apart from its name: borrow any account's skin, wear a picture from the
 * skins folder, or keep the default; and pick any official cape.
 */
final class LookScreen extends OptionsSubScreen {
	private final Profile p;
	private EditBox account;
	private CycleButton<String> picture;
	private CycleButton<Boolean> arms;
	private Button cape;

	LookScreen(Screen last, Profile p) {
		super(last, Minecraft.getInstance().options, Component.literal(p.name + "'s skin and cape"));
		this.p = p;
	}

	@Override
	protected void addOptions() {
		Profile p = this.p;
		this.list.addHeader(Component.literal("Skin"));
		CycleButton<String> from = CycleButton.<String>builder(v -> Component.literal(switch (v) {
			case Profile.SKIN_FILE -> "Picture file";
			case Profile.SKIN_DEFAULT -> "Default";
			default -> "An account's";
		}), p.skinFrom).withValues(Profile.SKIN_ACCOUNT, Profile.SKIN_FILE, Profile.SKIN_DEFAULT)
			.create(Component.literal("Skin"), (b, v) -> {
				p.skinFrom = v;
				this.refresh();
			});
		this.account = new EditBox(this.font, 150, 20, Component.literal("Account name"));
		this.account.setMaxLength(16);
		this.account.setHint(Component.literal("Account name"));
		this.account.setValue(p.skinAccount.isBlank() ? p.name : p.skinAccount);
		this.account.setResponder(v -> p.skinAccount = v.trim());
		this.list.addSmall(from, this.account);

		List<String> files = Looks.skinFiles();
		if (!files.contains(p.skinFile)) p.skinFile = files.isEmpty() ? "" : files.getFirst();
		this.picture = CycleButton.<String>builder(v -> Component.literal(v.isEmpty() ? "None in the folder" : v), p.skinFile)
			.withValues(files.isEmpty() ? List.of("") : files)
			.create(Component.literal("Picture"), (b, v) -> p.skinFile = v);
		this.arms = CycleButton.<Boolean>builder(v -> Component.literal(v ? "Slim" : "Classic"), p.slim)
			.withValues(false, true)
			.create(Component.literal("Arms"), (b, v) -> p.slim = v);
		this.list.addSmall(this.picture, this.arms);
		this.list.addSmall(
			Button.builder(Component.literal("Open skins folder"), b -> org.lwjgl.sdl.SDLMisc.SDL_OpenURL(Looks.SKINS.toUri().toString())).width(150).build(),
			Button.builder(Component.literal("Reload pictures"), b -> {
				Looks.forget();
				this.minecraft.gui.setScreen(new LookScreen(this.lastScreen, p));
			}).width(150).build()
		);

		this.list.addHeader(Component.literal("Cape"));
		this.cape = Button.builder(Component.empty(), b -> this.minecraft.gui.setScreen(new CapeScreen(this, p))).width(150).build();
		this.list.addSmall(this.cape, null);
		this.list.addHeader(Component.literal("An account's skin changes next time this player joins"));
		this.refresh();
	}

	private void refresh() {
		boolean fromAccount = Profile.SKIN_ACCOUNT.equals(this.p.skinFrom), fromFile = Profile.SKIN_FILE.equals(this.p.skinFrom);
		this.account.active = fromAccount;
		this.account.setEditable(fromAccount);
		this.picture.active = fromFile && !this.p.skinFile.isEmpty();
		this.arms.active = fromFile;
		this.cape.setMessage(Component.literal("Cape: " + Looks.capeLabel(this.p.cape)));
	}

	@Override
	public void tick() {
		this.refresh();
	}

	@Override
	public void removed() {
		this.p.save();
		Skins.prepare(this.p); // the account to borrow from, for the next join
		super.removed();
	}
}

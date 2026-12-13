package dev.splitscreen;

import dev.splitscreen.mixin.KeyMappingAccessor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Inventory;

/**
 * Turns one player's gamepad into key presses, analog movement, camera turns and a menu cursor.
 * Bindings drive the player's KeyMappings, so vanilla handles the actual gameplay; Split swaps the
 * KeyMapping state per player, so every pad only ever touches its own player.
 */
public final class Controls {
	private static final float LOOK_SPEED = 30F; // Entity.turn units per tick at full tilt (x0.15 = degrees)
	/** The bindings hold() presses, by padHeld slot. */
	private static final java.util.List<java.util.function.Function<Options, KeyMapping>> HELD = java.util.List.of(
		x -> x.keyJump, x -> x.keyAttack, x -> x.keyUse, x -> x.keySprint, x -> x.keyUp,
		x -> x.keyDown, x -> x.keyLeft, x -> x.keyRight, x -> x.keyShift, x -> x.keyPlayerList
	);

	private Controls() {}

	/** In-game actions a player can rebind. Menu controls stay fixed. */
	enum Bind {
		JUMP("Jump", Pad.A), ATTACK("Attack / Mine", Pad.RT), USE("Use / Place", Pad.LT), SPRINT("Sprint", Pad.L3),
		SNEAK("Sneak", Pad.R3), DROP("Drop item", Pad.B), INVENTORY("Inventory", Pad.Y), SWAP_HANDS("Swap offhand", Pad.X),
		PERSPECTIVE("Camera", Pad.UP), PICK_BLOCK("Pick block", Pad.RIGHT), CHAT("Chat", Pad.LEFT), PLAYER_LIST("Player list", Pad.BACK),
		HOTBAR_LEFT("Hotbar left", Pad.LB), HOTBAR_RIGHT("Hotbar right", Pad.RB), PAUSE("Pause", Pad.START), RADIAL("Quick wheel", Pad.DOWN);

		final String label;
		final int button;

		Bind(String label, int button) {
			this.label = label;
			this.button = button;
		}
	}

	/**
	 * The current player's button for a key binding, when they're on a controller, or null to keep the key's
	 * own name. The controls screen always shows keys: it's where keyboard bindings are changed.
	 */
	public static net.minecraft.network.chat.@org.jspecify.annotations.Nullable Component buttonName(KeyMapping key) {
		Ctx c = Split.current();
		Minecraft mc = Minecraft.getInstance();
		if (!c.onPad() || mc.gui.screen() instanceof net.minecraft.client.gui.screens.options.controls.KeyBindsScreen) return null;
		Options o = mc.options;
		Bind b = key == o.keyJump ? Bind.JUMP : key == o.keyShift ? Bind.SNEAK : key == o.keySprint ? Bind.SPRINT
			: key == o.keyAttack ? Bind.ATTACK : key == o.keyUse ? Bind.USE : key == o.keyInventory ? Bind.INVENTORY
			: key == o.keyDrop ? Bind.DROP : key == o.keySwapOffhand ? Bind.SWAP_HANDS : key == o.keyChat ? Bind.CHAT
			: key == o.keyTogglePerspective ? Bind.PERSPECTIVE : key == o.keyPickItem ? Bind.PICK_BLOCK
			: key == o.keyPlayerList ? Bind.PLAYER_LIST : null;
		if (b != null) return Gfx.button(c.profile().bind(b), Gfx.style(c));
		if (key == o.keyUp || key == o.keyDown || key == o.keyLeft || key == o.keyRight) return Gfx.button(Pad.L3, Gfx.style(c)); // the left stick
		return null;
	}

	/** Once per client tick, with c current. */
	static void tick(Ctx c) {
		Pad pad = c.pad;
		Minecraft mc = Minecraft.getInstance();
		Options o = mc.options;
		if (pad == null) { // unplugged: let go of everything so the player stops where they are
			c.radial = null;
			for (int i = 0; i < HELD.size(); i++) hold(c, i, HELD.get(i).apply(o), false);
			return;
		}
		c.hadPad = true;
		if (pad.active()) c.usingPad = true;
		Screen screen = mc.gui.screen();
		if (screen != null) {
			java.util.Arrays.fill(c.padHeld, false); // setScreen already released every KeyMapping
			c.fromMenu = true;
			c.radial = null;
			Menus.tick(c, pad, screen);
			return;
		}
		c.navScreen = null;
		c.keyboard = null;
		c.console = null;
		c.cursorOn = false;
		c.wasHoldingLeft = false;
		if (mc.player == null) {
			c.sneakToggled = false;
			c.sprintToggled = false;
			return;
		}
		Profile p = c.profile();
		if (c.radial != null) {
			for (int i = 0; i < HELD.size(); i++) if (i != 8) hold(c, i, HELD.get(i).apply(o), false); // keep sneaking if they were
			c.radial.tick(c, pad);
			return;
		}
		if (pad.pressed(p.bind(Bind.RADIAL))) {
			c.radial = new Radial(c);
			return;
		}

		int jump = p.bind(Bind.JUMP), attack = p.bind(Bind.ATTACK), use = p.bind(Bind.USE);
		// "Back to Game" is pressed with A: don't let that same press jump (or attack/use) on the way out.
		if (c.fromMenu && !pad.down(jump) && !pad.down(attack) && !pad.down(use)) c.fromMenu = false;
		boolean live = !c.fromMenu;
		boolean riding = mc.player.isPassenger();
		if (riding) c.sneakToggled = false; // sneak gets you out of a boat or off a horse; you shouldn't land crouching
		else if (!p.toggleSneak) c.sneakToggled = pad.down(p.bind(Bind.SNEAK)); // hold to sneak
		else if (pad.pressed(p.bind(Bind.SNEAK))) c.sneakToggled = !c.sneakToggled;
		hold(c, 0, o.keyJump, live && pad.down(jump));
		hold(c, 1, o.keyAttack, live && pad.down(attack));
		hold(c, 2, o.keyUse, live && pad.down(use));
		if (p.toggleSprint) {
			// Like vanilla's toggle sprint: one press and the sprint key stays held, so you sprint every time you
			// push forward, until it's pressed again.
			if (pad.pressed(p.bind(Bind.SPRINT))) c.sprintToggled = !c.sprintToggled;
			hold(c, 3, o.keySprint, c.sprintToggled);
		} else {
			hold(c, 3, o.keySprint, pad.down(p.bind(Bind.SPRINT)) || (mc.player.isSprinting() && pad.ly() < -0.5F));
		}
		hold(c, 4, o.keyUp, pad.ly() < -0.5F);
		hold(c, 5, o.keyDown, pad.ly() > 0.5F);
		hold(c, 6, o.keyLeft, pad.lx() < -0.5F);
		hold(c, 7, o.keyRight, pad.lx() > 0.5F);
		hold(c, 8, o.keyShift, riding ? live && pad.down(p.bind(Bind.SNEAK)) : c.sneakToggled);
		hold(c, 9, o.keyPlayerList, pad.down(p.bind(Bind.PLAYER_LIST)));
		if (pad.pressed(p.bind(Bind.DROP))) click(o.keyDrop);
		if (pad.pressed(p.bind(Bind.INVENTORY))) click(o.keyInventory);
		if (pad.pressed(p.bind(Bind.SWAP_HANDS))) click(o.keySwapOffhand);
		if (pad.pressed(p.bind(Bind.PERSPECTIVE))) click(o.keyTogglePerspective);
		if (pad.pressed(p.bind(Bind.PICK_BLOCK))) click(o.keyPickItem);
		if (pad.pressed(p.bind(Bind.CHAT))) click(o.keyChat);
		if (pad.pressed(p.bind(Bind.HOTBAR_LEFT))) scrollHotbar(mc, -1);
		if (pad.pressed(p.bind(Bind.HOTBAR_RIGHT))) scrollHotbar(mc, 1);
		if (pad.pressed(p.bind(Bind.PAUSE))) mc.pauseGame(false);

		if (p.rumble) {
			int hurt = mc.player.hurtTime;
			if (hurt > c.lastHurt) pad.rumble(0.8F, 0.6F, 250);
			c.lastHurt = hurt;
			if (mc.gameMode != null && mc.gameMode.isDestroying()) pad.rumble(0.05F, 0.2F, 70); // a light buzz while mining
			// Drawing a bow, crossbow or trident tightens in the use trigger, with a click when it's fully drawn.
			var anim = mc.player.getUseItem().getUseAnimation();
			if (mc.player.isUsingItem() && (anim == net.minecraft.world.item.ItemUseAnimation.BOW || anim == net.minecraft.world.item.ItemUseAnimation.CROSSBOW || anim == net.minecraft.world.item.ItemUseAnimation.TRIDENT)) {
				int drawn = mc.player.getTicksUsingItem();
				float pull = Math.min(drawn / 20F, 1F);
				boolean leftTrigger = p.bind(Bind.USE) == Pad.LT;
				pad.rumbleTriggers(leftTrigger ? 0.1F + 0.3F * pull : 0, leftTrigger ? 0 : 0.1F + 0.3F * pull, 80);
				if (drawn == 20) pad.rumble(0.15F, 0.35F, 60);
			}
		}
	}

	/** MultiPlayerGameMode.destroyBlock, with the breaking player current: a firm tap as the block gives, in the attack trigger too. */
	public static void blockBroken() {
		Ctx c = Split.current();
		Minecraft mc = Minecraft.getInstance();
		if (c.pad == null || !c.onPad() || !c.profile().rumble || mc.player == null || mc.player.getAbilities().instabuild) return;
		c.pad.rumble(0.2F, 0.45F, 90);
		boolean rightTrigger = c.profile().bind(Bind.ATTACK) == Pad.RT;
		c.pad.rumbleTriggers(rightTrigger ? 0 : 0.5F, rightTrigger ? 0.5F : 0, 120);
	}

	/** Every frame, with c current: camera and cursor need to be smooth, not 20 Hz. */
	static void frame(Ctx c, DeltaTracker delta) {
		Pad pad = c.pad;
		if (pad == null) return;
		Minecraft mc = Minecraft.getInstance();
		float ticks = delta.getRealtimeDeltaTicks();
		Screen screen = mc.gui.screen();
		if (screen != null) {
			if (c.keyboard != null) return;
			Menus.moveCursor(c, pad, screen, ticks);
			return;
		}
		if (c.radial != null) return; // the right stick is pointing at the wheel
		if (mc.player != null && (pad.rx() != 0 || pad.ry() != 0)) {
			Profile p = c.profile();
			float speed = LOOK_SPEED * p.sensitivity * ticks;
			mc.player.turn(curve(pad.rx()) * speed, curve(pad.ry()) * speed * (p.invertY ? -1 : 1));
		}
	}

	/** Press or release a binding, without fighting a keyboard that holds the same one. */
	private static void hold(Ctx c, int slot, KeyMapping key, boolean want) {
		if (want == c.padHeld[slot]) return;
		c.padHeld[slot] = want;
		key.setDown(want);
		if (want) click(key);
	}

	static void click(KeyMapping key) {
		KeyMappingAccessor k = (KeyMappingAccessor) key;
		k.ss$setClickCount(k.ss$clickCount() + 1);
	}

	private static void scrollHotbar(Minecraft mc, int dir) {
		Inventory inv = mc.player.getInventory();
		inv.setSelectedSlot(Math.floorMod(inv.getSelectedSlot() + dir, Inventory.getSelectionSize()));
	}

	/** Squared response: fine aim near the centre, full speed at the edge. */
	private static float curve(float v) {
		return v * Math.abs(v);
	}

	/** Analog walk speed for KeyboardInput: (left, forward), or null when the stick is centred. */
	static float[] move(Ctx c) {
		Pad pad = c.pad;
		if (pad == null || Minecraft.getInstance().gui.screen() != null || (pad.lx() == 0 && pad.ly() == 0)) return null;
		float left = -pad.lx(), forward = -pad.ly();
		float length = (float) Math.sqrt(left * left + forward * forward);
		return length > 1 ? new float[] {left / length, forward / length} : new float[] {left, forward}; // diagonals no faster than straight
	}
}

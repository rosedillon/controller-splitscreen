package dev.splitscreen;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.GpuFormat;
import dev.splitscreen.mixin.KeyMappingAccessor;
import dev.splitscreen.mixin.MinecraftAccessor;
import dev.splitscreen.mixin.WindowAccessor;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** Owns the local players and runs each one's tick, frame and packets in its own context. */
public final class Split {
	public static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
	public static final int MAX_PLAYERS = 4;
	static final Ctx P1 = new Ctx();
	private static final List<Ctx> EXTRAS = new ArrayList<>();
	private static final Ctx[] BUILT = new Ctx[MAX_PLAYERS];
	private static final Set<Connection> OURS = Collections.newSetFromMap(new WeakHashMap<>());
	private static Ctx current = P1;
	private static Ctx.@Nullable View view;
	private static KeyMapping @Nullable [] keys;
	private static @Nullable TextureTarget composite;
	private static final Set<Pad> KNOWN = new java.util.HashSet<>();
	private static int realW, realH;
	private static int[] laidOutGuiScales = {};
	private static long ticks;
	/** Player 1's render distance, for the server thread (see IntegratedServerMixin). */
	public static volatile int p1RenderDistance;

	public static boolean active() { return !EXTRAS.isEmpty(); }
	public static boolean inExtra() { return current != P1; }
	public static Ctx current() { return current; }
	public static Ctx.@Nullable View view() { return view; }
	static long ticks() { return ticks; }

	/** Any player's LocalPlayer, whichever context is current. */
	static @Nullable LocalPlayer playerOf(Ctx c) {
		if (c == current) return Minecraft.getInstance().player;
		return c == P1 ? current.storedPlayer() : c.storedPlayer(); // while an extra is current, it holds player 1's state
	}

	static KeyMapping[] keys() {
		if (keys == null) keys = KeyMappingAccessor.ss$all().values().toArray(KeyMapping[]::new);
		return keys;
	}

	static List<Ctx> all() {
		List<Ctx> all = new ArrayList<>(EXTRAS.size() + 1);
		all.add(P1);
		all.addAll(EXTRAS);
		return all;
	}

	/** run() for a value. */
	static <T> T call(Ctx c, java.util.function.Supplier<T> s) {
		List<T> out = new ArrayList<>(1);
		run(c, () -> out.add(s.get()));
		return out.getFirst();
	}

	/** Run r with c as the current player. Safe to nest in any order. */
	public static void run(Ctx c, Runnable r) {
		Ctx prev = current;
		if (c == prev) {
			r.run();
			return;
		}
		if (prev != P1) prev.swap(); // back to player 1's state first; P1 itself never swaps
		if (c != P1) c.swap();
		set(c);
		try {
			r.run();
		} finally {
			if (c != P1) c.swap();
			if (prev != P1) prev.swap();
			set(prev);
		}
	}

	/** run(), unless c has left since (deferred work like a screenshot finishing). */
	static void runIfPresent(Ctx c, Runnable r) {
		if (c == P1 || EXTRAS.contains(c)) run(c, r);
	}

	private static void set(Ctx c) {
		current = c;
		view = c != P1 ? c.view : active() ? P1.view : null;
	}

	// ---- packets ----

	/** Which context a connection belongs to. P1 for vanilla's own connection, null for one we already dropped. */
	public static @Nullable Ctx owner(@Nullable Connection connection) {
		if (connection == null || !OURS.contains(connection)) return P1;
		for (Ctx c : EXTRAS) if (c.connection == connection) return c;
		return null;
	}

	/** One of the players in this window, by UUID: any context's player, or a profile someone here is playing as. */
	public static boolean isLocalPlayer(java.util.UUID id) {
		if (!active()) return false;
		for (Ctx c : all()) {
			LocalPlayer p = playerOf(c);
			if (p != null && p.getUUID().equals(id)) return true;
			if (c.profile != null && c.profile.local() && c.profile.id().equals(id)) return true;
		}
		return false;
	}

	/** A connection one of the extra players made (not player 1's). */
	public static boolean isExtraConnection(@Nullable Connection connection) {
		return connection != null && OURS.contains(connection);
	}

	// ---- input ----

	public static float @Nullable [] analogMove() {
		return Controls.move(current);
	}

	/** The real mouse moved: player 1 is back on the mouse, so hide their controller cursor. */
	public static void mouseMoved() {
		if (!inExtra()) {
			P1.cursorOn = false;
			P1.usingPad = false;
		}
	}

	// ---- ticking ----

	/** Minecraft.tick HEAD: runs for P1 and again for each extra (nested). */
	public static void onTickStart() {
		if (!inExtra()) {
			ticks++;
			p1RenderDistance = Minecraft.getInstance().options.renderDistance().get();
			String p1 = p1Name();
			if (P1.profile == null || !P1.profile.key.equals(p1)) P1.profile = Profile.get(p1);
			assignPads(Pad.poll());
		}
		Controls.tick(current);
	}

	/** Minecraft.tick TAIL: tick every extra player inside its context. */
	public static void onTickEnd() {
		if (inExtra()) return;
		Minecraft mc = Minecraft.getInstance();
		for (Ctx c : List.copyOf(EXTRAS)) {
			run(c, () -> {
				mc.tick();
				if (!c.sentOptions && mc.player != null) {
					mc.options.broadcastOptions(); // this player's render distance, not player 1's from login
					c.sentOptions = true;
				}
			});
			boolean dropped = c.connection != null && !c.connection.isConnected();
			if (c.leaving || dropped) remove(c);
		}
		if (Debug.MODE != null) Debug.tick();
	}

	/**
	 * A pad belongs to nobody until it presses a button. Then, in order: it goes back to a player
	 * whose pad dropped out, Start in a world you host adds a new player, anything else goes to
	 * player 1 if they have no pad. So a keyboard player 1 can hand a pad straight to player 2.
	 */
	private static void assignPads(List<Pad> pads) {
		Minecraft mc = Minecraft.getInstance();
		// Controller play counts as activity, or the game drops to its 30 fps "away" limit after a minute.
		for (Pad pad : pads) if (pad.active()) mc.getFramerateLimitTracker().onInputReceived();
		for (Pad pad : pads) if (KNOWN.add(pad)) mc.gui.toastManager().addToast(new Gfx.PadToast(pad, true, ""));
		KNOWN.removeIf(pad -> {
			if (pad.connected()) return false;
			Ctx owner = ownerOf(pad);
			mc.gui.toastManager().addToast(new Gfx.PadToast(pad, false, owner != null ? " " + owner.name() : ""));
			return true;
		});
		for (Ctx c : all()) if (c.pad != null && !c.pad.connected()) c.pad = null;
		for (Pad pad : pads) {
			if (!pad.anyPressed() || all().stream().anyMatch(c -> c.pad == pad)) continue;
			Ctx orphan = EXTRAS.stream().filter(c -> c.pad == null).findFirst().orElse(null);
			if (orphan != null) {
				orphan.pad = pad;
			} else if (pad.pressed(Pad.START) && Minecraft.getInstance().level != null) {
				join(pad);
			} else if (P1.pad == null) {
				P1.pad = pad;
			}
		}
	}

	static List<Pad> pads() {
		return List.copyOf(KNOWN);
	}

	static @Nullable Ctx ownerOf(Pad pad) {
		for (Ctx c : all()) if (c.pad == pad) return c;
		return null;
	}

	/** Give a player a controller. If someone else had it, they get this player's old one. */
	static void assign(Ctx c, Pad pad) {
		Ctx owner = ownerOf(pad);
		if (owner == c) return;
		if (owner != null) {
			owner.pad = c.pad;
			owner.cursorOn = false;
		}
		c.pad = pad;
		c.cursorOn = false;
		if (c.profile().rumble) pad.rumble(0.4F, 0.4F, 200);
	}

	/** A plugged-in controller nobody is using. */
	static @Nullable Pad spare() {
		for (Pad pad : KNOWN) if (pad.connected() && ownerOf(pad) == null) return pad;
		return null;
	}

	/** A plugged-in controller nobody is using, while there's room to join the world player 1 is hosting. */
	static @Nullable Pad joinablePad() {
		Minecraft mc = Minecraft.getInstance();
		if (current != P1 || mc.level == null || mc.getSingleplayerServer() == null || EXTRAS.size() + 1 >= MAX_PLAYERS) return null;
		for (Pad pad : KNOWN) if (pad.connected() && ownerOf(pad) == null) return pad;
		return null;
	}

	// ---- joining and leaving ----

	static void debugJoin(@Nullable String profile) {
		Ctx c = join(null);
		if (c != null && profile != null) connect(c, Profile.create(profile));
	}

	static Ctx[] debugBuilt() {
		return BUILT;
	}

	static @Nullable Ctx debugPlayer(int index) {
		return index < EXTRAS.size() ? EXTRAS.get(index) : null;
	}

	static String debugDescribe() {
		StringBuilder b = new StringBuilder();
		for (Ctx c : EXTRAS) run(c, () -> b.append(c.name()).append(" level=").append(Minecraft.getInstance().level != null)
			.append(" player=").append(Minecraft.getInstance().player).append(' '));
		return b.toString();
	}

	/** A new player gets a view straight away, showing the profile picker; they connect once they pick. */
	private static @Nullable Ctx join(@Nullable Pad pad) {
		Minecraft mc = Minecraft.getInstance();
		IntegratedServer server = mc.getSingleplayerServer();
		if (mc.level == null || server == null) {
			// ponytail: local worlds only. Joining remote servers needs a signed-in account per player (accounts milestone).
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Splitscreen: open a singleplayer world first (remote servers need player 2's own account, coming next)."));
			return null;
		}
		if (EXTRAS.size() + 1 >= MAX_PLAYERS) return null;

		int slot = 1;
		while (slotTaken(slot)) slot++;
		Ctx c = BUILT[slot] != null ? BUILT[slot] : (BUILT[slot] = new Ctx(slot));
		c.reset();
		c.pad = pad;
		EXTRAS.add(c);
		layout();
		run(c, () -> mc.gui.setScreen(new ProfileScreen(
			null, Component.literal("Player " + (c.slot + 1) + ": who's playing?"), c.slot, null, Split::nameFree,
			name -> connect(c, Profile.get(name)), () -> c.leaving = true
		)));
		LOG.info("player {} joined splitscreen on controller {}", slot + 1, pad == null ? "none" : pad.name);
		return c;
	}

	/** Profile names nobody here is playing as (player 1's is their account), so the server won't see the same player twice. */
	static boolean nameFree(String name) {
		for (Ctx c : all()) if (c.profile != null && (c.profile.name.equalsIgnoreCase(name) || name.equalsIgnoreCase(c.profile.inWorldAs))) return false;
		return true;
	}

	/** Connect a new player to player 1's world as the profile they picked, once their skin is looked up (see Skins). */
	static void connect(Ctx c, Profile profile) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getSingleplayerServer() == null || !EXTRAS.contains(c) || c.connection != null || c.profile != null) return;
		c.profile = profile; // claims the name while the lookup runs
		Settings.set("lastProfile." + c.slot, profile.name); // the picker starts on them in this seat next time
		Settings.save();
		run(c, () -> mc.gui.setScreen(new GenericMessageScreen(Component.literal("Looking up " + profile.name + "'s skin..."))));
		Skins.prepare(profile).thenRunAsync(() -> {
			if (EXTRAS.contains(c) && c.profile == profile) connectNow(c, profile); // unless they left meanwhile
		}, mc);
	}

	private static void connectNow(Ctx c, Profile profile) {
		Minecraft mc = Minecraft.getInstance();
		IntegratedServer server = mc.getSingleplayerServer();
		if (server == null || c.connection != null) return;
		SocketAddress address = server.getConnection().startMemoryChannel();
		Connection connection = Connection.connectToLocalServer(address);
		OURS.add(connection);
		c.connection = connection;
		profile.inWorldAs = profile.name;
		run(c, () -> {
			((MinecraftAccessor) mc).ss$setUser(new net.minecraft.client.User(profile.name, profile.id(), "", java.util.Optional.empty(), java.util.Optional.empty()));
			ViewOptions.load(profile);
			// Like vanilla's ConnectScreen: keeps in-game logic (keybinds) off until the player exists.
			mc.gui.setScreen(new GenericMessageScreen(Component.translatable("connect.connecting")));
			((MinecraftAccessor) mc).ss$setPendingConnection(connection);
			connection.initiateServerboundPlayConnection(
				address.toString(), 0, new ClientHandshakePacketListenerImpl(connection, mc, null, null, false, null, s -> {}, new LevelLoadTracker(), null)
			);
			connection.send(new ServerboundHelloPacket(mc.getUser().getName(), mc.getUser().getProfileId()));
		});
		LOG.info("player {} is playing as {}", c.slot + 1, profile.name);
	}

	private static boolean slotTaken(int slot) {
		return EXTRAS.stream().anyMatch(c -> c.slot == slot);
	}

	private static void remove(Ctx c) {
		run(c, () -> {
			if (c.profile != null) ViewOptions.store(c.profile);
			c.clearLevel();
		});
		if (c.profile != null) c.profile.inWorldAs = null;
		if (c.connection != null && c.connection.isConnected()) c.connection.disconnect(Component.translatable("multiplayer.disconnect.generic"));
		Audio.stopAll(c);
		c.connection = null;
		c.pad = null;
		c.profile = null;
		EXTRAS.remove(c);
		layout();
		LOG.info("{} left splitscreen", c.name());
	}

	/** Player 1 is leaving the world: everyone goes with them. */
	public static void removeAll() {
		for (Ctx c : List.copyOf(EXTRAS)) remove(c);
	}

	// ---- layout ----

	private static void layout() {
		Minecraft mc = Minecraft.getInstance();
		WindowAccessor w = (WindowAccessor) (Object) mc.getWindow();
		realW = w.ss$framebufferWidth();
		realH = w.ss$framebufferHeight();
		laidOutGuiScales = guiScales();
		List<Ctx> all = all();
		int[][] rects = Layout.rects(all.size(), realW, realH, Settings.vertical());
		int turn = Settings.viewRotation();
		for (int i = 0; i < all.size(); i++) {
			int[] r = rects[(i + turn) % all.size()]; // "Swap" in the pause menu turns who sits where
			int x = r[0], y = r[1], vw = r[2], vh = r[3];
			int screenW = Math.max(1, vw * w.ss$screenWidth() / Math.max(1, realW));
			int screenH = Math.max(1, vh * w.ss$screenHeight() / Math.max(1, realH));
			int scale = guiScale(vw, vh, laidOutGuiScales[i]);
			all.get(i).view = new Ctx.View(x, y, vw, vh, screenW, screenH, scale, ceilDiv(vw, scale), ceilDiv(vh, scale));
		}
		set(current);
		// Screens laid out for the old size need re-laying out for the new one.
		for (Ctx c : all) run(c, () -> {
			if (mc.gui.screen() != null) mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			c.cursorX = Math.min(c.cursorX, mc.getWindow().getGuiScaledWidth());
			c.cursorY = Math.min(c.cursorY, mc.getWindow().getGuiScaledHeight());
		});
	}

	/**
	 * The title screen's Continue: the world played last, straight from the title screen, placed above Singleplayer
	 * and picked first. Null when there's no last world, or it's gone.
	 */
	public static net.minecraft.client.gui.components.@Nullable Button continueButton(net.minecraft.client.gui.screens.Screen title) {
		Minecraft mc = Minecraft.getInstance();
		String world = Settings.get("lastWorld", "");
		if (world.isEmpty() || !mc.getLevelSource().levelExists(world)) return null;
		for (var child : title.children()) {
			if (child instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("menu.singleplayer")) {
				return net.minecraft.client.gui.components.Button.builder(Component.literal("Continue: " + world), b -> mc.createWorldOpenFlows().openWorld(world, () -> mc.gui.setScreen(title)))
					.bounds(w.getX(), w.getY() - 24, w.getWidth(), 20).build();
			}
		}
		return null;
	}

	/** A world being opened or made (Minecraft.doWorldLoad): it's the one Continue opens next time. */
	public static void opening(String world) {
		Settings.set("lastWorld", world);
		Settings.save();
	}

	public static net.minecraft.client.gui.components.Button controllersButton(net.minecraft.client.gui.screens.Screen parent, int x, int y) {
		return net.minecraft.client.gui.components.Button.builder(Component.literal("Controllers..."), b -> Minecraft.getInstance().gui.setScreen(new ControllersScreen(parent)))
			.bounds(x, y, 150, 20).build();
	}

	/** Gui.extractRenderState tail, for the current player. */
	public static void drawOverlay(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.screens.@Nullable Screen screen) {
		Ctx c = current;
		var window = Minecraft.getInstance().getWindow();
		if (screen == null) {
			if (Minecraft.getInstance().player != null) Gfx.hud(g, c);
			if (c.radial != null) c.radial.draw(g, c, window.getGuiScaledWidth(), window.getGuiScaledHeight());
		} else if (c.keyboard != null) {
			c.keyboard.draw(g, c, screen);
		} else if (c.console != null && screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> inventory) {
			c.console.draw(g, inventory);
		} else if (c.cursorOn) {
			Gfx.cursor(g, screen, (int) c.cursorX, (int) c.cursorY);
			if (screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> inventory) Gfx.inventoryHints(g, c, inventory);
		}
		if (c != P1 && c.hadPad && c.pad == null) Gfx.reconnect(g, c, window.getGuiScaledWidth(), window.getGuiScaledHeight());
	}

	/** Each player's own GUI scale setting, in all() order. */
	private static int[] guiScales() {
		List<Ctx> all = all();
		int[] scales = new int[all.size()];
		for (int i = 0; i < scales.length; i++) scales[i] = (Integer) viewOption(all.get(i), ViewOptions.GUI_SCALE);
		return scales;
	}

	/** One of a player's own view options, whichever context is current. */
	private static Object viewOption(Ctx c, int i) {
		if (c == current) return ViewOptions.current(i);
		Ctx holder = c == P1 ? current : c; // while an extra is current, it holds player 1's values
		return holder.viewOptions != null ? holder.viewOptions[i] : ViewOptions.current()[i];
	}

	/** Options.save. options.txt is player 1's: an extra player's view options go to their profile. */
	public static void saveOptions(Runnable save) {
		if (!inExtra()) {
			save.run();
			return;
		}
		if (current.profile != null) ViewOptions.store(current.profile);
		run(P1, save);
		Minecraft.getInstance().options.broadcastOptions(); // save() only told the server player 1's; this sends this player's render distance
	}

	public static net.minecraft.client.gui.components.Button settingsButton(net.minecraft.client.gui.screens.Screen parent, int x, int y) {
		return net.minecraft.client.gui.components.Button.builder(Component.literal("My controller settings..."), b -> Minecraft.getInstance().gui.setScreen(new PlayerSettingsScreen(parent, current)))
			.bounds(x, y, 150, 20).build();
	}

	/**
	 * GUI pixels to raise the bottom of the current player's HUD by. Only views along the bottom edge of
	 * the window: in top / bottom splitscreen, the top player's hotbar is mid-screen, away from the TV's edge.
	 */
	public static int hudLift() {
		int percent = Settings.hudLiftPercent();
		if (percent == 0) return 0;
		var window = Minecraft.getInstance().getWindow();
		if (view != null && view.y() + view.h() < realH) return 0;
		int windowH = view != null ? realH : window.getHeight(); // the whole TV's height, in real pixels
		int scale = view != null ? view.guiScale() : window.getGuiScale();
		return Math.round(windowH * percent / 100F / Math.max(1, scale));
	}

	public static Component hudLiftLabel() {
		return Component.literal("HUD height: " + (Settings.hudLiftPercent() == 0 ? "Normal" : "+" + Settings.hudLiftPercent() + "%"));
	}

	public static void cycleHudLift() {
		Settings.cycleHudLift();
	}

	public static Component swapLabel() {
		int n = EXTRAS.size() + 1;
		return Component.literal(n != 2 ? "Rotate views" : Settings.vertical() ? "Swap left / right" : "Swap top / bottom");
	}

	/** runTick, as player 1: pause the game if player 1 would, or (with "Pause everyone") if anyone has their pause menu open. */
	public static boolean pausing(boolean player1) {
		if (!active()) return player1;
		if (!Settings.pauseEveryone()) return false; // one player's pause menu mustn't freeze the others
		if (player1) return true;
		for (Ctx c : EXTRAS) if (c.storedGui().isPausing()) return true;
		return false;
	}

	/** A world is opening as player 1's account, or as the local profile they're playing as (with its own UUID). */
	public static com.mojang.authlib.GameProfile hostProfile(com.mojang.authlib.GameProfile account) {
		String local = p1Local();
		Profile p = local != null ? Profile.get(local) : null;
		hostingAs = p != null ? p.name : null;
		hostingId = p != null ? p.id() : null;
		if (p != null) p.inWorldAs = p.name;
		Skins.prepare(Profile.get(p1Name())); // player 1's skin choice applies to this world
		return p != null ? new com.mojang.authlib.GameProfile(p.id(), p.name) : account;
	}

	/** The pause menu's way in to every splitscreen option. */
	public static net.minecraft.client.gui.components.Button menuButton(net.minecraft.client.gui.screens.Screen parent) {
		return net.minecraft.client.gui.components.Button.builder(Component.literal("Splitscreen..."),
			b -> Minecraft.getInstance().gui.setScreen(new SplitscreenScreen(parent))).width(204).build();
	}

	/** Pause menu button: move every player's view along one place. */
	public static void swapViews() {
		run(P1, Settings::rotateViews);
	}

	// ---- who player 1 is ----

	/**
	 * Who player 1 plays as in worlds this game hosts: one of the local profiles (someone else in the house
	 * playing on their own), or null for the signed-in account. Servers always get the account, since they
	 * check it with Mojang. Set on the title screen.
	 */
	public static @Nullable String p1Local() {
		String name = Settings.get("player1", "");
		return name.isEmpty() ? null : name;
	}

	/** The name player 1 shows: their local profile's, or the account's. */
	static String p1Display() {
		String local = p1Local();
		return local != null ? Profile.get(local).name : Minecraft.getInstance().getUser().getName();
	}

	/** Player 1's profile key right now. Call as player 1. */
	static String p1Name() {
		String local = p1Local();
		return local != null ? local : Minecraft.getInstance().getUser().getName();
	}

	static void setP1Local(@Nullable String name) {
		Settings.set("player1", name != null ? name : "");
		Settings.save();
		if (name != null) Skins.prepare(Profile.get(name)); // ready by the time a world opens
	}

	/** The world being hosted was opened as this local profile, or null. Read on the server thread. */
	public static volatile @Nullable String hostingAs;
	/** That profile's UUID, from its key: the same after a rename, so it keeps its inventory. */
	public static volatile java.util.@Nullable UUID hostingId;

	/** Title screen button: who's playing as player 1. */
	public static net.minecraft.client.gui.components.Button whoButton(net.minecraft.client.gui.screens.Screen parent, int x, int y) {
		Minecraft mc = Minecraft.getInstance();
		String account = mc.getUser().getName();
		Skins.prepare(Profile.get(p1Name()));
		return net.minecraft.client.gui.components.Button.builder(Component.literal("Playing as: " + p1Display()), b -> mc.gui.setScreen(new ProfileScreen(
			parent, Component.literal("Player 1: who's playing?"), 0, account, name -> true,
			name -> {
				setP1Local(name);
				mc.gui.setScreen(parent);
			},
			() -> mc.gui.setScreen(parent)
		))).bounds(x, y, 150, 20).build();
	}

	public static Component layoutLabel() {
		return Component.literal("Layout: " + (Settings.vertical() ? "Side by Side" : "Top / Bottom"));
	}

	/** Pause menu button. Can be pressed from inside an extra player's context, so relayout from player 1's. */
	public static void toggleLayout() {
		run(P1, Settings::toggleVertical);
	}

	/** Called when the layout setting changes. */
	public static void relayout() {
		if (active()) layout();
	}

	/**
	 * Window.calculateScale's rule applied to a viewport, but with 200 instead of 240 as the minimum
	 * height: half of a 1080p-ish screen is just under 480, and vanilla's rule would drop the GUI to
	 * a tiny 1x. Inventories, chests and the pause menu all fit in 200.
	 */
	private static int guiScale(int w, int h, int max) {
		Minecraft mc = Minecraft.getInstance();
		int scale = 1;
		while (scale != max && scale < w && scale < h && w / (scale + 1) >= 320 && h / (scale + 1) >= 200) scale++;
		if (mc.isEnforceUnicode() && scale % 2 != 0) scale++;
		return scale;
	}

	private static int ceilDiv(int a, int b) {
		return (a + b - 1) / b;
	}

	// ---- rendering (wrapped around Minecraft.renderFrame) ----

	public static void updateCamera(Operation<Void> original, GameRenderer renderer, DeltaTracker delta) {
		Controls.frame(P1, delta);
		original.call(renderer, delta);
	}

	public static void extractAll(Operation<Void> original, GameRenderer renderer, DeltaTracker delta, boolean advance) {
		if (active()) {
			WindowAccessor w = (WindowAccessor) (Object) Minecraft.getInstance().getWindow();
			boolean resized = w.ss$framebufferWidth() != realW || w.ss$framebufferHeight() != realH;
			if (resized || !java.util.Arrays.equals(guiScales(), laidOutGuiScales)) layout();
		}
		original.call(renderer, delta, advance);
		Minecraft mc = Minecraft.getInstance();
		for (Ctx c : EXTRAS) run(c, () -> {
			Controls.frame(c, delta);
			if (advance && mc.level != null && mc.isGameLoadFinished()) mc.level.update();
			mc.gameRenderer.update(delta);
			((MinecraftAccessor) mc).ss$pick(delta.getGameTimeDeltaPartialTick(false));
			original.call(mc.gameRenderer, delta, advance);
		});
	}

	public static void renderAll(Operation<Void> original, GameRenderer renderer) {
		original.call(renderer);
		if (!active()) return;
		Minecraft mc = Minecraft.getInstance();
		for (Ctx c : EXTRAS) {
			// Each player's frame goes to the GPU as its own submit. Shared ring buffers (the menu blur's,
			// for one) hold three frames' worth; four players blurring in a single submit would wrap
			// around and wait on themselves.
			RenderSystem.getDevice().createCommandEncoder().submit();
			run(c, () -> original.call(mc.gameRenderer));
		}

		if (composite == null || composite.width != realW || composite.height != realH) {
			if (composite != null) composite.destroyBuffers();
			composite = new TextureTarget("splitscreen", realW, realH, GpuFormat.RGBA8_UNORM, null);
		}
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.clearColorTexture(composite.getColorTexture(), new Vector4f(0, 0, 0, 1));
		for (Ctx c : all()) {
			RenderTarget src = c == P1 ? mc.gameRenderer.mainRenderTarget() : c.storedRenderer().mainRenderTarget();
			Ctx.View v = c.view;
			int w = Math.min(v.w(), src.width), h = Math.min(v.h(), src.height);
			// Texture row 0 is the bottom of the window on both GL and Vulkan, views measure from the top.
			encoder.copyTextureToTexture(src.getColorTexture(), composite.getColorTexture(), 0, v.x(), realH - v.y() - h, 0, 0, w, h);
		}
	}

	/** MinecraftMixin, once a frame has gone to the window: the trailer records it (Film). */
	public static void presented() {
		if (Film.ON) Film.frame();
	}

	/** What to present to the window this frame. */
	public static @Nullable RenderTarget presentTarget() {
		return active() ? composite : null;
	}
}

package dev.splitscreen;

import dev.splitscreen.mixin.CloudRendererInvoker;
import dev.splitscreen.mixin.HudAccessor;
import dev.splitscreen.mixin.KeyMappingAccessor;
import dev.splitscreen.mixin.MinecraftAccessor;
import dev.splitscreen.mixin.ParticleEngineAccessor;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * Everything in Minecraft that belongs to one player. The game assumes a single player, so an extra
 * player runs by swapping its values into the Minecraft singleton, doing the work, and swapping back.
 * swap() is its own inverse: the first call enters, the second leaves.
 */
public final class Ctx {
	/** Viewport in real window pixels, plus what the Window getters report while this player is current. */
	public record View(int x, int y, int w, int h, int screenW, int screenH, int guiScale, int guiW, int guiH) {}

	public final int slot;
	/** Null until an extra player picks one; player 1's comes from their account. */
	@Nullable Profile profile;
	public @Nullable Pad pad;
	public View view;
	public @Nullable Connection connection;
	public boolean leaving;
	/** Login sends the client settings off the render thread, as whoever is current: player 1. Resent once in game. */
	boolean sentOptions;

	// controller state
	public double cursorX, cursorY;
	public boolean cursorOn, sneakToggled, sprintToggled, wasHoldingLeft;
	/** A screen is waiting for a button press, so menu controls (B = back) stay out of the way. */
	boolean capturing;
	int lastHurt;
	/** Has had a controller, so losing it means "reconnect" rather than "never had one". */
	boolean hadPad;
	/** Player 1 last touched their controller rather than the mouse. */
	boolean usingPad;
	// menus
	@Nullable Screen navScreen;
	int navDir = -2, navHold;
	/** The stick was pushing the menu pointer last frame: when it lets go, the pointer settles onto a slot. */
	boolean pointerMoving;
	@Nullable Keyboard keyboard;
	@Nullable Radial radial;
	/** A console-style screen (crafting, stonecutter, loom, trading), while it's standing in for the window. */
	@Nullable Station console;

	public boolean inConsole() {
		return this.console != null;
	}
	/** Open the next inventory straight into crafting (the quick wheel's Crafting). */
	boolean craftNext;
	/** The quick wheel's Coordinates: position, facing and biome in the corner of this player's view. */
	boolean coords;
	/** Game tick the paper doll shows until (see Gfx.paperDoll). */
	long dollUntil;
	/** The quick wheel's last pick, where it opens next time. */
	int lastRadial;
	/** Per-player view options (extra players only; see ViewOptions). Swapped like everything below. */
	Object @Nullable [] viewOptions;
	boolean fromMenu; // buttons held while leaving a menu stay ignored until released
	/** Ticks the right stick has been scrolling, and the left stick tilted (for Legacy4J's light-tilt slot hop). */
	int scrollHold, tilt;
	final boolean[] padHeld = new boolean[16];

	// swapped with Minecraft
	private @Nullable ClientLevel level;
	private @Nullable LocalPlayer player;
	private @Nullable MultiPlayerGameMode gameMode;
	private @Nullable HitResult hitResult;
	private @Nullable Entity crosshairPickEntity;
	private int missTime, rightClickDelay;
	private @Nullable Connection pendingConnection;
	private Gui gui;
	private GameRenderer gameRenderer;
	private LevelRenderer levelRenderer;
	private LevelExtractor levelExtractor;
	private ParticleEngine particleEngine;
	private User user;
	/** First person, behind or in front: F5 / the Camera button only changes the player who pressed it. */
	private net.minecraft.client.CameraType cameraType = net.minecraft.client.CameraType.FIRST_PERSON;
	private boolean[] keyDown = new boolean[0];
	private int[] keyClicks = new int[0];

	/** Player 1: owns whatever is in Minecraft already, nothing stored here. */
	Ctx() {
		this.slot = 0;
	}

	/** Extra local player with its own renderer stack. Built once per slot and reused. */
	Ctx(int slot) {
		this.slot = slot;
		Minecraft mc = Minecraft.getInstance();
		this.user = user("Player" + (slot + 1)); // replaced by the profile's name on connecting
		this.gameRenderer = new GameRenderer(mc, new FirstPersonHandsAndItemsRenderer(mc), mc.getModelManager(), mc.getItemModelResolver());
		this.levelRenderer = new LevelRenderer(
			mc.getEntityRenderDispatcher(), mc.getBlockEntityRenderDispatcher(), mc.getModelManager(), mc.getTextureManager(),
			mc.getAtlasManager(), mc.getShaderManager(), this.gameRenderer, mc.getWindow().getWidth(), mc.getWindow().getHeight()
		);
		CloudRendererInvoker clouds = (CloudRendererInvoker) this.levelRenderer.cloudRenderer();
		clouds.ss$apply(clouds.ss$prepare(mc.getResourceManager(), InactiveProfiler.INSTANCE), mc.getResourceManager(), InactiveProfiler.INSTANCE);
		this.levelExtractor = new LevelExtractor(mc, this.gameRenderer.gameRenderState().levelRenderState, this.levelRenderer);
		this.particleEngine = new ParticleEngine(null, ((ParticleEngineAccessor) mc.particleEngine).ss$resources());
		Hud hud = new Hud(mc);
		((HudAccessor) hud).ss$setWaypointStyles(((HudAccessor) mc.gui.hud).ss$waypointStyles());
		this.gui = new Gui(mc, hud, this.gameRenderer.gameRenderState().guiRenderState);
	}

	/** Fresh input state for a slot being reused by a new player. */
	void reset() {
		this.leaving = false;
		this.sentOptions = false;
		this.cursorOn = false;
		this.sneakToggled = false;
		this.sprintToggled = false;
		this.wasHoldingLeft = false;
		this.fromMenu = false;
		this.scrollHold = 0;
		this.tilt = 0;
		this.capturing = false;
		this.coords = false;
		this.lastHurt = 0;
		this.hadPad = false;
		this.console = null;
		this.craftNext = false;
		this.pointerMoving = false;
		this.lastRadial = 0;
		this.dollUntil = 0;
		this.navScreen = null;
		this.navDir = -2;
		this.navHold = 0;
		this.keyboard = null;
		this.radial = null;
		this.cameraType = net.minecraft.client.CameraType.FIRST_PERSON;
		this.viewOptions = ViewOptions.current(); // player 1's until this player's profile loads its own
		this.viewOptions[ViewOptions.RENDER_DISTANCE] = Math.min((Integer) this.viewOptions[ViewOptions.RENDER_DISTANCE], ViewOptions.EXTRA_RENDER_DISTANCE);
		java.util.Arrays.fill(this.padHeld, false);
		java.util.Arrays.fill(this.keyDown, false);
		java.util.Arrays.fill(this.keyClicks, 0);
	}

	/** The player held in this context's fields: its own while not current, or player 1's while it is. */
	@Nullable LocalPlayer storedPlayer() {
		return this.player;
	}

	/** This player's GUI while it is not current (extra players only). */
	Gui storedGui() {
		return this.gui;
	}

	/** This player's renderer while it is not current (extra players only). */
	GameRenderer storedRenderer() {
		return this.gameRenderer;
	}

	/** Playing on a controller right now, so hints show its buttons. Extra players always are. */
	boolean onPad() {
		return this.pad != null && (this != Split.P1 || this.usingPad);
	}

	public Profile profile() {
		return this.profile != null ? this.profile : Profile.DEFAULT;
	}

	public String name() {
		return this.profile != null ? this.profile.name : "player " + (this.slot + 1);
	}

	/** An offline account. Local players connect over memory, which skips authentication. */
	static User user(String name) {
		return new User(name, UUIDUtil.createOfflinePlayerUUID(name), "", Optional.empty(), Optional.empty());
	}

	void swap() {
		Minecraft mc = Minecraft.getInstance();
		MinecraftAccessor acc = (MinecraftAccessor) mc;

		ClientLevel level = mc.level; mc.level = this.level; this.level = level;
		LocalPlayer player = mc.player; mc.player = this.player; this.player = player;
		MultiPlayerGameMode gameMode = mc.gameMode; mc.gameMode = this.gameMode; this.gameMode = gameMode;
		HitResult hit = mc.hitResult; mc.hitResult = this.hitResult; this.hitResult = hit;
		Entity pick = mc.crosshairPickEntity; mc.crosshairPickEntity = this.crosshairPickEntity; this.crosshairPickEntity = pick;
		int miss = acc.ss$missTime(); acc.ss$setMissTime(this.missTime); this.missTime = miss;
		int delay = acc.ss$rightClickDelay(); acc.ss$setRightClickDelay(this.rightClickDelay); this.rightClickDelay = delay;
		Connection pending = acc.ss$pendingConnection(); acc.ss$setPendingConnection(this.pendingConnection); this.pendingConnection = pending;
		Gui gui = mc.gui; acc.ss$setGui(this.gui); this.gui = gui;
		GameRenderer gr = mc.gameRenderer; acc.ss$setGameRenderer(this.gameRenderer); this.gameRenderer = gr;
		LevelRenderer lr = mc.levelRenderer; acc.ss$setLevelRenderer(this.levelRenderer); this.levelRenderer = lr;
		LevelExtractor le = mc.levelExtractor; acc.ss$setLevelExtractor(this.levelExtractor); this.levelExtractor = le;
		ParticleEngine pe = mc.particleEngine; acc.ss$setParticleEngine(this.particleEngine); this.particleEngine = pe;
		User user = mc.getUser(); acc.ss$setUser(this.user); this.user = user;
		net.minecraft.client.CameraType camera = mc.options.getCameraType(); mc.options.setCameraType(this.cameraType); this.cameraType = camera;
		if (this.viewOptions != null) ViewOptions.swap(this.viewOptions);

		// Key state: each player has its own idea of which bindings are held or were clicked.
		KeyMapping[] keys = Split.keys();
		if (this.keyDown.length != keys.length) {
			this.keyDown = new boolean[keys.length];
			this.keyClicks = new int[keys.length];
		}
		for (int i = 0; i < keys.length; i++) {
			KeyMappingAccessor k = (KeyMappingAccessor) keys[i];
			boolean down = keys[i].isDown(); keys[i].setDown(this.keyDown[i]); this.keyDown[i] = down;
			int clicks = k.ss$clickCount(); k.ss$setClickCount(this.keyClicks[i]); this.keyClicks[i] = clicks;
		}
	}

	/** Detach this extra player from its world. Call while this context is current. */
	void clearLevel() {
		Minecraft mc = Minecraft.getInstance();
		if (Debug.MODE != null && mc.level != null) Debug.GONE.add(new java.lang.ref.WeakReference<>(mc.level));
		mc.gui.setScreen(new GenericMessageScreen(Component.empty()));
		if (mc.level != null) mc.gui.hud.onDisconnected(); // as vanilla does; the HUD keeps bits of the world otherwise
		((HudAccessor) mc.gui.hud).ss$setOverlayMessageTime(0); // onDisconnected keeps the action bar; the slot's next player would see it
		mc.gameRenderer.resetData();
		mc.hitResult = null;
		mc.crosshairPickEntity = null;
		mc.gameMode = null;
		mc.level = null;
		((MinecraftAccessor) mc).ss$updateLevelInEngines(null, false);
		mc.player = null;
	}
}

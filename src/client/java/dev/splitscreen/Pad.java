package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLHints;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLJoystick;
import org.lwjgl.sdl.SDLStdinc;

/** One SDL gamepad. Button/axis layout follows Controllable's SDL3Controller (MIT, MrCrayfish). */
public final class Pad {
	public static final int A = SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH, B = SDLGamepad.SDL_GAMEPAD_BUTTON_EAST,
		X = SDLGamepad.SDL_GAMEPAD_BUTTON_WEST, Y = SDLGamepad.SDL_GAMEPAD_BUTTON_NORTH,
		BACK = SDLGamepad.SDL_GAMEPAD_BUTTON_BACK, START = SDLGamepad.SDL_GAMEPAD_BUTTON_START,
		L3 = SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_STICK, R3 = SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_STICK,
		LB = SDLGamepad.SDL_GAMEPAD_BUTTON_LEFT_SHOULDER, RB = SDLGamepad.SDL_GAMEPAD_BUTTON_RIGHT_SHOULDER,
		UP = SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_UP, DOWN = SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_DOWN,
		LEFT = SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_LEFT, RIGHT = SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_RIGHT,
		// Triggers are axes in SDL; give them fake button slots so edge detection treats them the same.
		LT = SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT, RT = SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT + 1;
	private static final int SLOTS = SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT + 2;
	public static final float DEADZONE = 0.2F;

	private static final List<Pad> PADS = new ArrayList<>();
	private static boolean ready, tried;

	public final int id;
	public final String name;
	private final long handle;
	private final int type;
	private final boolean[] now = new boolean[SLOTS], last = new boolean[SLOTS];
	// A virtual pad (handle 0) for the automated test: its buttons and sticks are set by hand.
	private final boolean[] held = new boolean[SLOTS];
	private final float[] axes = new float[SDLGamepad.SDL_GAMEPAD_AXIS_COUNT];

	private Pad(int id, long handle) {
		this(id, handle, null);
	}

	private Pad(int id, long handle, @org.jspecify.annotations.Nullable String fixedName) {
		this.id = id;
		this.handle = handle;
		String name = fixedName != null ? fixedName : handle != 0 ? SDLGamepad.SDL_GetGamepadName(handle) : null;
		this.name = name != null ? name : handle != 0 ? "Controller" : "Test controller";
		this.type = handle != 0 ? SDLGamepad.SDL_GetGamepadType(handle) : SDLGamepad.SDL_GAMEPAD_TYPE_XBOXONE;
	}

	static Pad virtual(int id) {
		return virtual(id, null);
	}

	static Pad virtual(int id, @org.jspecify.annotations.Nullable String name) {
		Pad pad = new Pad(id, 0, name);
		PADS.add(pad);
		return pad;
	}

	void set(int button, boolean down) {
		this.held[button] = down;
	}

	void setAxis(int axis, float value) {
		this.axes[axis] = value;
	}

	void unplug() {
		PADS.remove(this);
	}

	/** This controller's row in Controllable's buttons.png. */
	public int iconStyle() {
		if (type == SDLGamepad.SDL_GAMEPAD_TYPE_PS5) return 1;
		if (type == SDLGamepad.SDL_GAMEPAD_TYPE_PS4) return 2;
		if (type == SDLGamepad.SDL_GAMEPAD_TYPE_PS3) return 3;
		if (type == SDLGamepad.SDL_GAMEPAD_TYPE_XBOXONE) return 4;
		if (type == SDLGamepad.SDL_GAMEPAD_TYPE_XBOX360) return 5;
		if (type == SDLGamepad.SDL_GAMEPAD_TYPE_NINTENDO_SWITCH_PRO) return 7;
		if (type >= SDLGamepad.SDL_GAMEPAD_TYPE_NINTENDO_SWITCH_JOYCON_LEFT && type <= SDLGamepad.SDL_GAMEPAD_TYPE_NINTENDO_SWITCH_JOYCON_PAIR) return 6;
		if (type == SDLGamepad.SDL_GAMEPAD_TYPE_GAMECUBE) return 8;
		return 4; // Xbox layout: what most PC controllers (8BitDo included) copy
	}

	/** Strength 0..1 for the low and high frequency motors. */
	public void rumble(float low, float high, int millis) {
		if (handle != 0) SDLGamepad.SDL_RumbleGamepad(handle, (short) (int) (low * 0xFFFF), (short) (int) (high * 0xFFFF), millis);
	}

	/** Strength 0..1 for the motors in the left and right triggers (Xbox One and later; ignored by others). */
	public void rumbleTriggers(float left, float right, int millis) {
		if (handle != 0) SDLGamepad.SDL_RumbleGamepadTriggers(handle, (short) (int) (left * 0xFFFF), (short) (int) (right * 0xFFFF), millis);
	}

	/** The game only starts SDL's video subsystem; switch on gamepads too (lazily, once SDL is surely loaded). */
	private static void init() {
		tried = true;
		SDLHints.SDL_SetHint(SDLHints.SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");
		SDLHints.SDL_SetHint(SDLHints.SDL_HINT_JOYSTICK_HIDAPI_PS4, "1");
		SDLHints.SDL_SetHint(SDLHints.SDL_HINT_JOYSTICK_HIDAPI_PS5, "1");
		ready = SDLInit.SDL_InitSubSystem(SDLInit.SDL_INIT_GAMEPAD);
		if (!ready) Split.LOG.error("SDL gamepad init failed: {}", org.lwjgl.sdl.SDLError.SDL_GetError());
	}

	/** Call once per client tick: refreshes the connected list and latches button edges. */
	public static List<Pad> poll() {
		if (!tried) init();
		if (!ready) {
			for (Pad p : PADS) p.latch();
			return PADS;
		}
		SDLGamepad.SDL_UpdateGamepads();
		PADS.removeIf(p -> {
			if (p.handle == 0 || SDLGamepad.SDL_GamepadConnected(p.handle)) return false;
			SDLGamepad.SDL_CloseGamepad(p.handle);
			return true;
		});
		var ids = SDLJoystick.SDL_GetJoysticks(); // SDL's own copy: ours to free, every poll
		if (ids != null) {
			try {
				for (int i = 0; i < ids.remaining(); i++) {
					int id = ids.get(i);
					if (!SDLGamepad.SDL_IsGamepad(id) || PADS.stream().anyMatch(p -> p.id == id)) continue;
					long h = SDLGamepad.SDL_OpenGamepad(id);
					if (h != 0) PADS.add(new Pad(id, h));
				}
			} finally {
				SDLStdinc.SDL_free(ids);
			}
		}
		for (Pad p : PADS) p.latch();
		return PADS;
	}

	private void latch() {
		System.arraycopy(now, 0, last, 0, SLOTS);
		if (handle == 0) {
			System.arraycopy(held, 0, now, 0, SLOTS);
			return;
		}
		for (int b = 0; b < SDLGamepad.SDL_GAMEPAD_BUTTON_COUNT; b++) now[b] = SDLGamepad.SDL_GetGamepadButton(handle, b);
		now[LT] = axis(SDLGamepad.SDL_GAMEPAD_AXIS_LEFT_TRIGGER) > 0.5F;
		now[RT] = axis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHT_TRIGGER) > 0.5F;
	}

	public boolean connected() {
		return PADS.contains(this);
	}

	public boolean down(int b) {
		return now[b];
	}

	public boolean pressed(int b) {
		return now[b] && !last[b];
	}

	public boolean released(int b) {
		return !now[b] && last[b];
	}

	/** Any button held or stick pushed: someone is playing. */
	public boolean active() {
		for (int b = 0; b < SLOTS; b++) if (now[b]) return true;
		return lx() != 0 || ly() != 0 || rx() != 0 || ry() != 0;
	}

	public boolean anyPressed() {
		return firstPressed() >= 0;
	}

	/** A button pressed this tick, or -1. */
	public int firstPressed() {
		for (int b = 0; b < SLOTS; b++) if (pressed(b)) return b;
		return -1;
	}

	private float axis(int a) {
		if (handle == 0) return axes[a];
		return Math.clamp(SDLGamepad.SDL_GetGamepadAxis(handle, a) / (float) SDLJoystick.SDL_JOYSTICK_AXIS_MAX, -1F, 1F);
	}

	private float stick(int a) {
		float v = axis(a);
		return Math.abs(v) < DEADZONE ? 0F : v;
	}

	// Read live (not latched) so look/cursor can update every frame.
	public float lx() { return stick(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX); }
	public float ly() { return stick(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY); }
	public float rx() { return stick(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX); }
	public float ry() { return stick(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY); }
}

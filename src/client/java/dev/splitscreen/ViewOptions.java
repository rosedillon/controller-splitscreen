package dev.splitscreen;

import dev.splitscreen.mixin.OptionInstanceAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;

/**
 * Options each player keeps for themselves (FOV, bobbing, shake, GUI scale, auto-jump, render distance). They swap in
 * and out with the rest of a player's state, raw, so no option callbacks fire on every swap.
 */
final class ViewOptions {
	static final String[] KEYS = {"fov", "fovEffects", "distortion", "damageTilt", "bobView", "autoJump", "guiScale", "renderDistance"};
	static final int GUI_SCALE = 6, RENDER_DISTANCE = 7;
	/** Every player loads and draws their own copy of the world, so extra players start lower than player 1. */
	static final int EXTRA_RENDER_DISTANCE = 8;

	private ViewOptions() {}

	static OptionInstance<?>[] options(Options o) {
		return new OptionInstance<?>[] {o.fov(), o.fovEffectScale(), o.screenEffectScale(), o.damageTiltStrength(), o.bobView(), o.autoJump(), o.guiScale(), o.renderDistance()};
	}

	static Object get(OptionInstance<?> option) {
		return ((OptionInstanceAccessor) (Object) option).ss$value();
	}

	static void set(OptionInstance<?> option, Object value) {
		((OptionInstanceAccessor) (Object) option).ss$setValue(value);
	}

	/** The values in the game right now (whoever is current). */
	static Object[] current() {
		OptionInstance<?>[] options = options(Minecraft.getInstance().options);
		Object[] values = new Object[options.length];
		for (int i = 0; i < options.length; i++) values[i] = get(options[i]);
		return values;
	}

	/** One value in the game right now, without reading the rest. */
	static Object current(int i) {
		Options o = Minecraft.getInstance().options;
		return get(i == GUI_SCALE ? o.guiScale() : i == RENDER_DISTANCE ? o.renderDistance() : options(o)[i]);
	}

	/** Exchange the game's values with these (self-inverse, like Ctx.swap). */
	static void swap(Object[] values) {
		OptionInstance<?>[] options = options(Minecraft.getInstance().options);
		for (int i = 0; i < options.length; i++) {
			Object mine = get(options[i]);
			set(options[i], values[i]);
			values[i] = mine;
		}
	}

	/** Copy a profile's saved values into the game. Call with that player current. */
	static void load(Profile p) {
		OptionInstance<?>[] options = options(Minecraft.getInstance().options);
		for (int i = 0; i < options.length; i++) {
			String saved = p.view.get(KEYS[i]);
			if (saved == null) continue;
			Object now = get(options[i]);
			try {
				set(options[i], now instanceof Integer ? (Object) Integer.parseInt(saved) : now instanceof Double ? (Object) Double.parseDouble(saved) : (Object) Boolean.parseBoolean(saved));
			} catch (NumberFormatException ignored) {
				// hand-edited config: keep the current value
			}
		}
	}

	/** Remember the game's values in a profile. Call with that player current. */
	static void store(Profile p) {
		Object[] values = current();
		for (int i = 0; i < values.length; i++) p.view.put(KEYS[i], String.valueOf(values[i]));
		p.save();
	}
}

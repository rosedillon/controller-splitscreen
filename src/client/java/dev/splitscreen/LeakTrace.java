package dev.splitscreen;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Stress-test helper: the chain of fields from a root object to a target, breadth first. */
final class LeakTrace {
	private record Step(Object value, String path) {}

	private LeakTrace() {}

	static String path(Object root, Object target, int maxObjects) {
		Map<Object, Boolean> seen = new IdentityHashMap<>();
		ArrayDeque<Step> queue = new ArrayDeque<>();
		queue.add(new Step(root, root.getClass().getSimpleName()));
		seen.put(root, true);
		while (!queue.isEmpty() && seen.size() < maxObjects) {
			Step step = queue.poll();
			for (Step next : children(step)) {
				if (next.value() == target) return next.path();
				if (seen.put(next.value(), true) == null) queue.add(next);
			}
		}
		return null;
	}

	private static List<Step> children(Step step) {
		Object o = step.value();
		List<Step> out = new ArrayList<>();
		if (o instanceof String || o instanceof Number || o instanceof Class<?> || o instanceof Thread) return out;
		if (o.getClass().isArray()) {
			if (o.getClass().getComponentType().isPrimitive()) return out;
			for (int i = 0, n = Array.getLength(o); i < n; i++) add(out, Array.get(o, i), step.path() + "[" + i + "]");
			return out;
		}
		if (o instanceof Map<?, ?> m) {
			try {
				for (var e : m.entrySet()) {
					add(out, e.getKey(), step.path() + ".key");
					add(out, e.getValue(), step.path() + "{" + e.getKey() + "}");
				}
			} catch (RuntimeException ignored) {}
			return out;
		}
		if (o instanceof Iterable<?> it && o.getClass().getName().startsWith("java.")) {
			try {
				int i = 0;
				for (Object x : it) add(out, x, step.path() + "<" + i++ + ">");
			} catch (RuntimeException ignored) {}
			return out;
		}
		for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
			if (c.getName().startsWith("java.")) break;
			for (Field f : c.getDeclaredFields()) {
				if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
				try {
					f.setAccessible(true);
					add(out, f.get(o), step.path() + "." + f.getName());
				} catch (RuntimeException | IllegalAccessException ignored) {}
			}
		}
		return out;
	}

	private static void add(List<Step> out, Object value, String path) {
		if (value != null) out.add(new Step(value, path));
	}
}

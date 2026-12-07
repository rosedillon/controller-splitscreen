package dev.splitscreen;

/** Where each player's view goes, and where a menu highlight jumps next. Pure math so it can be checked without the game: run `java Layout.java`. */
final class Layout {
	/** Pixels of black between neighbouring views. */
	static final int GAP = 2;

	private Layout() {}

	/**
	 * One {x, y, w, h} per player, in window pixels from the top-left. Two players split top/bottom,
	 * or left/right when vertical. Three players: player 1 gets the big half, the others share the
	 * rest (like Bedrock). Four players: quarters.
	 */
	static int[][] rects(int n, int w, int h, boolean vertical) {
		int hw = w / 2, hh = h / 2;
		int[][] r = switch (n) {
			case 1 -> new int[][] {{0, 0, w, h}};
			case 2 -> vertical
				? new int[][] {{0, 0, hw, h}, {hw, 0, w - hw, h}}
				: new int[][] {{0, 0, w, hh}, {0, hh, w, h - hh}};
			case 3 -> vertical
				? new int[][] {{0, 0, hw, h}, {hw, 0, w - hw, hh}, {hw, hh, w - hw, h - hh}}
				: new int[][] {{0, 0, w, hh}, {0, hh, hw, h - hh}, {hw, hh, w - hw, h - hh}};
			default -> new int[][] {{0, 0, hw, hh}, {hw, 0, w - hw, hh}, {0, hh, hw, h - hh}, {hw, hh, w - hw, h - hh}};
		};
		int half = GAP / 2;
		for (int[] v : r) {
			if (v[0] > 0) { v[0] += half; v[2] -= half; }
			if (v[0] + v[2] < w) v[2] -= half;
			if (v[1] > 0) { v[1] += half; v[3] -= half; }
			if (v[1] + v[3] < h) v[3] -= half;
		}
		return r;
	}

	/** The closest point in a direction (0 up, 1 down, 2 left, 3 right), preferring ones in line with {x, y}. */
	static int[] step(java.util.List<int[]> points, int x, int y, int dir) {
		int[] best = null;
		double bestScore = Double.MAX_VALUE;
		for (int[] p : points) {
			int along = switch (dir) {
				case 0 -> y - p[1];
				case 1 -> p[1] - y;
				case 2 -> x - p[0];
				default -> p[0] - x;
			};
			if (along <= 2) continue;
			int across = Math.abs(dir < 2 ? p[0] - x : p[1] - y);
			double score = along + across * 2.5;
			if (score < bestScore) {
				bestScore = score;
				best = p;
			}
		}
		return best;
	}

	public static void main(String[] args) {
		for (int n = 1; n <= 4; n++) {
			for (boolean vertical : new boolean[] {false, true}) {
				int w = 1709, h = 961; // odd sizes catch rounding slips
				int[][] r = rects(n, w, h, vertical);
				check(r.length == n, "count");
				long area = 0;
				for (int i = 0; i < n; i++) {
					int[] a = r[i];
					check(a[0] >= 0 && a[1] >= 0 && a[2] > 0 && a[3] > 0 && a[0] + a[2] <= w && a[1] + a[3] <= h, "inside window");
					area += (long) a[2] * a[3];
					for (int j = i + 1; j < n; j++) {
						int[] b = r[j];
						boolean apart = a[0] + a[2] <= b[0] || b[0] + b[2] <= a[0] || a[1] + a[3] <= b[1] || b[1] + b[3] <= a[1];
						check(apart, "no overlap " + n + (vertical ? "v" : "h"));
					}
				}
				check(area >= (long) w * h * 99 / 100, "fills the window " + n + (vertical ? "v" : "h")); // all but the gaps
			}
		}
		int[][] two = rects(2, 1000, 800, true);
		check(two[0][2] < two[0][3] && two[1][0] > 0, "vertical puts players side by side");
		check(rects(2, 1000, 800, false)[1][1] > 0, "horizontal puts player 2 underneath");
		// A 3x2 grid of slots 18 apart, plus a button off to the right of the top row.
		java.util.List<int[]> grid = new java.util.ArrayList<>();
		for (int row = 0; row < 2; row++) for (int col = 0; col < 3; col++) grid.add(new int[] {col * 18, row * 18});
		grid.add(new int[] {120, 0});
		check(java.util.Arrays.equals(step(grid, 0, 0, 3), new int[] {18, 0}), "right moves one slot");
		check(java.util.Arrays.equals(step(grid, 18, 0, 1), new int[] {18, 18}), "down stays in the column");
		check(java.util.Arrays.equals(step(grid, 36, 0, 3), new int[] {120, 0}), "right reaches the button");
		check(step(grid, 0, 0, 0) == null && step(grid, 0, 0, 2) == null, "nothing past the edge");
		check(java.util.Arrays.equals(step(grid, 36, 18, 0), new int[] {36, 0}), "up prefers straight over diagonal");
		System.out.println("layout ok");
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}

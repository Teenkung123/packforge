package com.teenkung.packforge.client.ui;

import net.minecraft.client.gui.GuiGraphics;

/** Draws the same activity indicator as 26.x while the reload is still running. */
public final class LegacyReloadBar {
	private LegacyReloadBar() {}

	public static void draw(GuiGraphics graphics, int left, int top, int right, int bottom, float opacity) {
		int color = (Math.round(255 * Math.max(0.0F, Math.min(1.0F, opacity))) << 24) | 0xFFFFFF;
		graphics.fill(left + 1, top, right - 1, top + 1, color);
		graphics.fill(left + 1, bottom - 1, right - 1, bottom, color);
		graphics.fill(left, top, left + 1, bottom, color);
		graphics.fill(right - 1, top, right, bottom, color);
		int width = Math.max(0, right - left - 4);
		int segment = Math.max(1, width / 5);
		int travel = Math.max(0, width - segment);
		long cycle = Math.floorMod(System.nanoTime() / 1_000_000L, 2_000L);
		float position = cycle < 1_000L ? cycle / 1_000.0F : (2_000L - cycle) / 1_000.0F;
		int start = left + 2 + Math.round(travel * position);
		if (width > 0) graphics.fill(start, top + 2, Math.min(right - 2, start + segment), bottom - 2, color);
	}
}

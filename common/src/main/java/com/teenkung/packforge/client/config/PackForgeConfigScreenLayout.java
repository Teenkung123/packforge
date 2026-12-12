package com.teenkung.packforge.client.config;

/** Widths for the label, editor and reset button in legacy native scrolling lists. */
public final class PackForgeConfigScreenLayout {
	public static int rowWidth(int screenWidth) {
		int compactWidth = Math.min(280, Math.max(1, screenWidth - 40));
		return Math.min(760, Math.max(compactWidth, screenWidth - 80));
	}

	public static int controlWidth(int rowWidth, boolean listEditor) {
		return Math.min(listEditor ? 180 : 120, Math.max(48, rowWidth / 3));
	}

	public static int labelWidth(int rowWidth, int controlWidth) {
		return Math.max(1, Math.min(260, rowWidth - controlWidth - 72));
	}

	private PackForgeConfigScreenLayout() {}
}

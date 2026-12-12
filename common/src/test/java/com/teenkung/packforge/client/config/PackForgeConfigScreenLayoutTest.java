package com.teenkung.packforge.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PackForgeConfigScreenLayoutTest {
	@Test
	void narrowListKeepsLabelsAndBothControlsInsideTheRow() {
		int row = PackForgeConfigScreenLayout.rowWidth(320);
		int control = PackForgeConfigScreenLayout.controlWidth(row, true);
		int label = PackForgeConfigScreenLayout.labelWidth(row, control);
		assertTrue(label >= 100);
		assertTrue(label + 8 <= row - control - 64);
	}

	@Test
	void wideListMatchesTheReferenceEditorWidths() {
		int row = PackForgeConfigScreenLayout.rowWidth(1280);
		assertEquals(760, row);
		assertEquals(120, PackForgeConfigScreenLayout.controlWidth(row, false));
		assertEquals(180, PackForgeConfigScreenLayout.controlWidth(row, true));
		assertEquals(260, PackForgeConfigScreenLayout.labelWidth(row, 180));
	}
}

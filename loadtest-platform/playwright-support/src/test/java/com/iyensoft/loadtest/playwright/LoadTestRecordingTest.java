package com.iyensoft.loadtest.playwright;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class LoadTestRecordingTest {

	@Test
	void scenarioNamesBecomeKebabCaseFileNames() {
		assertEquals("customer-edit", LoadTestRecording.scenarioFileName("CustomerEdit"));
		assertEquals("crm-search", LoadTestRecording.scenarioFileName("crm search"));
		assertThrows(IllegalArgumentException.class, () -> LoadTestRecording.scenarioFileName("--"));
	}

	@Test
	void recordingIsOffWithoutHarDirectory() {
		System.clearProperty(LoadTestRecording.HAR_DIR_PROPERTY);
		assertFalse(LoadTestRecording.isRecording());
	}
}

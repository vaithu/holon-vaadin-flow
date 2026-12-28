package com.iyensoft.loadtest.controlplane.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReportServiceCsvTest {

	@Test
	void csvQuotesFieldsAndNeutralisesFormulas() {
		assertEquals("\"run\"", ReportService.csv("run"));
		assertEquals("\"a \"\"b\"\"\"", ReportService.csv("a \"b\""));
		assertEquals("\"'=HYPERLINK(1)\"", ReportService.csv("=HYPERLINK(1)"));
		assertEquals("\"'+1\"", ReportService.csv("+1"));
		assertEquals("\"'-1\"", ReportService.csv("-1"));
		assertEquals("\"'@x\"", ReportService.csv("@x"));
		assertEquals("\"\"", ReportService.csv(null));
	}
}

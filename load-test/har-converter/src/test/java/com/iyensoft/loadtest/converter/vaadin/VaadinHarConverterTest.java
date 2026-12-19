package com.iyensoft.loadtest.converter.vaadin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.iyensoft.loadtest.converter.ConversionOptions;
import com.iyensoft.loadtest.converter.ConversionRequest;
import com.iyensoft.loadtest.converter.ConversionResult;
import com.iyensoft.loadtest.converter.Converters;
import com.iyensoft.loadtest.converter.official.OfficialVaadinPluginConverter;

/**
 * Converts a real Vaadin 25 recording (sample CRM customer-edit scenario, password redacted, headers and static
 * bodies stripped) and checks the protocol handling the generated k6 script depends on.
 */
class VaadinHarConverterTest {

	@TempDir
	Path out;

	private Path har;

	@BeforeEach
	void fixture() throws URISyntaxException {
		har = Path.of(getClass().getResource("/fixtures/customer-edit.har").toURI());
	}

	private ConversionOptions crmOptions() {
		return ConversionOptions.defaults()
				.withParameters(Map.of("Customer 00042", "search", "12345", "creditLimit"))
				.withPasswordEnv("CRM_TEST_PASSWORD")
				.withExpectedTexts(List.of("Customer saved"));
	}

	private String convert(ConversionOptions options) throws IOException {
		ConversionResult result = new VaadinHarConverter()
				.convert(new ConversionRequest(har, out, "customer-edit", options));
		assertTrue(Files.exists(out.resolve("vaadin-k6.js")), "runtime library copied");
		return Files.readString(result.script());
	}

	@Test
	void replaysOnlyDynamicVaadinTraffic() throws IOException {
		ConversionResult result = new VaadinHarConverter()
				.convert(new ConversionRequest(har, out, "customer-edit", crmOptions()));
		assertEquals(27, result.replayedRequests());
		assertEquals(60, result.skippedRequests());
		String script = Files.readString(result.script());
		assertFalse(script.contains("/VAADIN/build/"), "static bundles skipped by default");
		assertTrue(script.contains("s.init(\"/?v-r=init&location=login"), "bootstrap init replayed");
	}

	@Test
	void neverEmbedsRecordedPassword() throws IOException {
		String script = convert(crmOptions());
		assertFalse(script.contains("REDACTED"));
		assertTrue(script.contains("const PASSWORD = __ENV.CRM_TEST_PASSWORD;"));
		assertTrue(script.contains("\"password\": PASSWORD"));
		assertTrue(script.contains("\"_csrf\": s.csrf"), "Spring Security CSRF token correlated");
		assertTrue(script.contains("\"username\": user.username"), "virtual users log in as distinct users");
	}

	@Test
	void selectsGridItemByParameterisedColumnValue() throws IOException {
		String script = convert(crmOptions());
		assertTrue(script.contains("\"templateEventMethodName\":\"select\",\"templateEventMethodArgs\":"
				+ "[s.keyWhere(s.node(\"vaadin-grid\", null, null, 0), \"col0\", row.search)]"));
		assertFalse(script.contains("\"templateEventMethodArgs\":[\"42\"]"), "recorded key must not be replayed");
	}

	@Test
	void selectsGridItemByPositionWithoutParameters() throws IOException {
		String script = convert(ConversionOptions.defaults());
		assertTrue(script.contains("\"templateEventMethodArgs\":[s.key(s.node(\"vaadin-grid\", null, null, 0), 0)]"));
	}

	@Test
	void locatesComponentsByWhatTheUserSaw() throws IOException {
		String script = convert(crmOptions());
		assertTrue(script.contains("\"node\":s.node(\"vaadin-select\", \"label\", \"Status\", 0)"));
		assertTrue(script.contains("\"node\":s.node(\"vaadin-text-field\", \"label\", \"Search\", 0)"));
		assertTrue(script.contains("\"node\":s.node(\"vaadin-integer-field\", \"label\", \"Credit limit\", 0)"));
		assertTrue(script.contains("\"node\":s.node(\"vaadin-button\", \"text\", \"Save\", 0)"));
		assertTrue(script.contains("\"node\":s.node(\"vaadin-button\", \"text\", \"Log out\", 0)"));
		assertTrue(script.contains("\"node\":1,"), "UI root keeps its fixed id");
		assertFalse(script.contains("\"headerTitle\", \"Edit Customer"),
				"a title containing a parameterised value cannot identify the dialog");
		assertTrue(script.contains("\"node\":s.node(\"vaadin-dialog\", null, null, 0)"));
		assertFalse(script.matches("(?s).*\"node\":(?!1,)\\d+.*"), "no recorded node id other than the root");
	}

	@Test
	void keepsUiAliveDuringThinkTime() throws IOException {
		String script = convert(crmOptions());
		assertTrue(script.contains("s.think(\"action\");"));
		assertFalse(script.contains("\n\tthink("), "think time goes through the session for heartbeats");
	}

	@Test
	void substitutesParametersFromDataRow() throws IOException {
		String script = convert(crmOptions());
		assertTrue(script.contains("\"property\":\"value\",\"value\":row.search"));
		assertTrue(script.contains("\"property\":\"value\",\"value\":row.creditLimit"));
		assertTrue(script.contains("\"property\":\"_inputElementValue\",\"value\":row.creditLimit"));
		assertFalse(script.contains("Customer 00042"));
	}

	@Test
	void keepsRecordedLiteralsWithoutParameters() throws IOException {
		String script = convert(ConversionOptions.defaults());
		assertTrue(script.contains("\"value\":\"Customer 00042\""));
		assertFalse(script.contains("const data = "), "no data file without parameters");
	}

	@Test
	void assertsBusinessOutcomeAndToleratesLogout() throws IOException {
		String script = convert(crmOptions());
		assertTrue(script.contains("\"19 uidl click\", { endsSession: false, expect: [\"Customer saved\"] }"));
		assertTrue(script.contains("\"22 uidl click\", { endsSession: true, expect: [] }"));
		assertTrue(script.contains("business_outcome_ok: ['rate>0.99']"));
	}

	@Test
	void insertsThinkTimeBeforeUserActionsOnly() throws IOException {
		String script = convert(crmOptions());
		int login = script.indexOf("s.formPost(\"/login\"");
		assertTrue(script.lastIndexOf("s.think(", login) > script.indexOf("05 uidl error-changed"),
				"think time before submitting the login form");
		String bootstrap = script.substring(script.indexOf("07 GET /"), script.indexOf("09 uidl ui-navigate"));
		assertFalse(bootstrap.contains("think("), "no think time inside page bootstrap");
	}

	@Test
	void selectsComboBoxItemByParameterisedLabel() throws IOException, URISyntaxException {
		Path invoice = Path.of(getClass().getResource("/fixtures/invoice-create.har").toURI());
		ConversionOptions options = ConversionOptions.defaults()
				.withParameters(Map.of("Customer 00045", "customer", "Product 0045", "product"))
				.withPasswordEnv("CRM_TEST_PASSWORD")
				.withExpectedTexts(List.of("Invoice created"));
		ConversionResult result = new VaadinHarConverter()
				.convert(new ConversionRequest(invoice, out, "invoice-create", options));
		String script = Files.readString(result.script());
		assertTrue(script.contains("\"templateEventMethodName\":\"setViewportRange\","
				+ "\"templateEventMethodArgs\":[0,50,row.customer]"), "ComboBox filter argument parameterised");
		assertTrue(script.contains("\"property\":\"value\",\"value\":s.keyWhere(s.node(\"vaadin-combo-box\", "
				+ "\"label\", \"Customer\", 0), \"label\", row.customer)"), "selected key found by label");
		assertTrue(script.contains("\"value\":s.keyWhere(s.node(\"vaadin-combo-box\", \"label\", \"Product\", 0), "
				+ "\"label\", row.product)"));
		assertFalse(script.contains("Customer 00045"));
		assertFalse(script.contains("Product 0045"));
		assertTrue(result.warnings().isEmpty(), () -> "warnings: " + result.warnings());
	}

	@Test
	void convertersAreDiscoverableThroughServiceLoader() {
		assertInstanceOf(VaadinHarConverter.class, Converters.byId("open-vaadin"));
		assertInstanceOf(OfficialVaadinPluginConverter.class, Converters.byId("vaadin-official"));
		assertEquals(2, Converters.available().size());
	}
}

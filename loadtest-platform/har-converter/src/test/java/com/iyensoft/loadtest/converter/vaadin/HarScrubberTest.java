package com.iyensoft.loadtest.converter.vaadin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.iyensoft.loadtest.converter.ConversionOptions;
import com.iyensoft.loadtest.converter.ConversionRequest;

class HarScrubberTest {

	@TempDir
	Path tmp;

	private static final String SECRET_HAR = """
			{"log":{"entries":[
			 {"request":{"method":"POST","url":"https://app.test/login?token=abc123&x=1",
			   "headers":[{"name":"Cookie","value":"JSESSIONID=s3cr3t"},{"name":"Authorization","value":"Bearer t0k"},
			              {"name":"Accept","value":"text/html"}],
			   "cookies":[{"name":"JSESSIONID","value":"s3cr3t"}],
			   "queryString":[{"name":"token","value":"abc123"},{"name":"x","value":"1"}],
			   "postData":{"mimeType":"application/x-www-form-urlencoded",
			               "text":"_csrf=c5rf&username=user0001&password=hunter2",
			               "params":[{"name":"password","value":"hunter2"},{"name":"username","value":"user0001"}]}},
			  "response":{"status":302,"headers":[{"name":"Set-Cookie","value":"JSESSIONID=n3w; HttpOnly"}],
			   "cookies":[{"name":"JSESSIONID","value":"n3w"}],"content":{"mimeType":"text/html","text":""}}},
			 {"request":{"method":"GET","url":"https://app.test/?v-r=init&location=","headers":[],"cookies":[]},
			  "response":{"status":200,"headers":[],"cookies":[],"content":{"mimeType":"application/json",
			   "text":"{\\"appConfig\\":{\\"v-uiId\\":0,\\"uidl\\":{\\"syncId\\":0,\\"clientId\\":0,\\"changes\\":[{\\"node\\":5,\\"type\\":\\"attach\\"},{\\"node\\":5,\\"type\\":\\"put\\",\\"feat\\":0,\\"key\\":\\"tag\\",\\"value\\":\\"vaadin-password-field\\"}]}}}"}}},
			 {"request":{"method":"POST","url":"https://app.test/?v-r=uidl&v-uiId=0","headers":[],"cookies":[],
			   "postData":{"mimeType":"application/json; charset=UTF-8",
			    "text":"{\\"csrfToken\\":\\"k\\",\\"rpc\\":[{\\"type\\":\\"mSync\\",\\"node\\":5,\\"feature\\":1,\\"property\\":\\"value\\",\\"value\\":\\"pa55word\\"},{\\"type\\":\\"event\\",\\"node\\":6,\\"event\\":\\"login\\",\\"data\\":{\\"event.detail.username\\":\\"user0001\\",\\"event.detail.password\\":\\"pa55word\\"}}],\\"syncId\\":0,\\"clientId\\":0}"}},
			  "response":{"status":200,"headers":[],"cookies":[],"content":{"mimeType":"application/json","text":"for(;;);[{}]"}}}
			]}}
			""";

	@Test
	void removesCredentialsAndSessionSecrets() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		HarScrubber.Report report = new HarScrubber()
				.scrub(new ByteArrayInputStream(SECRET_HAR.getBytes(StandardCharsets.UTF_8)), out);
		String scrubbed = out.toString(StandardCharsets.UTF_8);
		for (String secret : List.of("s3cr3t", "Bearer", "n3w", "abc123", "hunter2", "c5rf", "pa55word")) {
			assertFalse(scrubbed.contains(secret), secret + " must be removed");
		}
		assertTrue(scrubbed.contains("user0001"), "user names are not secrets");
		assertTrue(scrubbed.contains("text/html"), "harmless headers stay");
		assertEquals(3, report.headersRemoved());
		assertEquals(2, report.cookiesRemoved());
		// query token (url + queryString), form _csrf + password, params password, password field, login event
		assertEquals(7, report.valuesRedacted());
	}

	@Test
	void scrubbedRecordingConvertsToTheSameScript() throws IOException, URISyntaxException {
		Path har = Path.of(getClass().getResource("/fixtures/customer-edit.har").toURI());
		Path clean = tmp.resolve("clean.har");
		try (InputStream in = Files.newInputStream(har); OutputStream o = Files.newOutputStream(clean)) {
			new HarScrubber().scrub(in, o);
		}
		ConversionOptions options = ConversionOptions.defaults()
				.withParameters(Map.of("Customer 00042", "search", "12345", "creditLimit"))
				.withPasswordEnv("CRM_TEST_PASSWORD");
		String original = Files.readString(new VaadinHarConverter()
				.convert(new ConversionRequest(har, tmp.resolve("a"), "s", options)).script());
		String fromClean = Files.readString(new VaadinHarConverter()
				.convert(new ConversionRequest(clean, tmp.resolve("b"), "s", options)).script());
		assertEquals(original.replace("customer-edit.har", "clean.har"), fromClean);
	}

	@Test
	void convertsVaadinLoginEventsWithoutRecordedPassword() throws IOException {
		Path har = tmp.resolve("login.har");
		Files.writeString(har, SECRET_HAR);
		String script = Files.readString(new VaadinHarConverter()
				.convert(new ConversionRequest(har, tmp.resolve("out"), "login", ConversionOptions.defaults()))
				.script());
		assertFalse(script.contains("pa55word"));
		assertTrue(script.contains("\"value\":PASSWORD"), "password field value from the environment");
		assertTrue(script.contains("\"event.detail.password\":PASSWORD"));
		assertTrue(script.contains("\"event.detail.username\":user.username"));
	}
}

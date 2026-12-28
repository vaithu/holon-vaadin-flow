package com.holonplatform.vaadin.flow.demo.ui.views;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.holonplatform.vaadin.flow.components.quill.AiWriter;

/**
 * {@link AiWriter} backed by a local Ollama server (https://ollama.com, REST {@code /api/chat}). Nothing leaves the
 * machine. Configure with {@code OLLAMA_URL} (default http://localhost:11434) and {@code OLLAMA_MODEL} (default
 * llama3.2), or the system properties {@code ollama.url} / {@code ollama.model}.
 */
public class OllamaAiWriter implements AiWriter {

	private static final String SYSTEM = """
			You are an expert business writing assistant embedded in an email editor.
			Write clear, polished, courteous text that communicates every fact the user gave, in a logical order.
			Never invent facts, names, dates or numbers. If something is missing, leave it out.
			Output ONLY the resulting text as simple HTML using just <p>, <ul>, <ol>, <li>, <strong> and <em>.
			No markdown, no code fences, no subject line, no commentary.""";

	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
	private final String baseUrl = setting("ollama.url", "OLLAMA_URL", "http://localhost:11434");
	private final String model = setting("ollama.model", "OLLAMA_MODEL", "llama3.2");

	@Override
	public String write(String instruction, String currentHtml, Mode mode) throws Exception {
		var prompt = switch (mode) {
		case DRAFT -> "Write the reply described by these notes.\nNotes: " + instruction
				+ (currentHtml.isBlank() ? "" : "\n\nContext (message being replied to or existing draft):\n"
						+ currentHtml);
		case POLISH -> "Polish this text so it is clear and professional." + extra(instruction) + "\n\nText:\n"
				+ currentHtml;
		case SHORTEN -> "Make this text shorter while keeping every key fact." + extra(instruction) + "\n\nText:\n"
				+ currentHtml;
		case FORMAL -> "Rewrite this text in a formal tone." + extra(instruction) + "\n\nText:\n" + currentHtml;
		case FRIENDLY -> "Rewrite this text in a warm, friendly tone." + extra(instruction) + "\n\nText:\n"
				+ currentHtml;
		};
		var body = "{\"model\":" + quote(model) + ",\"stream\":false,\"messages\":[{\"role\":\"system\",\"content\":"
				+ quote(SYSTEM) + "},{\"role\":\"user\",\"content\":" + quote(prompt) + "}]}";
		var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/chat")).timeout(Duration.ofMinutes(3))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
		HttpResponse<String> response;
		try {
			response = client.send(request, HttpResponse.BodyHandlers.ofString());
		} catch (java.io.IOException ex) {
			throw new IllegalStateException("Cannot reach Ollama at " + baseUrl + ". Is it running (ollama serve)?",
					ex);
		}
		if (response.statusCode() != 200) {
			throw new IllegalStateException("Ollama returned HTTP " + response.statusCode() + ": "
					+ response.body() + " (model '" + model + "', try: ollama pull " + model + ")");
		}
		return stripFences(extractContent(response.body()));
	}

	private static String extra(String instruction) {
		return instruction == null || instruction.isBlank() ? "" : " Also: " + instruction;
	}

	private static String setting(String property, String env, String fallback) {
		var value = System.getProperty(property);
		if (value == null || value.isBlank()) {
			value = System.getenv(env);
		}
		return value == null || value.isBlank() ? fallback : value;
	}

	private static String stripFences(String text) {
		var t = text.trim();
		if (t.startsWith("```")) {
			t = t.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "");
		}
		return t.trim();
	}

	private static String quote(String s) {
		var sb = new StringBuilder("\"");
		for (char c : s.toCharArray()) {
			switch (c) {
			case '"' -> sb.append("\\\"");
			case '\\' -> sb.append("\\\\");
			case '\n' -> sb.append("\\n");
			case '\r' -> sb.append("\\r");
			case '\t' -> sb.append("\\t");
			default -> {
				if (c < 0x20) {
					sb.append(String.format("\\u%04x", (int) c));
				} else {
					sb.append(c);
				}
			}
			}
		}
		return sb.append('"').toString();
	}

	/** Reads the string value of {@code message.content} from a non-streaming /api/chat response. */
	static String extractContent(String json) {
		int at = json.indexOf("\"content\"");
		if (at < 0) {
			throw new IllegalStateException("Unexpected Ollama response: " + json);
		}
		int i = json.indexOf('"', json.indexOf(':', at) + 1) + 1;
		var sb = new StringBuilder();
		while (i < json.length()) {
			char c = json.charAt(i++);
			if (c == '"') {
				break;
			}
			if (c != '\\') {
				sb.append(c);
				continue;
			}
			char n = json.charAt(i++);
			switch (n) {
			case 'n' -> sb.append('\n');
			case 'r' -> sb.append('\r');
			case 't' -> sb.append('\t');
			case 'b' -> sb.append('\b');
			case 'f' -> sb.append('\f');
			case 'u' -> {
				sb.append((char) Integer.parseInt(json.substring(i, i + 4), 16));
				i += 4;
			}
			default -> sb.append(n);
			}
		}
		return sb.toString();
	}

}

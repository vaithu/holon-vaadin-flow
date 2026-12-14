package com.iyensoft.loadtest.worker.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

class ControlPlaneClientTest {

	@Test
	void metricKeysReadTheDefinitionKeys() throws Exception {
		// shape of the control plane's MetricDefinition record
		byte[] body = """
				[{"key":"http_req_duration","source":"k6","kind":"trend","unit":"ms","higherIsBetter":false,"description":"d"},
				 {"key":"http_reqs","source":"k6","kind":"counter","unit":"count","higherIsBetter":true,"description":"d"}]"""
				.getBytes(StandardCharsets.UTF_8);
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/api/v1/metric-definitions", exchange -> {
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
		try {
			ControlPlaneClient client = new ControlPlaneClient(
					URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "worker", "pw",
					JsonMapper.builder().build());
			assertEquals(Set.of("http_req_duration", "http_reqs"), client.metricKeys());
		}
		finally {
			server.stop(0);
		}
	}
}

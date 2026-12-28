package com.iyensoft.loadtest.controlplane.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Real local PostgreSQL for machines without Docker (profile {@code embedded-pg}); used by the integration
 * tests and for local evaluation. Port 0 picks a free port; a blank data dir uses a fresh temp directory.
 */
@Configuration(proxyBeanMethods = false)
@Profile("embedded-pg")
class EmbeddedPostgresConfig {

	@Bean(destroyMethod = "close")
	EmbeddedPostgres embeddedPostgres(@Value("${loadtest.embedded-pg.port:0}") int port,
			@Value("${loadtest.embedded-pg.data-dir:}") String dataDir) throws IOException {
		EmbeddedPostgres.Builder builder = EmbeddedPostgres.builder()
				.setDataDirectory(dataDir.isBlank() ? Files.createTempDirectory("control-plane-pg") : Path.of(dataDir))
				.setCleanDataDirectory(true)
				// initdb plus first start can exceed the 10 s default on slow or busy disks.
				.setPGStartupWait(Duration.ofSeconds(60));
		if (port > 0) {
			builder.setPort(port);
		}
		return builder.start();
	}

	@Bean
	DataSource dataSource(EmbeddedPostgres postgres) {
		HikariConfig config = new HikariConfig();
		config.setPoolName("control-plane");
		config.setJdbcUrl(postgres.getJdbcUrl("postgres", "postgres") + "&currentSchema=platform");
		config.setUsername("postgres");
		config.setMaximumPoolSize(10);
		return new HikariDataSource(config);
	}
}

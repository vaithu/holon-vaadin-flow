package com.iyensoft.loadtest.sample.crm.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Comparator;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Local PostgreSQL for machines without Docker (profile {@code embedded-pg}). This is a real
 * PostgreSQL server process, not an emulation; only its lifecycle is tied to the application.
 * With Docker, use the default profile and point {@code spring.datasource.*} at a PostgreSQL container.
 */
@Configuration(proxyBeanMethods = false)
@Profile("embedded-pg")
class EmbeddedPostgresConfig {

	@Bean(destroyMethod = "close")
	EmbeddedPostgres embeddedPostgres(@Value("${crm.embedded-pg.port:54329}") int port,
			@Value("${crm.embedded-pg.data-dir:target/pgdata}") String dataDir) throws IOException {
		Path dataPath = Path.of(dataDir);
		// Leftovers from a killed run make initdb fail; the database is reseeded on every start anyway.
		if (Files.exists(dataPath)) {
			try (Stream<Path> paths = Files.walk(dataPath)) {
				paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
			}
		}
		EmbeddedPostgres postgres = EmbeddedPostgres.builder()
				.setPort(port)
				.setDataDirectory(dataPath)
				.setCleanDataDirectory(true)
				.setServerConfig("max_connections", "300")
				.setServerConfig("shared_preload_libraries", "pg_stat_statements")
				.start();
		// Mirrors the compose database so the instrumentation can report top statements locally too.
		try (Connection connection = postgres.getPostgresDatabase().getConnection();
				Statement statement = connection.createStatement()) {
			statement.execute("CREATE EXTENSION IF NOT EXISTS pg_stat_statements");
		} catch (SQLException e) {
			postgres.close();
			throw new IOException("Cannot enable pg_stat_statements", e);
		}
		return postgres;
	}

	@Bean
	DataSource dataSource(EmbeddedPostgres postgres,
			@Value("${spring.datasource.hikari.maximum-pool-size:20}") int poolSize) {
		HikariConfig config = new HikariConfig();
		config.setPoolName("crm");
		config.setJdbcUrl(postgres.getJdbcUrl("postgres", "postgres"));
		config.setUsername("postgres");
		config.setMaximumPoolSize(poolSize);
		return new HikariDataSource(config);
	}
}

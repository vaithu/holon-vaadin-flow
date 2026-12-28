package com.iyensoft.loadtest.instrumentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import com.iyensoft.loadtest.instrumentation.db.DatabaseStatistics;
import com.iyensoft.loadtest.instrumentation.evidence.EvidenceContributor;
import com.iyensoft.loadtest.instrumentation.evidence.LoadTestEvidenceEndpoint;
import com.iyensoft.loadtest.instrumentation.fixture.GreetingService;
import com.iyensoft.loadtest.instrumentation.jdbc.TimedDataSource;
import com.iyensoft.loadtest.instrumentation.memory.SessionMemoryEstimator;
import com.iyensoft.loadtest.instrumentation.service.ServiceTimingPostProcessor;
import com.iyensoft.loadtest.instrumentation.vaadin.VaadinRequestObserver;
import com.iyensoft.loadtest.instrumentation.vaadin.VaadinSessionTracker;
import com.zaxxer.hikari.HikariDataSource;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

class LoadTestInstrumentationAutoConfigurationTest {

	private static EmbeddedPostgres postgres;

	@BeforeAll
	static void start() throws Exception {
		postgres = EmbeddedPostgres.builder().start();
	}

	@AfterAll
	static void stop() throws Exception {
		postgres.close();
	}

	@Configuration(proxyBeanMethods = false)
	@EnableTransactionManagement
	static class App {

		@Bean
		MeterRegistry meterRegistry() {
			return new SimpleMeterRegistry();
		}

		@Bean(destroyMethod = "close")
		HikariDataSource dataSource() {
			HikariDataSource ds = new HikariDataSource();
			ds.setJdbcUrl(postgres.getJdbcUrl("postgres", "postgres"));
			ds.setUsername("postgres");
			ds.setMaximumPoolSize(2);
			return ds;
		}

		@Bean
		PlatformTransactionManager transactionManager(DataSource dataSource) {
			return new DataSourceTransactionManager(dataSource);
		}

		@Bean
		GreetingService greetingService() {
			return new GreetingService();
		}

		@Bean
		EvidenceContributor businessEvidence() {
			return new EvidenceContributor() {
				@Override
				public String name() {
					return "business";
				}

				@Override
				public Object evidence() {
					return Map.of("orders", 42);
				}
			};
		}
	}

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(LoadTestInstrumentationAutoConfiguration.class))
			.withUserConfiguration(App.class);

	@Test
	void defaultsInstrumentVaadinJdbcDatabaseAndEvidence() {
		runner.run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context).hasSingleBean(VaadinSessionTracker.class).hasSingleBean(VaadinRequestObserver.class)
					.hasSingleBean(DatabaseStatistics.class).hasSingleBean(LoadTestEvidenceEndpoint.class)
					.hasSingleBean(ObservationRegistry.class)
					.doesNotHaveBean(SessionMemoryEstimator.class).doesNotHaveBean(ServiceTimingPostProcessor.class);
			DataSource ds = context.getBean(DataSource.class);
			assertThat(ds).isInstanceOf(TimedDataSource.class);
			assertThat(ds.unwrap(HikariDataSource.class)).isNotNull();

			Map<String, Object> evidence = context.getBean(LoadTestEvidenceEndpoint.class).evidence();
			assertThat(evidence).containsKeys("capturedAt", "vaadin", "database", "jvm", "business")
					.doesNotContainKey("services");
			assertThat(evidence.get("database")).isNotInstanceOf(Map.class);

			try (var c = ds.getConnection(); var st = c.createStatement()) {
				st.executeQuery("SELECT 1").close();
			}
			MeterRegistry meters = context.getBean(MeterRegistry.class);
			assertThat(meters.get("jdbc.statement").tag("operation", "select").timer().count()).isPositive();
		});
	}

	@Test
	void servicePackagesEnableMethodTimingAroundTransactions() {
		runner.withPropertyValues("loadtest.instrumentation.services.packages=com.iyensoft.loadtest.instrumentation.fixture")
				.run(context -> {
					assertThat(context).hasNotFailed().hasSingleBean(ServiceTimingPostProcessor.class);
					GreetingService service = context.getBean(GreetingService.class);
					assertThat(service.greet("x")).isEqualTo("hello x");
					assertThatThrownBy(service::fail).isInstanceOf(IllegalArgumentException.class);

					MeterRegistry meters = context.getBean(MeterRegistry.class);
					assertThat(meters.get("service.method").tag("class", "GreetingService").tag("method", "greet")
							.timer().count()).isEqualTo(1);
					assertThat(meters.get("service.method").tag("method", "fail")
							.tag("error", "IllegalArgumentException").timer().count()).isEqualTo(1);
					// Timing wraps the transaction: BEGIN/COMMIT run inside the timed call.
					assertThat(meters.find("jdbc.statement").timers()).isEmpty();

					Map<String, Object> evidence = context.getBean(LoadTestEvidenceEndpoint.class).evidence();
					assertThat(evidence.get("services")).isInstanceOfSatisfying(Map.class, s -> {
						assertThat(s.get("calls")).isEqualTo(2L);
						assertThat(s.get("errors")).isEqualTo(1L);
						assertThat((List<?>) s.get("operations")).hasSize(2);
					});
				});
	}

	@Test
	void sessionMemoryIsOptIn() {
		runner.withPropertyValues("loadtest.instrumentation.session-memory.enabled=true").run(context -> {
			assertThat(context).hasNotFailed().hasSingleBean(SessionMemoryEstimator.class);
			assertThat(context.getBean(LoadTestEvidenceEndpoint.class).evidence()).containsKey("sessionMemory");
		});
	}

	@Test
	void featuresSwitchOffIndividuallyAndAltogether() {
		runner.withPropertyValues("loadtest.instrumentation.jdbc.enabled=false",
				"loadtest.instrumentation.database.enabled=false", "loadtest.instrumentation.vaadin.requests=false")
				.run(context -> {
					assertThat(context).hasNotFailed().doesNotHaveBean(DatabaseStatistics.class)
							.doesNotHaveBean(VaadinRequestObserver.class).hasSingleBean(VaadinSessionTracker.class);
					assertThat(context.getBean(DataSource.class)).isNotInstanceOf(TimedDataSource.class);
				});
		runner.withPropertyValues("loadtest.instrumentation.enabled=false",
				"loadtest.instrumentation.services.packages=com.iyensoft.loadtest.instrumentation.fixture")
				.run(context -> {
					assertThat(context).hasNotFailed().doesNotHaveBean(VaadinSessionTracker.class)
							.doesNotHaveBean(LoadTestEvidenceEndpoint.class)
							.doesNotHaveBean(ServiceTimingPostProcessor.class);
					assertThat(context.getBean(DataSource.class)).isNotInstanceOf(TimedDataSource.class);
				});
	}
}

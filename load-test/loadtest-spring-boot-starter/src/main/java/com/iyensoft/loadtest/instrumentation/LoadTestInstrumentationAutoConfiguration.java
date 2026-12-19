package com.iyensoft.loadtest.instrumentation;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.DelegatingDataSource;

import com.iyensoft.loadtest.instrumentation.db.DatabaseMonitorProvider;
import com.iyensoft.loadtest.instrumentation.db.DatabaseStatistics;
import com.iyensoft.loadtest.instrumentation.db.PostgresDatabaseMonitor;
import com.iyensoft.loadtest.instrumentation.evidence.EvidenceContributor;
import com.iyensoft.loadtest.instrumentation.evidence.JvmEvidenceContributor;
import com.iyensoft.loadtest.instrumentation.service.ServiceEvidenceContributor;
import com.iyensoft.loadtest.instrumentation.evidence.LoadTestEvidenceEndpoint;
import com.iyensoft.loadtest.instrumentation.jdbc.TimedDataSource;
import com.iyensoft.loadtest.instrumentation.memory.SessionMemoryEstimator;
import com.iyensoft.loadtest.instrumentation.service.ServiceTimingPostProcessor;
import com.iyensoft.loadtest.instrumentation.vaadin.VaadinRequestObserver;
import com.iyensoft.loadtest.instrumentation.vaadin.VaadinSessionTracker;
import com.vaadin.flow.server.VaadinServiceInitListener;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.observation.DefaultMeterObservationHandler;
import io.micrometer.observation.ObservationRegistry;

/**
 * Load-test instrumentation for Vaadin Flow / Spring Boot applications. Adding the starter is
 * enough; every feature is switched with {@code loadtest.instrumentation.*} (see
 * {@link InstrumentationProperties}) and activates only when its library is present.
 */
@AutoConfiguration(afterName = {
		"org.springframework.boot.micrometer.metrics.autoconfigure.CompositeMeterRegistryAutoConfiguration",
		"org.springframework.boot.micrometer.observation.autoconfigure.ObservationAutoConfiguration",
		"org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration" })
@ConditionalOnProperty(prefix = "loadtest.instrumentation", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(InstrumentationProperties.class)
public class LoadTestInstrumentationAutoConfiguration {

	/** Used only when the application has no observation support of its own. */
	@Bean
	@ConditionalOnMissingBean
	@ConditionalOnBean(MeterRegistry.class)
	ObservationRegistry loadTestObservationRegistry(MeterRegistry meterRegistry) {
		ObservationRegistry registry = ObservationRegistry.create();
		registry.observationConfig().observationHandler(new DefaultMeterObservationHandler(meterRegistry));
		return registry;
	}

	@Configuration(proxyBeanMethods = false)
	@ConditionalOnProperty(prefix = "loadtest.instrumentation.evidence", name = "enabled", matchIfMissing = true)
	static class EvidenceConfiguration {

		@Bean
		JvmEvidenceContributor jvmEvidenceContributor() {
			return new JvmEvidenceContributor();
		}

		@Bean
		@ConditionalOnMissingBean
		LoadTestEvidenceEndpoint loadTestEvidenceEndpoint(ObjectProvider<EvidenceContributor> contributors) {
			return new LoadTestEvidenceEndpoint(contributors.orderedStream().toList());
		}
	}

	@Configuration(proxyBeanMethods = false)
	@ConditionalOnClass(VaadinServiceInitListener.class)
	@ConditionalOnBean(MeterRegistry.class)
	@ConditionalOnProperty(prefix = "loadtest.instrumentation.vaadin", name = "enabled", matchIfMissing = true)
	static class VaadinConfiguration {

		@Bean
		@ConditionalOnProperty(prefix = "loadtest.instrumentation.vaadin", name = "requests", matchIfMissing = true)
		VaadinRequestObserver vaadinRequestObserver(ObservationRegistry observationRegistry) {
			return new VaadinRequestObserver(observationRegistry);
		}

		@Bean
		VaadinSessionTracker vaadinSessionTracker(MeterRegistry registry,
				ObjectProvider<VaadinRequestObserver> requestObserver) {
			return new VaadinSessionTracker(registry, requestObserver.getIfAvailable());
		}

		@Bean
		@ConditionalOnProperty(prefix = "loadtest.instrumentation.session-memory", name = "enabled")
		SessionMemoryEstimator sessionMemoryEstimator(VaadinSessionTracker tracker,
				InstrumentationProperties properties, MeterRegistry registry, ApplicationContext context,
				ConfigurableListableBeanFactory beanFactory) {
			return new SessionMemoryEstimator(tracker, properties.getSessionMemory(),
					() -> sharedObjects(context, beanFactory), registry);
		}

		/** Spring singletons and the context: shared by all sessions, never per-session state. */
		private static Set<Object> sharedObjects(ApplicationContext context,
				ConfigurableListableBeanFactory beanFactory) {
			Set<Object> shared = Collections.newSetFromMap(new IdentityHashMap<>());
			shared.add(context);
			shared.add(beanFactory);
			for (String name : beanFactory.getSingletonNames()) {
				Object singleton = beanFactory.getSingleton(name);
				if (singleton != null) {
					shared.add(singleton);
				}
			}
			return shared;
		}
	}

	@Configuration(proxyBeanMethods = false)
	@ConditionalOnClass(DelegatingDataSource.class)
	static class JdbcConfiguration {

		@Bean
		@ConditionalOnProperty(prefix = "loadtest.instrumentation.jdbc", name = "enabled", matchIfMissing = true)
		static BeanPostProcessor loadTestTimedDataSourcePostProcessor(
				ObjectProvider<ObservationRegistry> observationRegistry) {
			return new TimedDataSourcePostProcessor(observationRegistry);
		}

		@Bean
		@ConditionalOnMissingBean(PostgresDatabaseMonitor.Provider.class)
		PostgresDatabaseMonitor.Provider postgresDatabaseMonitorProvider() {
			return new PostgresDatabaseMonitor.Provider();
		}

		@Bean
		@ConditionalOnSingleCandidate(DataSource.class)
		@ConditionalOnBean(MeterRegistry.class)
		@ConditionalOnProperty(prefix = "loadtest.instrumentation.database", name = "enabled", matchIfMissing = true)
		DatabaseStatistics databaseStatistics(DataSource dataSource, ObjectProvider<DatabaseMonitorProvider> providers,
				MeterRegistry registry, InstrumentationProperties properties) {
			// Monitoring queries must not show up in the application's own JDBC timings.
			DataSource target = dataSource instanceof TimedDataSource timed ? timed.getTargetDataSource() : dataSource;
			InstrumentationProperties.Database db = properties.getDatabase();
			return new DatabaseStatistics(target, providers.orderedStream().toList(), registry, db.getPollInterval(),
					db.getTopStatements(), db.getMaxStatementLength());
		}
	}

	@Bean
	@Conditional(OnServicePackagesCondition.class)
	static ServiceTimingPostProcessor loadTestServiceTimingPostProcessor(Environment environment,
			ObjectProvider<ObservationRegistry> observationRegistry) {
		Binder binder = Binder.get(environment);
		List<String> packages = binder.bind("loadtest.instrumentation.services.packages", Bindable.listOf(String.class))
				.orElse(List.of());
		List<String> annotations = binder
				.bind("loadtest.instrumentation.services.annotations", Bindable.listOf(String.class))
				.orElseGet(() -> new InstrumentationProperties().getServices().getAnnotations());
		return new ServiceTimingPostProcessor(packages, annotations, observationRegistry);
	}

	@Bean
	@Conditional(OnServicePackagesCondition.class)
	@ConditionalOnBean(MeterRegistry.class)
	@ConditionalOnProperty(prefix = "loadtest.instrumentation.evidence", name = "enabled", matchIfMissing = true)
	ServiceEvidenceContributor serviceEvidenceContributor(MeterRegistry registry) {
		return new ServiceEvidenceContributor(registry);
	}

	/** Wraps every {@link DataSource} bean (last, after pool customisation) in a {@link TimedDataSource}. */
	static final class TimedDataSourcePostProcessor implements BeanPostProcessor, Ordered {

		private final ObjectProvider<ObservationRegistry> observationRegistry;

		TimedDataSourcePostProcessor(ObjectProvider<ObservationRegistry> observationRegistry) {
			this.observationRegistry = observationRegistry;
		}

		@Override
		public Object postProcessAfterInitialization(Object bean, String beanName) {
			if (bean instanceof DataSource dataSource && !(bean instanceof TimedDataSource)) {
				return new TimedDataSource(dataSource,
						() -> observationRegistry.getIfAvailable(() -> ObservationRegistry.NOOP));
			}
			return bean;
		}

		@Override
		public int getOrder() {
			return Ordered.LOWEST_PRECEDENCE;
		}
	}
}

package com.iyensoft.loadtest.instrumentation.service;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.ClassFilter;
import org.springframework.aop.MethodMatcher;
import org.springframework.aop.Pointcut;
import org.springframework.aop.framework.autoproxy.AbstractBeanFactoryAwareAdvisingPostProcessor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.StaticMethodMatcher;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ClassUtils;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;

/**
 * Times every public method of selected Spring beans as {@code service.method} (timer tagged
 * {@code class} and {@code method}; a span when tracing is on) without touching application code.
 * A bean is selected when its class is inside one of the configured packages and carries one of the
 * configured stereotype annotations (default {@code @Service}, {@code @Repository}). The timing
 * advice is placed before existing advisors, so it includes e.g. transaction commit time.
 */
public class ServiceTimingPostProcessor extends AbstractBeanFactoryAwareAdvisingPostProcessor {

	public static final String OBSERVATION = "service.method";

	private static final long serialVersionUID = 1L;

	public ServiceTimingPostProcessor(List<String> packages, List<String> annotationNames,
			ObjectProvider<ObservationRegistry> registry) {
		List<Class<? extends Annotation>> annotations = annotationNames.stream()
				.map(ServiceTimingPostProcessor::annotation).toList();
		List<String> prefixes = packages.stream().map(p -> p.endsWith(".") ? p : p + ".").toList();
		ClassFilter classFilter = type -> {
			String name = type.getName();
			return prefixes.stream().anyMatch(name::startsWith)
					&& annotations.stream().anyMatch(a -> AnnotatedElementUtils.hasAnnotation(type, a));
		};
		MethodMatcher methodMatcher = new StaticMethodMatcher() {
			@Override
			public boolean matches(Method method, Class<?> targetClass) {
				return Modifier.isPublic(method.getModifiers()) && !Modifier.isStatic(method.getModifiers())
						&& method.getDeclaringClass() != Object.class;
			}
		};
		Pointcut pointcut = new Pointcut() {
			@Override
			public ClassFilter getClassFilter() {
				return classFilter;
			}

			@Override
			public MethodMatcher getMethodMatcher() {
				return methodMatcher;
			}
		};
		this.advisor = new DefaultPointcutAdvisor(pointcut, new TimingInterceptor(registry));
		setBeforeExistingAdvisors(true);
		setProxyTargetClass(true);
	}

	@SuppressWarnings("unchecked")
	private static Class<? extends Annotation> annotation(String name) {
		try {
			return (Class<? extends Annotation>) ClassUtils.forName(name, ServiceTimingPostProcessor.class.getClassLoader());
		} catch (ClassNotFoundException e) {
			throw new IllegalArgumentException("loadtest.instrumentation.services.annotations: unknown " + name, e);
		}
	}

	static final class TimingInterceptor implements MethodInterceptor {

		private final ObjectProvider<ObservationRegistry> provider;
		private volatile ObservationRegistry registry;

		TimingInterceptor(ObjectProvider<ObservationRegistry> provider) {
			this.provider = provider;
		}

		private ObservationRegistry registry() {
			ObservationRegistry r = registry;
			if (r == null) {
				r = provider.getIfAvailable(() -> ObservationRegistry.NOOP);
				registry = r;
			}
			return r;
		}

		@Override
		public Object invoke(MethodInvocation invocation) throws Throwable {
			Class<?> type = invocation.getThis() == null ? invocation.getMethod().getDeclaringClass()
					: ClassUtils.getUserClass(invocation.getThis());
			String method = invocation.getMethod().getName();
			Observation observation = Observation.createNotStarted(OBSERVATION, registry())
					.contextualName(type.getSimpleName() + "." + method)
					.lowCardinalityKeyValue("class", type.getSimpleName())
					.lowCardinalityKeyValue("method", method)
					.start();
			try (Observation.Scope scope = observation.openScope()) {
				return invocation.proceed();
			} catch (Throwable t) {
				observation.error(t);
				throw t;
			} finally {
				observation.stop();
			}
		}
	}
}

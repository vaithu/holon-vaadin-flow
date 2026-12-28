package com.iyensoft.loadtest.instrumentation;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** Matches when {@code loadtest.instrumentation.services.packages} lists at least one package. */
class OnServicePackagesCondition extends SpringBootCondition {

	@Override
	public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
		List<String> packages = Binder.get(context.getEnvironment())
				.bind("loadtest.instrumentation.services.packages", Bindable.listOf(String.class)).orElse(List.of());
		boolean enabled = context.getEnvironment().getProperty("loadtest.instrumentation.enabled", Boolean.class, true);
		return enabled && !packages.isEmpty()
				? ConditionOutcome.match("service timing packages " + packages)
				: ConditionOutcome.noMatch("no loadtest.instrumentation.services.packages");
	}
}

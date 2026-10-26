package com.holonplatform.workflow.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marker for a Spring Boot application class. The annotation is a
 * documentation hook for the future {@code holon-workflow-spring-boot-starter}
 * module (not yet shipped); the core engine has no Spring dependency and
 * apps wire it manually via {@code DefaultWorkflowEngine.builder(...)}.
 * <p>
 * Kept in the API so that future starter work has a stable name to bind to;
 * ignored everywhere else.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EnableWorkflow {
}

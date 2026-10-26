package com.holonplatform.workflow.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a {@code WorkflowDocument} subclass as workflow-aware, i.e. eligible
 * for {@code WorkflowEngine} operations. Purely documentary for the core
 * engine (any {@code WorkflowDocument} subclass works whether annotated or
 * not); the Spring Boot starter's component scan uses it to auto-register
 * a {@code DatastoreWorkflowRepository} bean for the annotated type.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface WorkflowAware {

    /** The document type identifier used in rules and definitions (e.g. "purchase_order"). */
    String documentType();
}

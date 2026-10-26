package com.holonplatform.workflow.core.model;

import com.holonplatform.workflow.annotation.WorkflowAware;

import java.util.Locale;

/**
 * The single source of truth for the {@code documentType} identifier of a
 * {@link WorkflowDocument} class.
 *
 * <p>Everything that needs the identifier — the base class constructor, the
 * Spring Boot starter when it publishes {@code @RequiresApproval} definitions,
 * and the rule engine when it matches a definition to a document — resolves it
 * through here, so the three can never disagree. Applications normally never
 * call this and never set {@code documentType} by hand.
 *
 * <p>The identifier is the lower-cased simple class name, unless the class
 * carries {@link WorkflowAware} with an explicit
 * {@link WorkflowAware#documentType()}.
 */
public final class WorkflowDocuments {

    private WorkflowDocuments() {
    }

    /**
     * Resolves the workflow document type identifier of a document class.
     *
     * @param documentClass the document class, possibly a runtime proxy subclass
     * @return the identifier; never null or blank
     */
    public static String documentTypeOf(Class<?> documentClass) {
        Class<?> type = unproxy(documentClass);
        WorkflowAware aware = type.getAnnotation(WorkflowAware.class);
        if (aware != null && !aware.documentType().isBlank()) {
            return aware.documentType();
        }
        return type.getSimpleName().toLowerCase(Locale.ROOT);
    }

    /**
     * Walks up past Hibernate/CGLIB style generated subclasses so a proxied
     * instance resolves to the same identifier as the entity it stands for.
     */
    private static Class<?> unproxy(Class<?> documentClass) {
        Class<?> type = documentClass;
        while (type != null && type != Object.class
                && (type.isSynthetic() || type.getSimpleName().contains("$"))) {
            type = type.getSuperclass();
        }
        return type == null ? documentClass : type;
    }
}

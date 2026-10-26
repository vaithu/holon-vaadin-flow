package com.holonplatform.workflow.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Optional override for the identifier a {@code WorkflowDocument} subclass is
 * known by in workflow definitions and rules.
 *
 * <p>Without it the identifier is the lower-cased simple class name, which is
 * what almost every application wants. Annotate only when the identifier has to
 * be something else — a legacy value already stored in the database, or a name
 * shared by two classes:
 *
 * <pre>{@code
 * @Entity(name = "purchaseorder")
 * @WorkflowAware(documentType = "purchase_order")
 * public class PurchaseOrder extends WorkflowDocument { ... }
 * }</pre>
 *
 * <p>The value is resolved in one place,
 * {@link com.holonplatform.workflow.core.model.WorkflowDocuments#documentTypeOf},
 * which both the document base class and the Spring Boot starter use, so the
 * stored document and its published definition can never disagree.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface WorkflowAware {

    /** The document type identifier; blank (the default) means "derive it from the class name". */
    String documentType() default "";
}

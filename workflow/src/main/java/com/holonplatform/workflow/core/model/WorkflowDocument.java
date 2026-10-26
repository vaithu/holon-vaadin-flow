package com.holonplatform.workflow.core.model;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.core.beans.Ignore;
import com.holonplatform.workflow.api.DocumentWorkflow;

import jakarta.persistence.Column;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Abstract base class app-specific documents (Order, Invoice, PurchaseOrder,
 * ReturnRequest, ...) extend to participate in the workflow engine.
 * <p>
 * Apps add their own domain fields on the subclass and declare their own
 * {@code @Entity}/{@code @Table}; the workflow columns below are mapped once,
 * here, for every subclass.
 * <p>
 * The mapping is deliberately expressed twice, exactly as elsewhere in this
 * project: the JPA annotations describe the relational shape to the provider,
 * while {@link Identifier} and {@link Ignore} describe it to the Holon
 * {@code BeanIntrospector}, which is what the Datastore-backed repositories in
 * {@code core.persistence.datastore} query through. Keeping both in the class
 * means there is a single source of truth and no app-supplied {@code orm.xml}
 * to drift out of sync.
 * <p>
 * Only {@code jakarta.persistence-api} is required at compile time; nothing here
 * needs a JPA provider, so the engine still runs on any Holon Datastore.
 * <p>
 * {@code documentType} is resolved from the concrete class on construction (see
 * {@link WorkflowDocuments}), so subclasses never have to set it — and cannot
 * accidentally disagree with the definition the Spring Boot starter publishes.
 */
@MappedSuperclass
public abstract class WorkflowDocument implements DocumentWorkflow {

    @Id
    @Identifier
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "document_type", nullable = false, length = 64)
    private String documentType = WorkflowDocuments.documentTypeOf(getClass());

    @Column(name = "document_number", length = 64)
    private String documentNumber;

    @Column(name = "title")
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 32)
    private WorkflowState state = WorkflowState.DRAFT;

    @Column(name = "amount", precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_by", length = 64)
    private String createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** Name of the current stage when the document is in a multi-stage approval flow; null otherwise. */
    @Column(name = "current_stage", length = 64)
    private String currentStage;

    /**
     * The version of the {@code WorkflowDefinition} this document is bound
     * to. Set on first submit; never changes. A republish that bumps the
     * definition version does NOT change the version of an in-flight
     * document — the document keeps using the rules it started with.
     * Null for documents that have never been submitted.
     */
    @Column(name = "pinned_definition_version")
    private Long pinnedDefinitionVersion;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /**
     * Transient, in-memory only: excluded from both the JPA mapping and Holon
     * bean introspection because it has no setter and no column. Persist it
     * per-entity with {@code @ElementCollection} if you need it stored.
     */
    @Transient
    @Ignore
    private final Map<String, Object> metadata = new HashMap<>();

    @Override
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    @Override
    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    @Override
    public String getDocumentType() {
        return documentType;
    }

    /**
     * Overrides the identifier resolved from the class. Applications normally
     * never call this: the value is set on construction from
     * {@link WorkflowDocuments#documentTypeOf(Class)}, which is the same
     * resolution the Spring Boot starter uses when it publishes the workflow
     * definition. Setting a different value here means the engine will not find
     * the document's definition.
     */
    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    @Override
    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    @Override
    public WorkflowState getState() {
        return state;
    }

    @Override
    public void setState(WorkflowState state) {
        this.state = state;
    }

    @Override
    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    @Override
    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    @Override
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    /** Name of the current approval stage (null when the document is not in a multi-stage flow). */
    public String getCurrentStage() {
        return currentStage;
    }

    public void setCurrentStage(String currentStage) {
        this.currentStage = currentStage;
    }

    /** The version of the {@code WorkflowDefinition} this document is bound to; null until first submit. */
    public Long getPinnedDefinitionVersion() {
        return pinnedDefinitionVersion;
    }

    public void setPinnedDefinitionVersion(Long pinnedDefinitionVersion) {
        this.pinnedDefinitionVersion = pinnedDefinitionVersion;
    }

    /** Optimistic-lock counter; mapped as the JPA version attribute so concurrent updates fail instead of overwriting. */
    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void putMetadata(String key, Object value) {
        metadata.put(key, value);
    }
}

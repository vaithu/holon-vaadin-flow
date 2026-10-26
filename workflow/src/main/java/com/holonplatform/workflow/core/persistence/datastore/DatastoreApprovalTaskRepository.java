package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.ApproverIdentity;
import com.holonplatform.workflow.core.persistence.ApprovalTaskRepository;
import com.holonplatform.workflow.exception.UnauthorizedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Holon {@link Datastore}-backed {@link ApprovalTaskRepository}. Every query
 * carries the tenant; ids are checked against it too.
 */
public class DatastoreApprovalTaskRepository implements ApprovalTaskRepository {

    private static final PathProperty<String> ID = PathProperty.create("id", String.class);
    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<String> DOCUMENT_ID = PathProperty.create("documentId", String.class);
    private static final PathProperty<String> ASSIGNED_TO = PathProperty.create("assignedTo", String.class);
    private static final PathProperty<String> ASSIGNED_ROLE = PathProperty.create("assignedRole", String.class);
    private static final PathProperty<String> ASSIGNED_DEPARTMENT =
            PathProperty.create("assignedDepartment", String.class);
    private static final PathProperty<ApprovalTask.Status> STATUS =
            PathProperty.create("status", ApprovalTask.Status.class);
    private static final PathProperty<LocalDateTime> CREATED_AT =
            PathProperty.create("createdAt", LocalDateTime.class);
    private static final PathProperty<LocalDateTime> DUE_AT =
            PathProperty.create("dueAt", LocalDateTime.class);
    private static final PathProperty<String> ESCALATE_TO_ROLE =
            PathProperty.create("escalateToRole", String.class);

    private static final QuerySort DEFAULT_SORT = QuerySort.of(CREATED_AT.asc(), ID.asc());

    private final BeanDatastoreHelper<ApprovalTaskEntity> tasks;

    public DatastoreApprovalTaskRepository(Datastore datastore) {
        this.tasks = BeanDatastoreHelper.of(datastore, ApprovalTaskEntity.class);
    }

    @Override
    public ApprovalTask save(ApprovalTask task) {
        if (task.getTenantId() == null || task.getId() == null) {
            throw new IllegalArgumentException("task.tenantId and task.id must be set");
        }
        Optional<ApprovalTaskEntity> existing = tasks.findOne(ID.eq(task.getId()));
        if (existing.isPresent() && !existing.get().getTenantId().equals(task.getTenantId())) {
            throw new UnauthorizedException("Task " + task.getId() + " belongs to another tenant");
        }
        try {
            ApprovalTaskEntity row = ApprovalTaskEntity.from(task);
            ApprovalTaskEntity saved = existing.isEmpty()
                    ? tasks.insert(row).getResult().orElse(row)
                    : tasks.update(row).getResult().orElse(row);
            task.setVersion(saved.getVersion());
            return task;
        } catch (RuntimeException e) {
            throw DatastoreSupport.translate(e,
                    "Approval task " + task.getId() + " was changed by someone else; reload and retry");
        }
    }

    @Override
    public Optional<ApprovalTask> findById(String tenantId, String taskId) {
        if (tenantId == null || taskId == null) {
            return Optional.empty();
        }
        return tasks.findOne(ID.eq(taskId).and(TENANT_ID.eq(tenantId))).map(ApprovalTaskEntity::toModel);
    }

    @Override
    public List<ApprovalTask> findByDocumentId(String tenantId, String documentId) {
        return find(TENANT_ID.eq(tenantId).and(DOCUMENT_ID.eq(documentId)));
    }

    @Override
    public List<ApprovalTask> findPendingTasks(String tenantId, ApproverIdentity identity) {
        QueryFilter assignment = ASSIGNED_TO.eq(identity.userId());
        if (!identity.roles().isEmpty()) {
            assignment = assignment.or(ASSIGNED_ROLE.in(identity.roles()));
        }
        if (identity.department() != null) {
            assignment = assignment.or(ASSIGNED_DEPARTMENT.eq(identity.department()));
        }
        return find(TENANT_ID.eq(tenantId)
                .and(STATUS.eq(ApprovalTask.Status.PENDING))
                .and(assignment));
    }

    @Override
    public List<ApprovalTask> findOverdue(String tenantId, LocalDateTime now) {
        return find(TENANT_ID.eq(tenantId)
                .and(STATUS.eq(ApprovalTask.Status.PENDING))
                .and(ESCALATE_TO_ROLE.isNotNull())
                .and(DUE_AT.isNotNull())
                .and(DUE_AT.loe(now)));
    }

    @Override
    public void delete(String tenantId, String taskId) {
        tasks.findOne(ID.eq(taskId).and(TENANT_ID.eq(tenantId))).ifPresent(tasks::delete);
    }

    private List<ApprovalTask> find(QueryFilter filter) {
        try (Stream<ApprovalTaskEntity> s = tasks.findAll(filter, DEFAULT_SORT)) {
            return s.map(ApprovalTaskEntity::toModel).toList();
        }
    }
}

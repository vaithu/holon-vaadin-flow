package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.workflow.api.DocumentNumberGenerator;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.exception.UnauthorizedException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Reference {@link WorkflowRepository} implementation backed by the Holon
 * {@link Datastore} API, through {@link BeanDatastoreHelper} — no manual
 * {@code PropertyBox} conversions and no store-specific query language, so the
 * same implementation works over the JPA Datastore, the JDBC Datastore or any
 * other Holon Datastore.
 *
 * <p>What it guarantees:
 * <ul>
 *   <li>ids are generated here (a UUID, so unique across tenants), as are
 *       {@code createdAt} and, if a {@link DocumentNumberGenerator} is
 *       supplied, the document number;</li>
 *   <li>every read filters by tenant, and {@link #save} refuses to overwrite a
 *       row that belongs to another tenant;</li>
 *   <li>a concurrent modification surfaces as
 *       {@link com.holonplatform.workflow.exception.WorkflowConcurrencyException}
 *       (needs the {@code version} attribute mapped as the optimistic-lock
 *       attribute, which {@link com.holonplatform.workflow.core.model.WorkflowDocument}
 *       declares with {@code @Version}).</li>
 * </ul>
 *
 * <p>Apps subclass it with their concrete document type:
 * <pre>{@code
 * @Entity(name = "order")   // must be the lower-cased simple class name
 * @Table(name = "orders")
 * public class Order extends WorkflowDocument { ... }
 *
 * public class OrderWorkflowRepository extends DatastoreWorkflowRepository<Order> {
 *     public OrderWorkflowRepository(Datastore datastore) { super(datastore, Order.class); }
 * }
 * }</pre>
 *
 * <p><strong>Naming rule.</strong> Holon derives the {@code DataTarget} of a bean
 * from its lower-cased simple class name, and the JPA Datastore resolves that
 * target against the JPA <em>entity</em> name. Declaring
 * {@code @Entity(name = "<lowercased simple class name>")} is therefore required
 * — the same convention the {@code holon-vaadin-flow-chat} entities follow. The
 * {@code @Table} name is free to differ.
 *
 * @param <T> the app's concrete document type
 */
public class DatastoreWorkflowRepository<T extends WorkflowDocument> implements WorkflowRepository<T> {

    protected static final PathProperty<String> ID = PathProperty.create("id", String.class);
    protected static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    protected static final PathProperty<String> CREATED_BY = PathProperty.create("createdBy", String.class);
    protected static final PathProperty<LocalDateTime> CREATED_AT =
            PathProperty.create("createdAt", LocalDateTime.class);
    protected static final PathProperty<WorkflowState> STATE =
            PathProperty.create("state", WorkflowState.class);

    /** Stable listing order: creation time, then id to break ties. */
    protected static final QuerySort DEFAULT_SORT = QuerySort.of(CREATED_AT.asc(), ID.asc());

    protected final BeanDatastoreHelper<T> helper;
    protected final Class<T> entityType;
    private final DocumentNumberGenerator numberGenerator;
    private final Clock clock;

    public DatastoreWorkflowRepository(Datastore datastore, Class<T> entityType) {
        this(datastore, entityType, null, Clock.systemDefaultZone());
    }

    public DatastoreWorkflowRepository(Datastore datastore, Class<T> entityType,
                                       DocumentNumberGenerator numberGenerator, Clock clock) {
        this.helper = BeanDatastoreHelper.of(datastore, entityType);
        this.entityType = entityType;
        this.numberGenerator = numberGenerator;
        this.clock = clock;
    }

    @Override
    public Class<T> entityType() {
        return entityType;
    }

    @Override
    public T save(T document) {
        if (document.getTenantId() == null || document.getTenantId().isBlank()) {
            throw new IllegalArgumentException("document.tenantId must be set");
        }
        Optional<T> existing = document.getId() == null
                ? Optional.empty()
                : helper.findOne(ID.eq(document.getId()));
        if (existing.isPresent() && !existing.get().getTenantId().equals(document.getTenantId())) {
            throw new UnauthorizedException("Document " + document.getId() + " belongs to another tenant");
        }
        try {
            if (existing.isEmpty()) {
                initializeNew(document);
                helper.insert(document);
                return document;
            }
            T saved = helper.update(document).getResult().orElse(document);
            // keep the caller's copy current so a subsequent save uses the new version
            document.setVersion(saved.getVersion());
            return saved;
        } catch (RuntimeException e) {
            throw DatastoreSupport.translate(e,
                    "Document " + document.getId() + " was modified by someone else; reload and retry");
        }
    }

    private void initializeNew(T document) {
        if (document.getId() == null) {
            document.setId(UUID.randomUUID().toString());
        }
        if (document.getCreatedAt() == null) {
            document.setCreatedAt(LocalDateTime.now(clock));
        }
        if (document.getDocumentNumber() == null && numberGenerator != null) {
            document.setDocumentNumber(numberGenerator.next(document.getTenantId(), document.getDocumentType()));
        }
    }

    @Override
    public Optional<T> findById(String tenantId, String documentId) {
        if (tenantId == null || documentId == null) {
            return Optional.empty();
        }
        return helper.findOne(ID.eq(documentId).and(TENANT_ID.eq(tenantId)));
    }

    @Override
    public List<T> findByTenantId(String tenantId) {
        return collect(helper.findAll(TENANT_ID.eq(tenantId), DEFAULT_SORT));
    }

    @Override
    public List<T> findByTenantIdAndState(String tenantId, WorkflowState state) {
        return collect(helper.findAll(TENANT_ID.eq(tenantId).and(STATE.eq(state)), DEFAULT_SORT));
    }

    @Override
    public List<T> findByTenantIdAndCreatedBy(String tenantId, String userId) {
        return collect(helper.findAll(TENANT_ID.eq(tenantId).and(CREATED_BY.eq(userId)), DEFAULT_SORT));
    }

    @Override
    public void delete(String tenantId, String documentId) {
        findById(tenantId, documentId).ifPresent(helper::delete);
    }

    private static <E> List<E> collect(Stream<E> stream) {
        try (Stream<E> s = stream) {
            return s.toList();
        }
    }
}

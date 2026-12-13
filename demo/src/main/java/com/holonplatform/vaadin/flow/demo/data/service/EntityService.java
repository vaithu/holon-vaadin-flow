package com.holonplatform.vaadin.flow.demo.data.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.springframework.beans.BeanWrapperImpl;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.core.query.QuerySort.CompositeQuerySort;
import com.holonplatform.core.query.QuerySort.PathQuerySort;
import com.holonplatform.core.query.QuerySort.SortDirection;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Base of a Datastore-backed entity service: the paged, filterable reads that {@link EntityListBuilder} needs, the
 * point lookups of a detail screen and saving. A concrete service declares only what is specific to its entity: how
 * the search text matches ({@link #search(String)}), the default order ({@link #defaultSort()}), what is derived
 * before saving ({@link #beforeSave(Object)}) and its own queries.
 * <p>
 * Reads run in a read-only transaction, which the subclass inherits from this class.
 * </p>
 *
 * @param <T> the entity type, with a {@code Long id} property
 */
@Transactional(readOnly = true)
public abstract class EntityService<T> implements EntityListBuilder.DataSource<T> {

    /** The identifier of every entity served. */
    public static final PathProperty<Long> ID = PathProperty.create("id", Long.class);

    /** For the queries of a subclass. */
    protected final Datastore datastore;

    @PersistenceContext
    private EntityManager entityManager;

    private final Class<T> type;
    private final DataTarget<?> target;

    /**
     * @param datastore the datastore
     * @param type      the entity class
     * @param target    the data target of the entity
     */
    protected EntityService(Datastore datastore, Class<T> type, DataTarget<?> target) {
        this.datastore = Objects.requireNonNull(datastore, "datastore must not be null");
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.target = Objects.requireNonNull(target, "target must not be null");
    }

    /**
     * @return the order used when the list asks for none
     */
    protected abstract QuerySort defaultSort();

    /**
     * @param text the non-blank search text
     * @return the filter that matches the text, e.g. over the name and the number
     */
    protected abstract QueryFilter search(String text);

    /**
     * Fills in or derives values just before an entity is saved. Does nothing by default.
     * @param entity the entity about to be saved
     */
    protected void beforeSave(T entity) {
    }

    @Override
    public Stream<T> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        var query = datastore.query(target).restrict(limit, offset).sort(withTieBreak(sort));
        QueryFilter combined = combine(text, filter);
        if (combined != null) {
            query = query.filter(combined);
        }
        return query.stream(BeanProjection.of(type)).toList().stream();
    }

    /**
     * One indexed {@code COUNT} of the rows that come before the entity in the list's order: no rows are read, so the
     * cost does not depend on the size of the list. Needs an index on the sort columns to stay cheap.
     */
    @Override
    public Integer positionOf(T item, String text, QueryFilter filter, QuerySort sort) {
        List<PathQuerySort<?>> keys = new ArrayList<>();
        flatten(withTieBreak(sort), keys);
        BeanWrapperImpl bean = new BeanWrapperImpl(item);
        QueryFilter before = null;
        QueryFilter equalSoFar = null;
        for (PathQuerySort<?> key : keys) {
            Object value = bean.getPropertyValue(key.getPath().getName());
            if (value == null) {
                return null;
            }
            @SuppressWarnings("unchecked")
            PathProperty<Object> column = PathProperty.create(key.getPath().getName(), (Class<Object>) value.getClass());
            QueryFilter ahead = key.getDirection() == SortDirection.ASCENDING ? column.lt(value) : column.gt(value);
            QueryFilter term = equalSoFar == null ? ahead : equalSoFar.and(ahead);
            before = before == null ? term : before.or(term);
            QueryFilter same = column.eq(value);
            equalSoFar = equalSoFar == null ? same : equalSoFar.and(same);
        }
        QueryFilter combined = combine(text, filter);
        long index = count(combined == null ? before : combined.and(before));
        return (int) Math.min(index, Integer.MAX_VALUE);
    }

    /** The order made total by the id, so paging and {@link #positionOf} agree on rows that tie. */
    private QuerySort withTieBreak(QuerySort sort) {
        QuerySort effective = sort != null ? sort : defaultSort();
        List<PathQuerySort<?>> keys = new ArrayList<>();
        flatten(effective, keys);
        boolean hasId = keys.stream().anyMatch(k -> ID.getName().equals(k.getPath().getName()));
        return hasId ? effective : effective.and(ID.asc());
    }

    private static void flatten(QuerySort sort, List<PathQuerySort<?>> out) {
        if (sort instanceof CompositeQuerySort composite) {
            composite.getComposition().forEach(s -> flatten(s, out));
        } else if (sort instanceof PathQuerySort<?> path) {
            out.add(path);
        }
    }

    /**
     * The row count of a filter. The count of no filter is kept for a few seconds, because a list shows the total in
     * its header, its KPI cards and its pager; a save clears it.
     */
    @Override
    public long count(QueryFilter filter) {
        if (filter == null) {
            return cached("count:*", () -> countNow(null));
        }
        return countNow(filter);
    }

    /**
     * A count the list shows on every load (a KPI card, a summary), kept for a few seconds and shared by every
     * session, so ten thousand users opening the list cost one query a few seconds, not one each.
     * @param key    names the count within this service
     * @param filter what to count
     */
    public long count(String key, QueryFilter filter) {
        return cached("count:" + key, () -> countNow(filter));
    }

    /**
     * Keeps a figure read from the database, e.g. a sum, for a few seconds. A save, which commits first, discards
     * every kept figure of this service.
     * @param key    names the figure within this service
     * @param loader reads the figure
     */
    @SuppressWarnings("unchecked")
    protected final <V> V cached(String key, Supplier<V> loader) {
        long now = System.nanoTime();
        Kept kept = keptFigures.get(key);
        if (kept != null && now - kept.at < KEEP_NANOS) {
            return (V) kept.value;
        }
        V value = loader.get();
        keptFigures.put(key, new Kept(value, now));
        return value;
    }

    /** Discards the kept figures; call after a change that bypasses {@link #save(Object)}. */
    protected final void discardKeptFigures() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    keptFigures.clear();
                }
            });
        } else {
            keptFigures.clear();
        }
    }

    /** The exact row count of a filter, for what must never see a kept figure, such as numbering. */
    protected final long countNow(QueryFilter filter) {
        var query = datastore.query(target);
        if (filter != null) {
            query = query.filter(filter);
        }
        return query.count();
    }

    private static final long KEEP_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final Map<String, Kept> keptFigures = new ConcurrentHashMap<>();

    private record Kept(Object value, long at) {
    }

    /**
     * @param id the identifier
     * @return the entity, if there is one
     */
    public Optional<T> findById(Long id) {
        return datastore.query(target).filter(ID.eq(id)).restrict(1, 0).stream(BeanProjection.of(type)).findFirst();
    }

    /**
     * @return the first entity in the default order, the one a detail screen shows when none is asked for
     */
    public Optional<T> findFirst() {
        return datastore.query(target).sort(defaultSort()).restrict(1, 0).stream(BeanProjection.of(type))
                .findFirst();
    }

    /**
     * Saves an entity, new or changed, after {@link #beforeSave(Object)}. The caller must hold
     * {@code <resource>:CREATE} or {@code <resource>:UPDATE} in the application's
     * {@link AccessPolicy#current() policy}, whatever the UI showed.
     * @param entity the entity
     * @return the saved entity
     * @throws SecurityException when the caller lacks the permission
     */
    @Transactional
    public T save(T entity) {
        AccessPolicy.current().require(AccessPolicy.key(resource(), isNew(entity) ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        beforeSave(entity);
        discardKeptFigures();
        return entityManager.merge(entity);
    }

    /** @return the name the permissions of this entity use; matches {@code EntityFormDefinition.resource()} */
    protected String resource() {
        return type.getSimpleName().toLowerCase(java.util.Locale.ROOT);
    }

    private boolean isNew(T entity) {
        BeanWrapperImpl bean = new BeanWrapperImpl(entity);
        return bean.isReadableProperty("id") && bean.getPropertyValue("id") == null;
    }

    /** For the operations of a subclass that change a stored entity. */
    protected final EntityManager entityManager() {
        return entityManager;
    }

    private QueryFilter combine(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter search = search(text);
        return filter == null ? search : search.and(filter);
    }
}

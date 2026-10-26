package com.iyensoft.vaadin.flow.io.engine;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Supplies the rows an export writes, a page at a time.
 *
 * <p>
 * Paging is what keeps an export of a large table from loading the whole table into memory: the
 * exporter pulls one batch, streams it to the file, and discards it before asking for the next.
 * </p>
 *
 * @since 12.0.1
 */
public interface RowSource extends Serializable {

	/**
	 * Count the rows that will be exported, so progress can be determinate.
	 *
	 * @return the total row count, or {@code -1} if it cannot be determined cheaply
	 */
	long count();

	/**
	 * Fetch one page of rows.
	 *
	 * @param offset the zero-based index of the first row to return
	 * @param limit the maximum number of rows to return
	 * @return the page; an empty list ends the export
	 */
	List<PropertyBox> fetch(int offset, int limit);

	/**
	 * Create a source that queries a datastore, optionally filtered and sorted.
	 *
	 * @param datastore the datastore to query
	 * @param schema the schema defining the target and the exported properties
	 * @param filter the filter to apply, or {@code null} for all rows
	 * @param sort the sort to apply, or {@code null}; a stable sort is strongly recommended,
	 *        because paging an unsorted query can repeat or skip rows
	 * @return the row source
	 */
	static RowSource query(Datastore datastore, ImportSchema schema, QueryFilter filter, QuerySort sort) {
		Objects.requireNonNull(datastore, "Datastore must not be null");
		Objects.requireNonNull(schema, "Import schema must not be null");
		return new RowSource() {

			private static final long serialVersionUID = 1L;

			@Override
			public long count() {
				try {
					return buildQuery().count();
				} catch (RuntimeException e) {
					return -1;
				}
			}

			@Override
			public List<PropertyBox> fetch(int offset, int limit) {
				return buildQuery().restrict(limit, offset).list(schema.getPropertySet());
			}

			private com.holonplatform.core.query.Query buildQuery() {
				com.holonplatform.core.query.Query query = datastore.query(schema.getTarget());
				if (filter != null) {
					query = query.filter(filter);
				}
				if (sort != null) {
					query = query.sort(sort);
				}
				return query;
			}
		};
	}

	/**
	 * Create a source over rows already in memory, such as the current grid selection.
	 *
	 * @param rows the rows to export
	 * @return the row source
	 */
	static RowSource of(List<PropertyBox> rows) {
		final List<PropertyBox> snapshot = List.copyOf(rows);
		return new RowSource() {

			private static final long serialVersionUID = 1L;

			@Override
			public long count() {
				return snapshot.size();
			}

			@Override
			public List<PropertyBox> fetch(int offset, int limit) {
				if (offset >= snapshot.size()) {
					return List.of();
				}
				return snapshot.subList(offset, Math.min(snapshot.size(), offset + limit));
			}
		};
	}

}

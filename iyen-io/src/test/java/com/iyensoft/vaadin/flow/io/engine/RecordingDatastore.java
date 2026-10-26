package com.iyensoft.vaadin.flow.io.engine;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.Datastore.OperationResult;
import com.holonplatform.core.datastore.Datastore.OperationType;
import com.holonplatform.core.datastore.bulk.BulkInsert;
import com.holonplatform.core.datastore.transaction.Transaction;
import com.holonplatform.core.datastore.transaction.TransactionConfiguration;
import com.holonplatform.core.datastore.transaction.Transactional;
import com.holonplatform.core.datastore.transaction.TransactionalOperation;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.property.PropertySet;

/**
 * A minimal in-memory stand-in for a {@link Datastore} that records what each transaction wrote
 * and whether it was committed or rolled back.
 *
 * <p>
 * This exists because the all-or-nothing guarantee cannot be asserted against a mock that merely
 * swallows calls: the test has to be able to tell the difference between "rows were handed to the
 * datastore" and "rows were actually kept".
 * </p>
 */
@SuppressWarnings({ "unchecked", "rawtypes" })
final class RecordingDatastore {

	private final ThreadLocal<List<PropertyBox>> staged = new ThreadLocal<>();
	private final List<PropertyBox> committed = new ArrayList<>();
	private final List<Integer> batchSizes = new ArrayList<>();
	private final Datastore datastore;

	private int transactionsStarted;
	private int rollbacks;
	private Predicate<PropertyBox> rejectRow = row -> false;

	RecordingDatastore() {
		this.datastore = mock(Datastore.class);
		// Transactional#withTransaction is a generic method, so it cannot be implemented by a lambda
		final Transactional transactional = new Transactional() {
			@Override
			public <R> R withTransaction(TransactionalOperation<R> operation, TransactionConfiguration config) {
				return runTransaction(operation);
			}
		};
		when(datastore.requireTransactional()).thenReturn(transactional);
		when(datastore.bulkInsert(any(DataTarget.class), any(PropertySet.class))).thenAnswer(i -> newBulkInsert());
	}

	Datastore datastore() {
		return datastore;
	}

	/** Make the datastore reject any row matching the predicate, as a real constraint would. */
	void rejectRowsWhere(Predicate<PropertyBox> predicate) {
		this.rejectRow = predicate;
	}

	List<PropertyBox> committedRows() {
		return committed;
	}

	List<Integer> batchSizes() {
		return batchSizes;
	}

	int transactionsStarted() {
		return transactionsStarted;
	}

	int rollbacks() {
		return rollbacks;
	}

	private <R> R runTransaction(TransactionalOperation<R> operation) {
		transactionsStarted++;
		final Tx tx = new Tx();
		final List<PropertyBox> rows = new ArrayList<>();
		staged.set(rows);
		try {
			final R result = operation.execute(tx);
			if (tx.rollbackOnly) {
				rollbacks++;
			} else {
				committed.addAll(rows);
			}
			return result;
		} catch (RuntimeException e) {
			rollbacks++;
			throw e;
		} finally {
			staged.remove();
		}
	}

	private BulkInsert newBulkInsert() {
		final BulkInsert insert = mock(BulkInsert.class);
		final List<PropertyBox> rows = new ArrayList<>();
		when(insert.add(any(Iterable.class))).thenAnswer(i -> {
			((Iterable<PropertyBox>) i.getArgument(0)).forEach(rows::add);
			return insert;
		});
		when(insert.execute()).thenAnswer(i -> {
			batchSizes.add(rows.size());
			for (PropertyBox row : rows) {
				if (rejectRow.test(row)) {
					throw new IllegalStateException("constraint violation");
				}
			}
			final List<PropertyBox> pending = staged.get();
			if (pending != null) {
				pending.addAll(rows);
			}
			return OperationResult.builder().type(OperationType.INSERT).affectedCount(rows.size()).build();
		});
		return insert;
	}

	private static final class Tx implements Transaction {

		private boolean rollbackOnly;
		private boolean completed;

		@Override
		public boolean commit() {
			completed = true;
			return !rollbackOnly;
		}

		@Override
		public void rollback() {
			rollbackOnly = true;
			completed = true;
		}

		@Override
		public void setRollbackOnly() {
			this.rollbackOnly = true;
		}

		@Override
		public boolean isRollbackOnly() {
			return rollbackOnly;
		}

		@Override
		public boolean isActive() {
			return !completed;
		}

		@Override
		public boolean isCompleted() {
			return completed;
		}

		@Override
		public boolean isNew() {
			return true;
		}
	}

}

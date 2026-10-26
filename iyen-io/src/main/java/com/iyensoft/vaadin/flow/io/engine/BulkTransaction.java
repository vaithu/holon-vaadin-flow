package com.iyensoft.vaadin.flow.io.engine;

import java.io.Serializable;
import java.util.Objects;
import java.util.function.Function;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.transaction.TransactionConfiguration;
import com.holonplatform.core.datastore.transaction.TransactionalOperation;

/**
 * The transaction boundary a bulk import runs inside.
 *
 * <p>
 * A bulk import is all or nothing, so every batch it writes must share one transaction that the
 * importer can mark for rollback. How that transaction is obtained depends on who owns it:
 * </p>
 *
 * <ul>
 * <li>a standalone {@link Datastore} manages its own transactions, so {@link #datastore(Datastore)}
 * is enough;</li>
 * <li>in a container such as Spring the {@code EntityManager} is shared and container-managed, and
 * asking the datastore to begin a transaction fails with <em>"Not allowed to create transaction on
 * shared EntityManager"</em>. Such applications supply their own implementation, typically one line
 * delegating to a {@code TransactionTemplate}.</li>
 * </ul>
 *
 * <p>
 * This keeps the module free of any dependency on a particular transaction manager while still
 * working correctly inside one.
 * </p>
 *
 * @since 12.0.1
 */
@FunctionalInterface
public interface BulkTransaction extends Serializable {

	/**
	 * Run the given work inside a transaction, committing when it returns normally and rolling
	 * back when it throws or when the work asks for it through {@link Handle#setRollbackOnly()}.
	 *
	 * @param <T> the result type
	 * @param work the work to run; never {@code null}
	 * @return whatever the work returned
	 */
	<T> T execute(Function<Handle, T> work);

	/**
	 * The handle a running import uses to veto the commit.
	 */
	interface Handle {

		/**
		 * Mark the current transaction so that it can only be rolled back.
		 */
		void setRollbackOnly();
	}

	/**
	 * A transaction owned by the datastore itself, for applications that do not run inside a
	 * transaction manager.
	 *
	 * @param datastore the datastore; must support transactions
	 * @return the datastore-managed transaction boundary
	 */
	static BulkTransaction datastore(Datastore datastore) {
		Objects.requireNonNull(datastore, "Datastore must not be null");
		return new DatastoreBulkTransaction(datastore);
	}

	/**
	 * {@link BulkTransaction} backed by the datastore's own transaction support.
	 */
	final class DatastoreBulkTransaction implements BulkTransaction {

		private static final long serialVersionUID = 1L;

		private final Datastore datastore;

		private DatastoreBulkTransaction(Datastore datastore) {
			this.datastore = datastore;
		}

		@Override
		public <T> T execute(Function<Handle, T> work) {
			Objects.requireNonNull(work, "Work must not be null");
			// typed explicitly so the R-returning overload is selected over the void one
			final TransactionalOperation<T> operation = transaction -> work.apply(transaction::setRollbackOnly);
			return datastore.requireTransactional().withTransaction(operation,
					TransactionConfiguration.withAutoCommit());
		}
	}
}

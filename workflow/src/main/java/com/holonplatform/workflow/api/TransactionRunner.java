package com.holonplatform.workflow.api;

import java.util.function.Supplier;

/**
 * Wraps one engine operation in a transaction. The engine publishes its
 * events only <em>after</em> {@link #execute} returns, i.e. after commit,
 * so listeners never hear about work that was rolled back.
 * <p>
 * Spring apps implement this with {@code TransactionTemplate::execute};
 * everything else can use {@link #NONE}.
 */
public interface TransactionRunner {

    <T> T execute(Supplier<T> work);

    /** No transaction: work simply runs. Only suitable for in-memory stores and tests. */
    TransactionRunner NONE = new TransactionRunner() {
        @Override
        public <T> T execute(Supplier<T> work) {
            return work.get();
        }
    };
}

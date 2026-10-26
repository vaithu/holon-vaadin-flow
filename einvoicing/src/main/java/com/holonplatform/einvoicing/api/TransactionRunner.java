package com.holonplatform.einvoicing.api;

import java.util.function.Supplier;

/**
 * Wraps the persistence writes of one engine operation in a transaction, so a
 * document save and its {@code SubmissionRecord} audit row commit atomically.
 * The outbound call to a profile's {@code SubmissionGateway} (network I/O) is
 * always performed <em>outside</em> this boundary, so a slow or failing
 * remote call never holds a database connection open.
 * <p>
 * Spring apps implement this with {@code TransactionTemplate::execute};
 * everything else can use {@link #NONE}. Mirrors the identically-shaped SPI
 * in {@code holon-workflow-engine}; kept local to this module so it has no
 * dependency on the workflow engine.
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

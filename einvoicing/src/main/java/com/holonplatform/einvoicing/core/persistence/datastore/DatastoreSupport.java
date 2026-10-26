package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.einvoicing.exception.ComplianceConcurrencyException;

/**
 * Shared helpers for the Holon {@code Datastore}-backed repository
 * implementations in this package.
 *
 * <p>The Datastore API reports failures as {@code DataAccessException}s that
 * wrap the underlying provider exception. Optimistic-lock conflicts therefore
 * arrive as a nested {@code jakarta.persistence.OptimisticLockException} (or
 * the Hibernate {@code StaleObjectStateException} / {@code StaleStateException}
 * equivalents). Those nested types are matched by name rather than by class
 * literal so that the engine keeps compiling and running without a JPA
 * provider on the classpath.
 */
final class DatastoreSupport {

    private static final String[] CONCURRENCY_MARKERS = {
            "OptimisticLockException",
            "OptimisticLockingFailureException",
            "StaleObjectStateException",
            "StaleStateException"
    };

    private static final String[] CONSTRAINT_MARKERS = {
            "ConstraintViolationException",
            "DataIntegrityViolationException",
            "DuplicateKeyException",
            "EntityExistsException",
            "SQLIntegrityConstraintViolationException"
    };

    private DatastoreSupport() {
    }

    /** True if {@code error} or any of its causes is an optimistic-lock failure. */
    static boolean isConcurrencyFailure(Throwable error) {
        return matches(error, CONCURRENCY_MARKERS);
    }

    /** True if {@code error} or any of its causes is a unique/foreign-key constraint violation. */
    static boolean isConstraintViolation(Throwable error) {
        return matches(error, CONSTRAINT_MARKERS);
    }

    /**
     * Rethrows {@code error} as a {@link ComplianceConcurrencyException} when it
     * is an optimistic-lock failure, otherwise rethrows it unchanged.
     *
     * @param error   the caught exception
     * @param message message for the translated exception
     * @return never returns normally; declared as {@code RuntimeException} so
     *         callers can write {@code throw translate(...)} and keep definite
     *         assignment analysis happy
     */
    static RuntimeException translate(RuntimeException error, String message) {
        if (isConcurrencyFailure(error)) {
            throw new ComplianceConcurrencyException(message, error);
        }
        throw error;
    }

    private static boolean matches(Throwable error, String[] markers) {
        for (Throwable t = error; t != null; t = t.getCause() == t ? null : t.getCause()) {
            String name = t.getClass().getName();
            for (String marker : markers) {
                if (name.endsWith(marker)) {
                    return true;
                }
            }
        }
        return false;
    }
}

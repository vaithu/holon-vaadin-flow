package com.iyensoft.vaadin.flow.components;

import java.util.Objects;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The single question every Iyen component asks: does the current user hold this permission? It is a port. The
 * framework owns no roles, rules or storage; the application installs the answer once, at startup, by delegating to
 * its own security (Spring Security, a tenant role service, ...), and the list, detail, form and line editor read it.
 * <pre>{@code
 * AccessPolicy.use(permission -> roleService.currentUserCan(permission));
 * }</pre>
 * A permission is {@code <resource>:<ACTION>} with the actions {@link #CREATE}, {@link #READ}, {@link #UPDATE},
 * {@link #DELETE}, {@link #EXPORT} and {@link #EXECUTE}, see {@link #key(String, String)}. Entity screens ask for
 * {@code <resource>:CREATE} and {@code <resource>:UPDATE}, see {@link EntityFormDefinition#resource(String)}.
 * <ul>
 * <li>No permission required (a {@code null} permission): permitted by {@link #require(String)} and by the guards.</li>
 * <li>The installed policy is asked every time and never cached here, so a revoked permission takes effect on the
 * next check.</li>
 * <li>An installed policy that throws denies; the failure is logged.</li>
 * </ul>
 * The UI only mirrors the rule: services must enforce it too, with {@link #require(String)} or the application
 * security's own annotation, so a bypassed UI still cannot change data. Until {@link #use(AccessPolicy)} is called
 * everything is permitted, so existing applications behave as before.
 *
 * @since 12.0.1
 */
@FunctionalInterface
public interface AccessPolicy {

    /** Create a record. */
    String CREATE = "CREATE";
    /** Read a record. */
    String READ = "READ";
    /** Change a record. */
    String UPDATE = "UPDATE";
    /** Delete a record. */
    String DELETE = "DELETE";
    /** Export records. */
    String EXPORT = "EXPORT";
    /** Run an operation. */
    String EXECUTE = "EXECUTE";

    /** The message of the {@link SecurityException} thrown by {@link #require(String)}. */
    String DENIED_MESSAGE = "You don't have permission to do this.";

    /**
     * @param permission the permission, never null
     * @return whether the current user holds it
     */
    boolean isPermitted(String permission);

    /**
     * @param permission the permission required, or {@code null} for none
     * @return whether the current user may proceed
     */
    default boolean permits(String permission) {
        return permission == null || isPermitted(permission);
    }

    /**
     * Enforces a permission where the work is done, typically a service method. The exception message is safe to
     * show to the user; the permission name is only logged.
     * @param permission the permission required, or {@code null} for none
     * @throws SecurityException when the current user does not hold it
     */
    default void require(String permission) {
        if (!permits(permission)) {
            LoggerHolder.LOGGER.warn("Access denied, missing permission '{}'", permission);
            throw new SecurityException(DENIED_MESSAGE);
        }
    }

    /**
     * @return this policy as a plain predicate, for APIs that take one
     */
    default Predicate<String> asPredicate() {
        return this::permits;
    }

    /**
     * @param resource the resource, e.g. {@code customers}
     * @param action   one of the action constants, e.g. {@link #CREATE}
     * @return the permission {@code resource:ACTION}
     */
    static String key(String resource, String action) {
        return resource + ":" + action;
    }

    /**
     * @return a policy that denies anything that requires a permission
     */
    static AccessPolicy none() {
        return permission -> false;
    }

    /**
     * @return a policy that permits everything
     */
    static AccessPolicy allowAll() {
        return Holder.ALLOW_ALL;
    }

    /**
     * @param permitted whether the current user holds a permission
     * @return the policy
     */
    static AccessPolicy of(Predicate<String> permitted) {
        Objects.requireNonNull(permitted, "permitted must not be null");
        return permitted::test;
    }

    /**
     * @return the policy every component reads: {@link #allowAll()} until {@link #use(AccessPolicy)} is called
     */
    static AccessPolicy current() {
        return Holder.current;
    }

    /**
     * Sets the policy every component reads. Call it once at startup. A policy that throws is treated as a denial.
     * @param policy the policy, or null to return to {@link #allowAll()}
     */
    static void use(AccessPolicy policy) {
        Holder.current = policy == null ? Holder.ALLOW_ALL : safe(policy);
    }

    private static AccessPolicy safe(AccessPolicy policy) {
        return permission -> {
            try {
                return policy.isPermitted(permission);
            } catch (RuntimeException e) {
                LoggerHolder.LOGGER.warn("Access check for '{}' failed, denying", permission, e);
                return false;
            }
        };
    }

    /** Holds the installed policy; interfaces cannot have private static fields. */
    final class Holder {
        private static final AccessPolicy ALLOW_ALL = permission -> true;
        private static volatile AccessPolicy current = ALLOW_ALL;

        private Holder() {
        }
    }

    /** Holds the logger. */
    final class LoggerHolder {
        private static final Logger LOGGER = LoggerFactory.getLogger(AccessPolicy.class);

        private LoggerHolder() {
        }
    }
}
package com.iyensoft.vaadin.flow.components;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AccessPolicyTest {

    @AfterEach
    void reset() {
        AccessPolicy.use(null);
    }

    @Test
    void noPermissionRequiredIsAlwaysPermitted() {
        assertTrue(AccessPolicy.none().permits(null));
        assertTrue(AccessPolicy.of(p -> false).permits(null));
    }

    @Test
    void requiredPermissionWithoutPredicateIsDenied() {
        assertFalse(AccessPolicy.none().permits("x:UPDATE"));
    }

    @Test
    void predicateIsAskedEveryTime() {
        boolean[] allowed = { true };
        AccessPolicy policy = AccessPolicy.of(p -> allowed[0]);
        assertTrue(policy.permits("x:UPDATE"));
        allowed[0] = false;
        assertFalse(policy.permits("x:UPDATE"));
    }

    @Test
    void allowAllPermitsEverything() {
        assertTrue(AccessPolicy.allowAll().permits("anything"));
    }

    @Test
    void applicationPolicyIsAllowAllUntilSet() {
        assertSame(AccessPolicy.allowAll(), AccessPolicy.current());
        AccessPolicy own = AccessPolicy.of(p -> false);
        AccessPolicy.use(own);
        assertFalse(AccessPolicy.current().permits("x:UPDATE"));
        AccessPolicy.use(null);
        assertSame(AccessPolicy.allowAll(), AccessPolicy.current());
    }

    @Test
    void requireThrowsWhenDenied() {
        AccessPolicy policy = AccessPolicy.of("x:UPDATE"::equals);
        policy.require("x:UPDATE");
        policy.require(null);
        assertThrows(SecurityException.class, () -> policy.require("x:CREATE"));
    }

    @Test
    void throwingPredicateDeniesAndMessageHidesThePermission() {
        AccessPolicy.use(AccessPolicy.of(p -> {
            throw new IllegalStateException("no user");
        }));
        AccessPolicy policy = AccessPolicy.current();
        assertFalse(policy.permits("x:UPDATE"));
        SecurityException e = assertThrows(SecurityException.class, () -> policy.require("x:UPDATE"));
        assertFalse(e.getMessage().contains("x:UPDATE"));
    }

    @Test
    void formAsksTheApplicationPolicyByConvention() {
        AccessPolicy.use(AccessPolicy.of("object:UPDATE"::equals));
        EntityFormDefinition<Object> form = EntityFormDefinition.of(Object.class, Object::new, f -> {
        });
        assertTrue(form.mayEdit());
        assertFalse(form.mayCreate());
    }
}

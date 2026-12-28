package com.holonplatform.vaadin.flow.demo.data.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.holonplatform.vaadin.flow.demo.data.entity.Driver;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/** The service, not the UI, enforces {@code drivers:create} and {@code drivers:update}. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class TestDriverServiceAccess {

    @Autowired
    DriverService service;

    @AfterEach
    void resetPolicy() {
        AccessPolicy.use(null);
    }

    @Test
    void deniedUserCannotCreateOrUpdate() {
        AccessPolicy.use(AccessPolicy.of(permission -> false));
        assertThrows(SecurityException.class, () -> service.save(new Driver()));
        Driver existing = service.findFirst().orElseThrow();
        assertThrows(SecurityException.class, () -> service.save(existing));
    }

    @Test
    void userWithUpdateOnlyCannotCreate() {
        AccessPolicy.use(AccessPolicy.of(permission -> permission.equals(AccessPolicy.key("drivers", AccessPolicy.UPDATE))));
        assertThrows(SecurityException.class, () -> service.save(new Driver()));
        Driver existing = service.findFirst().orElseThrow();
        assertDoesNotThrow(() -> service.save(existing));
    }
}

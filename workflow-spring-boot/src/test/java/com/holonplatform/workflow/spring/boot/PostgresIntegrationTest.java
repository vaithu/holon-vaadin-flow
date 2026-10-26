package com.holonplatform.workflow.spring.boot;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreWorkflowRepository;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Repository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Integration test against a real PostgreSQL database, spun up by
 * Testcontainers. Run with {@code -Dspring.profiles.active=postgres
 * -Dpostgres.tests=true} and a Docker daemon on the test host.
 *
 * <p>The {@code -Dpostgres.tests=true} flag is required so the test is
 * skipped in environments without Docker (CI runners that don't have it,
 * local dev on Windows without WSL2, etc.). The H2 test in
 * {@link StarterTest} is the default and always runs.
 *
 * <p>This is the same wiring as the H2 {@link StarterTest} but exercises
 * the engine's DDL on a real Postgres. It exists to catch the gaps that
 * H2 hides (Hibernate dialect differences, BIGSERIAL semantics, the
 * unique constraint on {@code wf_definition (tenant_id, document_type,
 * definition_version)}, etc.).
 */
@SpringBootTest(classes = PostgresIntegrationTest.App.class)
@ActiveProfiles("postgres")
@Testcontainers
@EnabledIfSystemProperty(named = "postgres.tests", matches = "true")
class PostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("holon")
            .withUsername("holon")
            .withPassword("holon");

    @SpringBootApplication
    @EnableTransactionManagement
    @EntityScan(basePackages = {
            "com.holonplatform.workflow.core.persistence.datastore",
            "com.holonplatform.workflow.spring.boot"
    })
    static class App {

        @Bean
        public ApproverDirectory approverDirectory() {
            return new ApproverDirectory() {
                @Override
                public Set<String> rolesOf(String tenantId, String userId) {
                    if ("manager".equals(userId)) return Set.of("manager");
                    return Set.of();
                }
            };
        }

        @Bean
        OrderRepository orderRepository(Datastore datastore) {
            return new OrderRepository(datastore);
        }
    }

    @Entity(name = "pgorder")
    @Table(name = "pg_orders")
    @com.holonplatform.workflow.annotation.RequiresApproval(amountThreshold = 10000, approverRole = "manager")
    public static class PgOrder extends WorkflowDocument {
        public PgOrder() {}
        public PgOrder(String tenant, String creator) {
            setTenantId(tenant);
            setDocumentType("order");
            setAmount(new BigDecimal("12500"));
            setCreatedBy(creator);
        }
    }

    @Repository
    public static class OrderRepository extends DatastoreWorkflowRepository<PgOrder> {
        public OrderRepository(Datastore datastore) {
            super(datastore, PgOrder.class);
        }
    }

    @Autowired WorkflowAutoConfiguration.WorkflowEngines engines;
    @Autowired OrderRepository orderRepository;

    @Test
    void engineRunsEndToEndAgainstRealPostgres() {
        DefaultWorkflowEngine<?> engine = engines.all().get(0);
        assertNotNull(engine, "engine should be wired");

        PgOrder o = new PgOrder("default-tenant", "alice");
        orderRepository.save(o);

        engine.submitDocument("default-tenant", o.getId(), "alice");
        PgOrder reloaded = orderRepository.findById("default-tenant", o.getId()).orElseThrow();
        assertEquals(WorkflowState.PENDING_APPROVAL, reloaded.getState());
        // The pinned definition version was set on submit.
        assertNotNull(reloaded.getPinnedDefinitionVersion(),
                "submit should pin the document to a specific definition version");

        engine.approveDocument("default-tenant", o.getId(), "manager", "ok");
        reloaded = orderRepository.findById("default-tenant", o.getId()).orElseThrow();
        assertEquals(WorkflowState.APPROVED, reloaded.getState());
    }
}

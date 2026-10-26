package com.holonplatform.workflow.spring.boot;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.AuthorizationPolicy;
import com.holonplatform.workflow.core.engine.DefaultAuthorizationPolicy;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreWorkflowRepository;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Verifies the Spring Boot starter wires the engine correctly:
 * {@code @RequiresApproval} on an entity is published as a
 * {@link WorkflowDefinition}, the engine is built from the
 * {@link WorkflowRepository} bean, and a submit → approve round-trip
 * actually moves state — all of it through the Holon {@link Datastore},
 * never through a raw {@code EntityManager}.
 */
@SpringBootTest(classes = StarterTest.App.class)
class StarterTest {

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
                    if ("director".equals(userId)) return Set.of("director");
                    return Set.of();
                }
            };
        }

        @Bean
        OrderRepository orderRepository(Datastore datastore) {
            return new OrderRepository(datastore);
        }
    }

    @Entity(name = "order")
    @Table(name = "orders")
    @com.holonplatform.workflow.annotation.RequiresApproval(
            stages = {
                    @com.holonplatform.workflow.annotation.RequiresApproval.Stage(
                            amountThreshold = 10000, approverRole = "manager",
                            timeoutDays = 7, escalationRole = "director"),
                    @com.holonplatform.workflow.annotation.RequiresApproval.Stage(
                            approverRole = "director")
            })
    public static class Order extends WorkflowDocument {
        public Order() {}
        public Order(String tenant, String creator) {
            setTenantId(tenant);
            setDocumentType("order");
            setAmount(new BigDecimal("12500"));
            setCreatedBy(creator);
        }
    }

    @Repository
    public static class OrderRepository extends DatastoreWorkflowRepository<Order> {
        public OrderRepository(Datastore datastore) {
            super(datastore, Order.class);
        }
    }

    @Autowired WorkflowAutoConfiguration.WorkflowEngines engines;
    @Autowired AuthorizationPolicy policy;
    @Autowired OrderRepository orderRepository;

    private DefaultWorkflowEngine<?> engine() {
        return engines.all().get(0);
    }

    @Test
    void starterWiresEngineRepositoryAndPolicy() {
        assertNotNull(engines, "engine holder bean should be present");
        assertFalse(engines.all().isEmpty(), "at least one engine should be built");
        assertNotNull(policy, "default policy should be present");
        assertInstanceOf(DefaultAuthorizationPolicy.class, policy);
    }

    @Test
    @Transactional
    void starterWiresRequiresApprovalAnnotationIntoADefinition() {
        // The auto-config picked up the @RequiresApproval on Order and published a definition
        // for the default tenant ("default-tenant") with two stages.
        Order o = new Order("default-tenant", "alice");
        orderRepository.save(o);

        DefaultWorkflowEngine<?> engine = engine();
        // alice (creator) submits the order.
        engine.submitDocument("default-tenant", o.getId(), "alice");
        Order reloaded = orderRepository.findById("default-tenant", o.getId()).orElseThrow();
        assertEquals(WorkflowState.PENDING_APPROVAL, reloaded.getState());
        // First stage is "stage-1" (auto-generated by the starter from the annotation order).
        assertEquals("stage-1", reloaded.getCurrentStage(),
                "first stage's name is auto-generated by the starter from the annotation order");

        // manager (with role "manager") can approve — advances to "stage-2".
        engine.approveDocument("default-tenant", o.getId(), "manager", "ok");
        reloaded = orderRepository.findById("default-tenant", o.getId()).orElseThrow();
        assertEquals("stage-2", reloaded.getCurrentStage());

        // director approves — document closes.
        engine.approveDocument("default-tenant", o.getId(), "director", "ok");
        reloaded = orderRepository.findById("default-tenant", o.getId()).orElseThrow();
        assertEquals(WorkflowState.APPROVED, reloaded.getState());
    }
}

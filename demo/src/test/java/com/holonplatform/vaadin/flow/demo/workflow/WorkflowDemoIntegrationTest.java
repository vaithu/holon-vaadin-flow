package com.holonplatform.vaadin.flow.demo.workflow;

import com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig;
import com.holonplatform.vaadin.flow.demo.config.SecurityApproverDirectory;
import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.vaadin.flow.demo.data.service.ApprovalNotificationService;
import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreWorkflowRepository;
import com.holonplatform.workflow.core.timeline.TimelineService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.List;

import static com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig.DEMO_TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Validates the demo's workflow wiring end to end against H2: the repository
 * and engine the starter registers for {@link WorkflowOrder}, the
 * {@code @RequiresApproval} definition it publishes, the two-stage approval
 * round-trip, the audit trail and the event-listener notifications.
 *
 * <p>The context is deliberately narrow — it boots the workflow slice of the
 * demo rather than {@code DemoApplication}, so the test stays fast and does not
 * depend on Vaadin or on the AI assistant's Ollama server.
 */
@SpringBootTest(classes = WorkflowDemoIntegrationTest.TestApp.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:wfdemotest;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=never",
        "spring.main.web-application-type=none",
        // Vaadin's auto-configuration requires a WebApplicationContext and the Ollama
        // auto-configurations probe a local AI server on startup; neither belongs in
        // a non-web workflow test.
        "spring.autoconfigure.exclude="
                + "com.vaadin.flow.spring.SpringBootAutoConfiguration,"
                + "org.springframework.ai.model.ollama.autoconfigure.OllamaChatAutoConfiguration,"
                + "org.springframework.ai.model.ollama.autoconfigure.OllamaEmbeddingAutoConfiguration,"
                + "org.springframework.ai.model.ollama.autoconfigure.OllamaApiAutoConfiguration"
})
class WorkflowDemoIntegrationTest {

    /**
     * Minimal boot application: the workflow demo beans plus whatever the
     * {@code holon-workflow-spring-boot} and {@code holon-datastore-jpa-spring-boot}
     * auto-configurations contribute. Note that only the application's own
     * entity package is listed — the starter adds the engine's own entities.
     */
    @SpringBootApplication
    @Import({WorkflowDemoConfig.class, SecurityApproverDirectory.class})
    @EntityScan(basePackages = "com.holonplatform.vaadin.flow.demo.data.entity")
    static class TestApp {

        @Bean
        ApprovalNotificationService approvalNotificationService(ApproverDirectory directory) {
            return new ApprovalNotificationService(directory);
        }
    }

    @Autowired
    private DefaultWorkflowEngine<WorkflowOrder> engine;

    @Autowired
    private WorkflowRepository<WorkflowOrder> orders;

    @Autowired
    private ApprovalNotificationService notifications;

    @Autowired
    private TimelineService timelineService;

    @Test
    void seedDataIsCreated() {
        List<WorkflowOrder> all = orders.findByTenantId(DEMO_TENANT);
        assertThat(all).hasSizeGreaterThanOrEqualTo(3);
        assertThat(all).allSatisfy(o -> {
            assertThat(o.getId()).isNotBlank();
            assertThat(o.getDocumentNumber()).startsWith("ORD-");
        });
    }

    @Test
    void repositoryIsBackedByTheHolonDatastore() {
        // No EntityManager anywhere in the chain: the repository only knows a Datastore.
        assertThat(orders).isInstanceOf(DatastoreWorkflowRepository.class);
        assertThat(orders.entityType()).isEqualTo(WorkflowOrder.class);
    }

    @Test
    void theStarterRegistersRepositoryAndEngineFromTheEntityAlone() {
        // Neither bean is declared anywhere in the demo: both are derived from
        // WorkflowOrder being a WorkflowDocument in the application's packages.
        assertThat(engine.documentType()).isEqualTo(WorkflowOrder.class);
        assertThat(new WorkflowOrder(DEMO_TENANT, "x", BigDecimal.ONE, "alice").getDocumentType())
                .isEqualTo("workfloworder");
    }

    @Test
    void performDispatchesWhateverActionIsAvailable() {
        WorkflowOrder order = orders.save(
                new WorkflowOrder(DEMO_TENANT, "Cyberdyne", new BigDecimal("30000.00"), "alice"));
        String id = order.getId();

        List<WorkflowAction> available = engine.getAvailableActions(DEMO_TENANT, id, "alice");
        assertThat(available).contains(WorkflowAction.SUBMIT);

        // Exactly what a UI does: take an available action and hand it back, no switch.
        engine.perform(DEMO_TENANT, id, "alice", WorkflowAction.SUBMIT, null);
        assertThat(state(id)).isEqualTo(WorkflowState.PENDING_APPROVAL);

        engine.perform(DEMO_TENANT, id, "manager", WorkflowAction.REJECT, "too expensive");
        assertThat(state(id)).isEqualTo(WorkflowState.REJECTED);
    }

    @Test
    void twoStageApprovalRoundTrip() {
        WorkflowOrder order = orders.save(
                new WorkflowOrder(DEMO_TENANT, "Umbrella Inc", new BigDecimal("42000.00"), "alice"));
        String id = order.getId();

        engine.submitDocument(DEMO_TENANT, id, "alice");
        assertThat(state(id)).isEqualTo(WorkflowState.PENDING_APPROVAL);

        // Stage 1: the amount is above the 10 000 threshold, so a manager must sign off.
        List<ApprovalTask> managerTasks = engine.getApprovalTasks(DEMO_TENANT, "manager");
        assertThat(managerTasks).anyMatch(t -> id.equals(t.getDocumentId()));
        engine.approveDocument(DEMO_TENANT, id, "manager", "ok by me");

        // Stage 2: the director approves unconditionally.
        assertThat(engine.getApprovalTasks(DEMO_TENANT, "director"))
                .anyMatch(t -> id.equals(t.getDocumentId()));
        engine.approveDocument(DEMO_TENANT, id, "director", "signed");

        assertThat(state(id)).isIn(WorkflowState.APPROVED, WorkflowState.COMPLETED);

        List<WorkflowTransition> history = engine.getWorkflowHistory(DEMO_TENANT, id);
        assertThat(history).isNotEmpty();
        assertThat(timelineService.describe(history)).isNotEmpty();

        // The ApprovalNotificationService bean was picked up by the auto-configuration
        // and registered on the engine, so the manager was notified of stage 1.
        assertThat(notifications.forUser(DEMO_TENANT, "manager"))
                .anyMatch(n -> id.equals(n.documentId()));
    }

    @Test
    void belowThresholdSkipsTheManagerStage() {
        WorkflowOrder order = orders.save(
                new WorkflowOrder(DEMO_TENANT, "Small Fry Ltd", new BigDecimal("25.00"), "alice"));
        String id = order.getId();

        engine.submitDocument(DEMO_TENANT, id, "alice");

        // Stage 1 is gated at 10 000, so the only pending task is the director's.
        assertThat(engine.getApprovalTasks(DEMO_TENANT, "manager"))
                .noneMatch(t -> id.equals(t.getDocumentId()));
        assertThat(engine.getApprovalTasks(DEMO_TENANT, "director"))
                .anyMatch(t -> id.equals(t.getDocumentId()));
    }

    private WorkflowState state(String id) {
        return orders.findById(DEMO_TENANT, id).orElseThrow().getState();
    }
}

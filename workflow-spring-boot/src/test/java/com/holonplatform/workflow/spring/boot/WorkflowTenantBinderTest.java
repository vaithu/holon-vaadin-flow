package com.holonplatform.workflow.spring.boot;

import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.persistence.memory.InMemoryApprovalTaskRepository;
import com.holonplatform.workflow.core.persistence.memory.InMemoryWorkflowDefinitionRepository;
import com.holonplatform.workflow.core.persistence.memory.InMemoryWorkflowRepository;
import com.holonplatform.workflow.core.persistence.memory.InMemoryWorkflowTransitionRepository;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The starter does two things on threads that have no inbound request behind
 * them — the escalation sweep and the {@code @RequiresApproval} publish step.
 * Applications routing data access per tenant need the tenant bound around
 * both, and bound <em>outside</em> the transaction, so the connection is
 * acquired with the right schema selected.
 */
class WorkflowTenantBinderTest {

    static class Invoice extends WorkflowDocument { }

    /** Records the order in which the tenant scope and the transaction open. */
    private static final class RecordingBinder implements WorkflowTenantBinder {

        private final List<String> events = new ArrayList<>();

        @Override
        public <T> T callInTenant(String tenantId, Supplier<T> action) {
            events.add("bind:" + tenantId);
            try {
                return action.get();
            } finally {
                events.add("unbind:" + tenantId);
            }
        }
    }

    private static DefaultWorkflowEngine<Invoice> engine() {
        return DefaultWorkflowEngine.builder(
                        new InMemoryWorkflowRepository<Invoice>(),
                        new InMemoryWorkflowTransitionRepository(),
                        new InMemoryApprovalTaskRepository(),
                        new InMemoryWorkflowDefinitionRepository())
                .build();
    }

    @Test
    void theSweepBindsEveryTenantAroundItsTransaction() {
        RecordingBinder binder = new RecordingBinder();
        WorkflowAutoConfiguration.WorkflowEngines engines =
                new WorkflowAutoConfiguration.WorkflowEngines(List.of(engine()));

        new WorkflowEscalationScheduler(engines, new TransactionRunner() {
            @Override
            public <T> T execute(Supplier<T> action) {
                binder.events.add("transaction");
                return action.get();
            }
        }, binder, List.of("acme", "globex"), Duration.ofMinutes(5)).run();

        assertThat(binder.events).containsExactly(
                "bind:acme", "transaction", "unbind:acme",
                "bind:globex", "transaction", "unbind:globex");
    }

    @Test
    void aFailedTenantDoesNotStopTheRemainingOnes() {
        RecordingBinder binder = new RecordingBinder();
        WorkflowAutoConfiguration.WorkflowEngines engines =
                new WorkflowAutoConfiguration.WorkflowEngines(List.of(engine()));

        new WorkflowEscalationScheduler(engines, new TransactionRunner() {
            @Override
            public <T> T execute(Supplier<T> action) {
                if ("bind:acme".equals(binder.events.get(binder.events.size() - 1))) {
                    throw new IllegalStateException("tenant schema unavailable");
                }
                return action.get();
            }
        }, binder, List.of("acme", "globex"), Duration.ofMinutes(5)).run();

        assertThat(binder.events).contains("bind:globex");
    }

    @Test
    void theDefaultBinderJustRunsTheAction() {
        assertThat(WorkflowTenantBinder.passthrough().callInTenant("acme", () -> "ran")).isEqualTo("ran");

        List<String> ran = new ArrayList<>();
        WorkflowTenantBinder.passthrough().runInTenant("acme", () -> ran.add("ran"));
        assertThat(ran).containsExactly("ran");
    }
}

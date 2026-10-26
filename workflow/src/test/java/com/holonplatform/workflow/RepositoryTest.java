package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.ApproverIdentity;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.persistence.memory.*;
import com.holonplatform.workflow.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryTest {

    @Test
    void savingANewDocumentGeneratesIdAndCreatedAt() {
        InMemoryWorkflowRepository<Env.TestDoc> repo = new InMemoryWorkflowRepository<>(Clock.systemUTC(), null);
        Env.TestDoc d = new Env.TestDoc();
        d.setTenantId(Env.T1);
        repo.save(d);
        assertNotNull(d.getId());
        assertNotNull(d.getCreatedAt());
    }

    @Test
    void savingWithoutATenantIdIsRejected() {
        InMemoryWorkflowRepository<Env.TestDoc> repo = new InMemoryWorkflowRepository<>(Clock.systemUTC(), null);
        assertThrows(IllegalArgumentException.class, () -> repo.save(new Env.TestDoc()));
    }

    @Test
    void reusingAnIdAcrossTenantsIsRejectedNotOverwritten() {
        InMemoryWorkflowRepository<Env.TestDoc> repo = new InMemoryWorkflowRepository<>(Clock.systemUTC(), null);
        Env.TestDoc a = new Env.TestDoc();
        a.setTenantId(Env.T1);
        repo.save(a);

        Env.TestDoc collide = new Env.TestDoc();
        collide.setId(a.getId());
        collide.setTenantId(Env.T2);
        assertThrows(UnauthorizedException.class, () -> repo.save(collide));
    }

    @Test
    void findByIdNeverReturnsAnotherTenantsDocument() {
        InMemoryWorkflowRepository<Env.TestDoc> repo = new InMemoryWorkflowRepository<>(Clock.systemUTC(), null);
        Env.TestDoc d = new Env.TestDoc();
        d.setTenantId(Env.T1);
        repo.save(d);
        assertTrue(repo.findById(Env.T2, d.getId()).isEmpty());
        assertTrue(repo.findById(Env.T1, d.getId()).isPresent());
    }

    @Test
    void deleteIsScopedToTenant() {
        InMemoryWorkflowRepository<Env.TestDoc> repo = new InMemoryWorkflowRepository<>(Clock.systemUTC(), null);
        Env.TestDoc d = new Env.TestDoc();
        d.setTenantId(Env.T1);
        repo.save(d);
        repo.delete(Env.T2, d.getId());
        assertTrue(repo.findById(Env.T1, d.getId()).isPresent(), "delete under the wrong tenant must be a no-op");
        repo.delete(Env.T1, d.getId());
        assertTrue(repo.findById(Env.T1, d.getId()).isEmpty());
    }

    @Test
    void taskRepositoryReturnsIndependentCopies() {
        InMemoryApprovalTaskRepository repo = new InMemoryApprovalTaskRepository();
        ApprovalTask t = new ApprovalTask();
        t.setId("t1");
        t.setTenantId(Env.T1);
        t.setDocumentId("d1");
        t.setStatus(ApprovalTask.Status.PENDING);
        repo.save(t);

        ApprovalTask fetched = repo.findById(Env.T1, "t1").orElseThrow();
        fetched.setStatus(ApprovalTask.Status.APPROVED);
        assertEquals(ApprovalTask.Status.PENDING, repo.findById(Env.T1, "t1").orElseThrow().getStatus(),
                "mutating a returned task must not affect the stored one");
    }

    @Test
    void taskRepositoryRejectsCrossTenantIdReuse() {
        InMemoryApprovalTaskRepository repo = new InMemoryApprovalTaskRepository();
        ApprovalTask t1 = new ApprovalTask();
        t1.setId("dup");
        t1.setTenantId(Env.T1);
        t1.setStatus(ApprovalTask.Status.PENDING);
        repo.save(t1);

        ApprovalTask t2 = new ApprovalTask();
        t2.setId("dup");
        t2.setTenantId(Env.T2);
        t2.setStatus(ApprovalTask.Status.PENDING);
        assertThrows(UnauthorizedException.class, () -> repo.save(t2));
    }

    @Test
    void findPendingTasksMatchesUserRoleOrDepartmentButNotOtherTenants() {
        InMemoryApprovalTaskRepository repo = new InMemoryApprovalTaskRepository();
        ApprovalTask byUser = task("1", Env.T1, "d1", ApprovalTask.Status.PENDING, t -> t.setAssignedTo("alice"));
        ApprovalTask byRole = task("2", Env.T1, "d1", ApprovalTask.Status.PENDING, t -> t.setAssignedRole("manager"));
        ApprovalTask byDept = task("3", Env.T1, "d1", ApprovalTask.Status.PENDING, t -> t.setAssignedDepartment("sales"));
        ApprovalTask resolved = task("4", Env.T1, "d1", ApprovalTask.Status.APPROVED, t -> t.setAssignedTo("alice"));
        ApprovalTask otherTenant = task("5", Env.T2, "d1", ApprovalTask.Status.PENDING, t -> t.setAssignedTo("alice"));
        for (ApprovalTask t : List.of(byUser, byRole, byDept, resolved, otherTenant)) {
            repo.save(t);
        }

        List<ApprovalTask> result = repo.findPendingTasks(Env.T1, new ApproverIdentity("alice", Set.of("manager"), "sales"));
        assertEquals(Set.of("1", "2", "3"), result.stream().map(ApprovalTask::getId).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void definitionRepositoryKeysByTenantAndDocumentTypeIndependently() {
        InMemoryWorkflowDefinitionRepository repo = new InMemoryWorkflowDefinitionRepository();
        repo.save(new WorkflowDefinition(Env.T1, "order", true, java.util.List.<com.holonplatform.workflow.core.model.ApprovalStage>of()));
        repo.save(new WorkflowDefinition(Env.T1, "invoice", false, java.util.List.<com.holonplatform.workflow.core.model.ApprovalStage>of()));
        repo.save(new WorkflowDefinition(Env.T2, "order", false, java.util.List.<com.holonplatform.workflow.core.model.ApprovalStage>of()));

        assertTrue(repo.findByTenantIdAndDocumentType(Env.T1, "order").orElseThrow().isApprovalRequired());
        assertFalse(repo.findByTenantIdAndDocumentType(Env.T1, "invoice").orElseThrow().isApprovalRequired());
        assertFalse(repo.findByTenantIdAndDocumentType(Env.T2, "order").orElseThrow().isApprovalRequired());
        assertTrue(repo.findByTenantIdAndDocumentType(Env.T2, "invoice").isEmpty());
    }

    @Test
    void workflowDefinitionRejectsBlankTenantOrDocumentType() {
        assertThrows(IllegalArgumentException.class, () -> new WorkflowDefinition("", "order", true, java.util.List.<com.holonplatform.workflow.core.model.ApprovalStage>of()));
        assertThrows(IllegalArgumentException.class, () -> new WorkflowDefinition(Env.T1, " ", true, java.util.List.<com.holonplatform.workflow.core.model.ApprovalStage>of()));
    }

    @Test
    void transitionRepositoryPreservesInsertionOrderPerDocument() {
        InMemoryWorkflowTransitionRepository repo = new InMemoryWorkflowTransitionRepository();
        for (int i = 0; i < 3; i++) {
            repo.save(new com.holonplatform.workflow.core.model.WorkflowTransition(
                    "t" + i, Env.T1, "docA",
                    com.holonplatform.workflow.core.model.WorkflowState.DRAFT,
                    com.holonplatform.workflow.core.model.WorkflowState.SUBMITTED,
                    com.holonplatform.workflow.core.model.WorkflowAction.SUBMIT, "alice", null,
                    java.time.LocalDateTime.now()));
        }
        repo.save(new com.holonplatform.workflow.core.model.WorkflowTransition(
                "other", Env.T1, "docB",
                com.holonplatform.workflow.core.model.WorkflowState.DRAFT,
                com.holonplatform.workflow.core.model.WorkflowState.SUBMITTED,
                com.holonplatform.workflow.core.model.WorkflowAction.SUBMIT, "alice", null,
                java.time.LocalDateTime.now()));

        List<String> ids = repo.findByDocumentId(Env.T1, "docA").stream()
                .map(com.holonplatform.workflow.core.model.WorkflowTransition::getId).toList();
        assertEquals(List.of("t0", "t1", "t2"), ids);
    }

    private static ApprovalTask task(String id, String tenant, String doc, ApprovalTask.Status status,
                                      java.util.function.Consumer<ApprovalTask> customize) {
        ApprovalTask t = new ApprovalTask();
        t.setId(id);
        t.setTenantId(tenant);
        t.setDocumentId(doc);
        t.setStatus(status);
        t.setCreatedAt(java.time.LocalDateTime.now());
        customize.accept(t);
        return t;
    }
}

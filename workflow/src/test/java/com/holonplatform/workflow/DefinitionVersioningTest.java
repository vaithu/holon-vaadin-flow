package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.*;
import com.holonplatform.workflow.core.persistence.memory.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Confirms that a document pins to the version of the definition that was
 * active at submit time, and keeps using that version even after the
 * definition has been republished.
 */
class DefinitionVersioningTest {

    @Test
    void firstPublishIsVersion1() {
        InMemoryWorkflowDefinitionRepository repo = new InMemoryWorkflowDefinitionRepository();
        repo.save(WorkflowDefinition.singleStage("T1", "po", true, List.of()));
        assertEquals(1L, repo.findByTenantIdAndDocumentType("T1", "po").orElseThrow().getVersion());
    }

    @Test
    void republishBumpsTheVersion() {
        InMemoryWorkflowDefinitionRepository repo = new InMemoryWorkflowDefinitionRepository();
        repo.save(WorkflowDefinition.singleStage("T1", "po", true, List.of()));
        repo.save(WorkflowDefinition.singleStage("T1", "po", true, List.of()));
        assertEquals(2L, repo.findByTenantIdAndDocumentType("T1", "po").orElseThrow().getVersion());
    }

    @Test
    void oldVersionIsStillResolvableAfterRepublish() {
        InMemoryWorkflowDefinitionRepository repo = new InMemoryWorkflowDefinitionRepository();
        repo.save(WorkflowDefinition.singleStage("T1", "po", true, List.of()));
        repo.save(WorkflowDefinition.singleStage("T1", "po", true, List.of()));
        assertTrue(repo.findByVersion("T1", "po", 1L).isPresent(), "v1 must be retained");
        assertTrue(repo.findByVersion("T1", "po", 2L).isPresent());
        assertTrue(repo.findByVersion("T1", "po", 99L).isEmpty());
    }

    @Test
    void documentPinsToVersionAtSubmitAndStaysOnItAcrossRepublish() {
        Env env = new Env();
        env.define(Env.T1, "po", com.holonplatform.workflow.core.model.RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        // Pinned to v1.
        assertEquals(1L, d.getPinnedDefinitionVersion());

        // Republish (v2). The document should still resolve v1.
        env.define(Env.T1, "po", com.holonplatform.workflow.core.model.RuleDefinition.role("po", "manager"));
        Env.TestDoc reloaded = env.reload(d);
        assertEquals(1L, reloaded.getPinnedDefinitionVersion(), "pinned version must not change on republish");

        // Approve using v1's rule — bob is still a manager under v1.
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");
        assertEquals(WorkflowState.APPROVED, env.stateOf(reloaded));
    }

    @Test
    void republishToRemoveARoleDoesNotBreakInFlightDocuments() {
        Env env = new Env();
        // v1: requires both manager and finance.
        env.define(Env.T1, "po",
                com.holonplatform.workflow.core.model.RuleDefinition.role("po", "manager"),
                com.holonplatform.workflow.core.model.RuleDefinition.role("po", "finance"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        assertEquals(1L, d.getPinnedDefinitionVersion());

        // v2: only manager. Bob approves — doc moves to APPROVED via v1's rules.
        env.define(Env.T1, "po",
                com.holonplatform.workflow.core.model.RuleDefinition.role("po", "manager"));
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");
        // ...but the doc still needs fin's approval under v1.
        env.engine.approveDocument(Env.T1, d.getId(), "fin", "ok too");

        Env.TestDoc reloaded = env.reload(d);
        assertEquals(WorkflowState.APPROVED, env.stateOf(reloaded),
                "in-flight doc on v1 finishes under v1's rules even after v2 is published");
    }
}
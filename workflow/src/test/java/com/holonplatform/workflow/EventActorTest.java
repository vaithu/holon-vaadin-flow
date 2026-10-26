package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.event.ApprovalEscalatedEvent;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Events emitted by the engine on its own behalf (escalation, auto-approve)
 * must not impersonate a human user. "system" as a userId muddles the audit
 * trail; a null userId makes "the system did this" explicit and lets
 * listeners branch on it without parsing strings.
 */
class EventActorTest {

    @Test
    void escalatedEventHasNullUserIdAndReportsItselfAsSystem() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.role("order", "manager").withEscalation(1, "director"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.recorder.events.clear();
        env.clock.advance(Duration.ofDays(2));

        env.engine.escalateOverdueTasks(Env.T1);

        List<ApprovalEscalatedEvent> escalated = env.recorder.of(ApprovalEscalatedEvent.class);
        assertEquals(1, escalated.size());
        ApprovalEscalatedEvent e = escalated.get(0);
        assertNull(e.getUserId(), "engine-initiated events must not impersonate a human user");
        assertTrue(e.isSystemInitiated(), "ApprovalEscalatedEvent.isSystemInitiated() is the typed signal");
        assertEquals("director", e.getEscalatedToRole());
        assertNotNull(e.getOriginalTaskId());
    }

    @Test
    void autoApprovalOnSubmitStillUsesSystemActorBecauseThereIsNoHuman() {
        // The system is the only honest actor here — there is no approver to attribute the auto-approve to.
        // This test exists to lock in the current behavior; if we ever add a "system user" concept,
        // we should re-evaluate whether the audit trail prefers null or a sentinel.
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "5"); // below threshold -> auto-approve
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        var approved = env.recorder.of(com.holonplatform.workflow.event.DocumentApprovedEvent.class);
        assertEquals(1, approved.size());
        // DocumentApprovedEvent currently keeps "system" as the actor — distinct from the
        // escalation event's null. Document this asymmetry so future cleanup is intentional.
        assertEquals("system", approved.get(0).getUserId());
    }
}

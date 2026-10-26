package com.holonplatform.workflow.timeline;

import com.holonplatform.workflow.Env;
import com.holonplatform.workflow.core.engine.*;
import com.holonplatform.workflow.core.model.*;
import com.holonplatform.workflow.core.timeline.TimelineEntry;
import com.holonplatform.workflow.core.timeline.TimelineService;
import org.junit.jupiter.api.Test;

import static com.holonplatform.workflow.core.model.RuleDefinition.role;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TimelineServiceTest {

    @Test
    void mapsEachAuditRowToATimelineEntryWithTheRightCategory() {
        Env env = new Env();
        env.define(Env.T1, "po", role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");

        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        TimelineService svc = new TimelineService();
        List<TimelineEntry> entries = svc.describe(history);

        assertEquals(history.size(), entries.size());
        // 0: SUBMIT (DRAFT->SUBMITTED)
        assertEquals(WorkflowTransition.Category.SUBMISSION, entries.get(0).getCategory());
        assertEquals("alice", entries.get(0).getActor());
        assertEquals("submitted", entries.get(0).getVerb());
        assertEquals("dot-submit", entries.get(0).getIcon());
        // 1: SUBMIT (SUBMITTED->PENDING_APPROVAL)
        assertEquals(WorkflowTransition.Category.SUBMISSION, entries.get(1).getCategory());
        // 2: TASK_ASSIGNED
        assertEquals(WorkflowTransition.Category.TASK_ASSIGNED, entries.get(2).getCategory());
        assertNotNull(entries.get(2).getTaskId());
        // 3: APPROVAL (bob)
        assertEquals(WorkflowTransition.Category.APPROVAL, entries.get(3).getCategory());
        // 4: APPROVAL (final transition to APPROVED)
        WorkflowTransition.Category lastCat = entries.get(entries.size() - 1).getCategory();
        assertEquals(WorkflowTransition.Category.APPROVAL, lastCat);
        assertEquals(WorkflowState.APPROVED, entries.get(entries.size() - 1).getToState());
    }

    @Test
    void includesStageTransitionMetadata() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("manager", List.of(role("po", "manager"))),
                new ApprovalStage("director", List.of(RuleDefinition.any("director"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");

        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        List<TimelineEntry> entries = new TimelineService().describe(history);

        // The transition that moves the document to the next stage carries from/to stage names.
        TimelineEntry advance = entries.stream()
                .filter(e -> e.getCategory() == WorkflowTransition.Category.STAGE_ADVANCE)
                .findFirst()
                .orElseThrow();
        assertEquals("manager", advance.getFromStage());
        assertEquals("director", advance.getToStage());
    }

    @Test
    void customDescriptorOverridesTheDefaultVerb() {
        Env env = new Env();
        env.define(Env.T1, "po", role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        TimelineService svc = new TimelineService()
                .withDescriptor(d2 -> new TimelineService.Tri("sent-it", d2.getComment(), "dot-emoji"));
        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        List<TimelineEntry> entries = svc.describe(history);

        assertEquals("sent-it", entries.get(0).getVerb());
        assertEquals("dot-emoji", entries.get(0).getIcon());
    }

    @Test
    void emptyHistoryProducesEmptyTimeline() {
        Env env = new Env();
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        List<TimelineEntry> entries = new TimelineService().describe(history);
        assertEquals(0, entries.size());
    }
}
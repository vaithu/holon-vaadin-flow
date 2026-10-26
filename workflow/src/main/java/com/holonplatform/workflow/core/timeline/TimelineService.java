package com.holonplatform.workflow.core.timeline;

import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.model.WorkflowTransition;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Maps a list of {@link WorkflowTransition} rows to UI-ready
 * {@link TimelineEntry} values. Stateless; inject one bean per app and
 * pass it to your history view.
 *
 * <p>By default {@link #describe(WorkflowTransition)} uses a small set of
 * English verb+icon mappings built from the row's category. Apps that
 * need a different tone (or full i18n) can call
 * {@link #withDescriptor(UnaryOperator)} to swap the mapping.
 */
public final class TimelineService {

    /** Optional seam: receive a transition, return a (verb, detail, icon) triple. */
    public interface Descriptor {
        Tri apply(WorkflowTransition t);
    }

    /** Plain triple of strings; record kept here to avoid leaking into the public API. */
    public record Tri(String verb, String detail, String icon) { }

    private final Descriptor descriptor;

    public TimelineService() {
        this(t -> defaultDescriptor(t));
    }

    public TimelineService(Descriptor descriptor) {
        this.descriptor = Objects.requireNonNull(descriptor);
    }

    /** Return a new service with the given descriptor replacing the current one. */
    public TimelineService withDescriptor(Descriptor custom) {
        return new TimelineService(custom);
    }

    /** Map a single row. */
    public TimelineEntry describe(WorkflowTransition t) {
        Tri tri = descriptor.apply(t);
        return new TimelineEntry(
                t.getId(),
                t.getPerformedAt(),
                t.getPerformedBy(),
                t.getCategory(),
                tri.verb(),
                Optional.ofNullable(tri.detail()).orElse(t.getComment()),
                tri.icon(),
                t.getPreviousState(),
                t.getNewState(),
                t.getTaskId(),
                t.getFromStage(),
                t.getToStage());
    }

    /** Map a list of rows in their existing order. */
    public List<TimelineEntry> describe(List<WorkflowTransition> rows) {
        return rows.stream().map(this::describe).toList();
    }

    private static Tri defaultDescriptor(WorkflowTransition t) {
        String detail = t.getComment();
        return switch (t.getCategory()) {
            case SUBMISSION -> switch (t.getAction()) {
                case SUBMIT -> new Tri("submitted", detail, "dot-submit");
                case RESUBMIT -> new Tri("resubmitted", detail, "dot-submit");
                case RETURN_TO_DRAFT -> new Tri("returned to draft", detail, "dot-return");
                case RECALL -> new Tri("recalled", detail, "dot-recall");
                case REJECT -> new Tri("rejected", detail, "dot-reject");
                default -> new Tri(actionVerb(t.getAction()), detail, "dot-submit");
            };
            case APPROVAL -> switch (t.getAction()) {
                case APPROVE -> new Tri("approved", detail, "dot-approve");
                case REJECT -> new Tri("rejected", detail, "dot-reject");
                default -> new Tri(actionVerb(t.getAction()), detail, "dot-approve");
            };
            case STAGE_ADVANCE -> new Tri("advanced to " + lastNonNull(t.getToStage(), "next stage"), detail, "dot-stage");
            case ESCALATION -> new Tri("escalated", detail, "dot-escalate");
            case TASK_ASSIGNED -> new Tri("requested approval", detail, "dot-task");
            case TASK_CANCELLED -> new Tri("cancelled task", detail, "dot-cancel");
            case COMPLETION -> switch (t.getNewState()) {
                case APPROVED -> new Tri("approved (final)", detail, "dot-complete");
                case COMPLETED -> new Tri("completed", detail, "dot-complete");
                default -> new Tri("reached " + t.getNewState(), detail, "dot-complete");
            };
            case OTHER -> new Tri(actionVerb(t.getAction()), detail, "dot-other");
        };
    }

    private static String actionVerb(WorkflowAction a) {
        if (a == null) return "acted";
        return switch (a) {
            case SUBMIT -> "submitted";
            case APPROVE -> "approved";
            case REJECT -> "rejected";
            case RETURN_TO_DRAFT -> "returned";
            case RESUBMIT -> "resubmitted";
            case RECALL -> "recalled";
            case COMPLETE -> "completed";
        };
    }

    private static String lastNonNull(String a, String fallback) {
        return a == null ? fallback : a;
    }
}
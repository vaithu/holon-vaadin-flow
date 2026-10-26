package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.workflow.core.model.ApprovalStage;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowDocuments;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;
import com.iyensoft.vaadin.flow.components.FlowStepper;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig.DEMO_TENANT;

/**
 * Approval-stage progress indicator for a single order, rendered with the
 * {@link FlowStepper} component.
 *
 * <p>The steps are not hard-coded: they are read from the published
 * {@link WorkflowDefinition} for the document type, so adding a stage to
 * {@code @RequiresApproval} on the entity immediately adds a step here. The
 * active step is derived from the order's state and current stage, and a
 * rejected or recalled order marks its stage as an error step.
 */
public class WorkflowStageStepper extends Composite<Div> {

    private static final String DRAFT_STEP = "Draft";
    private static final String DONE_STEP = "Completed";

    private final WorkflowDefinitionRepository definitions;
    private final Span caption = new Span();

    public WorkflowStageStepper(WorkflowDefinitionRepository definitions) {
        this.definitions = definitions;

        caption.getStyle()
                .set("color", "var(--lumo-secondary-text-color)")
                .set("font-size", "var(--lumo-font-size-s)");

        getContent().setWidthFull();
        getContent().getStyle()
                .set("padding", "var(--lumo-space-m) 0")
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "var(--lumo-space-s)");
        clear();
    }

    /** Hides the stepper (no order selected). */
    public void clear() {
        getContent().removeAll();
        setVisible(false);
    }

    /** Renders the approval chain for the given order. */
    public void show(WorkflowOrder order) {
        getContent().removeAll();
        if (order == null) {
            setVisible(false);
            return;
        }
        List<ApprovalStage> stages = stagesFor(order);
        if (stages.isEmpty()) {
            setVisible(false);
            return;
        }
        setVisible(true);

        List<String> labels = new ArrayList<>();
        labels.add(DRAFT_STEP);
        for (ApprovalStage stage : stages) {
            labels.add(labelFor(stage));
        }
        labels.add(DONE_STEP);

        int current = currentStepFor(order, stages, labels.size());
        FlowStepper stepper = FlowStepper.builder()
                .steps(labels)
                .currentStep(current)
                .variant(FlowStepper.Variant.NUMBERED)
                .clickNavigation(FlowStepper.ClickNavigation.NONE)
                .build();
        stepper.setWidthFull();
        switch (order.getState()) {
            case REJECTED, RECALLED, RETURNED -> stepper.markStepError(current);
            default -> { /* no error step */ }
        }

        caption.setText(order.getDocumentNumber() + " — " + order.getState().name()
                + (order.getCurrentStage() == null ? "" : " at " + order.getCurrentStage()));
        getContent().add(caption, stepper);
    }

    private List<ApprovalStage> stagesFor(WorkflowOrder order) {
        String documentType = order.getDocumentType() != null
                ? order.getDocumentType()
                : WorkflowDocuments.documentTypeOf(WorkflowOrder.class);
        return definitions.findByTenantIdAndDocumentType(DEMO_TENANT, documentType)
                .map(WorkflowDefinition::getStages)
                .orElseGet(List::of);
    }

    /**
     * Turns {@code stage-1} plus its approver role into something a human wants
     * to read, e.g. {@code Manager sign-off}.
     */
    private String labelFor(ApprovalStage stage) {
        return approverRoleOf(stage)
                .map(role -> Character.toUpperCase(role.charAt(0)) + role.substring(1) + " sign-off")
                .orElseGet(stage::getName);
    }

    private Optional<String> approverRoleOf(ApprovalStage stage) {
        for (RuleDefinition rule : stage.getRules()) {
            String role = rule.getParams().get("approverRole");
            if (role != null && !role.isBlank()) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }

    private int currentStepFor(WorkflowOrder order, List<ApprovalStage> stages, int stepCount) {
        switch (order.getState()) {
            case COMPLETED, APPROVED -> {
                return stepCount - 1;
            }
            case DRAFT -> {
                return 0;
            }
            default -> {
                int index = indexOfStage(order.getCurrentStage(), stages);
                return index < 0 ? 0 : index + 1;
            }
        }
    }

    private int indexOfStage(String stageName, List<ApprovalStage> stages) {
        if (stageName == null) {
            return -1;
        }
        for (int i = 0; i < stages.size(); i++) {
            if (stageName.equals(stages.get(i).getName())) {
                return i;
            }
        }
        return -1;
    }
}

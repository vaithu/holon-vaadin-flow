package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.FlowStepper;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.Link;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.Node;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.Orientation;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.State;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;

/**
 * Demo page for the {@link FlowStepper} component.
 *
 * <p>Covers:
 * <ol>
 *   <li>Declarative RFQ workflow map with an exception branch</li>
 *   <li>CRM RFQ lifecycle progress and next-action guidance</li>
 *   <li>Interactive stepper with server-driven navigation</li>
 * </ol>
 */
@PageTitle("FlowStepper – Holon Demo")
@Route(value = "flow-stepper", layout = DemoMainLayout.class)
public class FlowStepperDemoView extends Div {

    public FlowStepperDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("FlowStepper");

        var desc = new Paragraph(
                "A workflow diagram explains the RFQ process and its exception path. " +
                "A stepper highlights the current stage, while a separate next action tells the user what they can do now.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(rfqWorkflowExample());
        examples.add(rfqProgressExample());
        examples.add(interactiveExample());

        add(title, desc, examples);
    }

    // ── Example builders ────────────────────────────────────────────────────

    private DemoExample rfqWorkflowExample() {
        var diagram = Components.workflowDiagram()
                .ariaLabel("RFQ workflow and exception branch")
                .orientation(Orientation.HORIZONTAL)
                .guided(true)
                .width("100%")
                .graph(List.of(
                        Node.at("sent", "RFQ sent", "Request sent to 5 suppliers", 24, 40).state(State.COMPLETE),
                        Node.at("waiting", "Awaiting quotes", "3 received; 2 suppliers have not replied", 260, 40)
                                .state(State.CURRENT),
                        Node.at("enough", "Enough quotes?", "At the deadline, do you have enough valid offers?", 496, 40)
                                .decision(),
                        Node.at("compare", "Compare quotes", "Review price, delivery, and terms", 780, 40),
                        Node.at("select", "Select supplier", "Choose the best fit", 1016, 40),
                        Node.at("order", "Purchase order", "Create and send the order", 1252, 40),
                        Node.at("review", "Request more quotes", "Invite alternatives, then wait for new replies", 780, 320)),
                        List.of(
                                Link.between("sent", "waiting").tone(AccentColor.SUCCESS),
                                Link.between("waiting", "enough").label("At the deadline"),
                                Link.between("enough", "compare").tone(AccentColor.SUCCESS).label("Yes"),
                                Link.between("compare", "select"),
                                Link.between("select", "order"),
                                Link.between("enough", "review").fromBottom().dashed()
                                        .tone(AccentColor.ERROR).label("No: invite alternatives"),
                                Link.between("review", "waiting").dashed().label("New replies")))
                .build();

        var horizontal = Components.button().text("Horizontal diagram")
                .onClick(event -> Components.configure(diagram).orientation(Orientation.HORIZONTAL)).build();
        var vertical = Components.button().text("Vertical diagram")
                .onClick(event -> Components.configure(diagram).orientation(Orientation.VERTICAL)).build();
        var controls = Responsive.flex().gapM().build();
        controls.add(horizontal, vertical);
        var hint = Components.span().text("Choose the desktop orientation. Small screens always stack the process vertically. "
                + "A diamond marks a decision; follow its labeled Yes / No outcomes.").build();
        var preview = Responsive.flex().column().gapM().build();
        preview.add(controls, hint, diagram);
        return new DemoExample("RFQ workflow diagram", preview, """
                var diagram = Components.workflowDiagram()
                    .ariaLabel("RFQ workflow")
                    .orientation(Orientation.HORIZONTAL) // or VERTICAL; phones are always vertical
                    .guided(true) // current-stage and next-step explanation
                    .width("100%")
                    .graph(List.of(
                        Node.at("sent", "RFQ sent", "Sent to 5 suppliers", 24, 40)
                            .state(State.COMPLETE),
                        Node.at("waiting", "Awaiting quotes", "3 of 5 received", 260, 40)
                            .state(State.CURRENT),
                        Node.at("enough", "Enough quotes?", "Do you have enough valid offers?", 496, 40)
                            .decision(),
                        Node.at("compare", "Compare quotes", "Price, delivery, terms", 780, 40),
                        Node.at("review", "Request more quotes", "Invite alternatives", 780, 320)),
                        List.of(
                            Link.between("sent", "waiting").tone(AccentColor.SUCCESS),
                            Link.between("waiting", "enough").label("At the deadline"),
                            Link.between("enough", "compare").label("Yes"),
                            Link.between("enough", "review").fromBottom().dashed()
                                .tone(AccentColor.ERROR).label("No: invite alternatives"),
                            Link.between("review", "waiting").dashed().label("New replies")))
                    .build();

                // Embed in an EntityDetailBuilder panel:
                // .panel("RFQ workflow", rfq -> diagramFor(rfq))
                // Updates replace the graph with the CRM's latest status:
                // Components.configure(diagram).graph(updatedNodes, updatedLinks);
                // Components.configure(diagram).orientation(Orientation.VERTICAL);
                // Conditions are descriptions, not executable business rules.
                """);
    }

    private DemoExample rfqProgressExample() {
        var stepper = FlowStepper.builder()
                .steps("RFQ sent", "Awaiting quotes", "Compare quotes", "Select supplier", "Purchase order")
                .currentStep(1)
                .clickNavigation(FlowStepper.ClickNavigation.NONE)
                .elementConfiguration(element -> element.setAttribute("aria-label", "RFQ lifecycle progress"))
                .build();

        var recordTitle = new H3("RFQ-2026-014 — Acme Industrial Supplies");
        var status = new Span("Awaiting supplier quotes");
        status.addClassName(CssClasses.CLASS_APP_BADGE);
        status.addClassName(CssClasses.CLASS_APP_BADGE_WARNING);
        var recordHeader = new Div(recordTitle, status);
        recordHeader.addClassName(CssClasses.CLASS_APP_CARD_HEADER);

        var progressCard = new Div(recordHeader, stepper,
                new Paragraph("Sent to 5 suppliers · 3 quotes received · 2 suppliers have not replied · Deadline: 18 Dec 2026"));
        progressCard.addClassName(CssClasses.CLASS_APP_CARD);
        progressCard.addClassName(CssClasses.CLASS_APP_CARD_ELEVATED);

        var nextAction = new Div();
        nextAction.addClassName(CssClasses.CLASS_APP_CARD);
        nextAction.add(new H3("What happens next"),
                new Paragraph("When the remaining suppliers reply—or the deadline passes—compare the quotes by price, delivery time, and terms, then choose a supplier."));

        var actionResult = new Span();
        var reminderButton = new Button("Send reminder to 2 suppliers");
        reminderButton.addClickListener(event -> {
            actionResult.setText("Demo only: the CRM would send reminders to the two suppliers who have not replied.");
            reminderButton.setEnabled(false);
        });
        nextAction.add(reminderButton, actionResult);

        var preview = Responsive.flex().column().gapM().build();
        preview.add(progressCard, nextAction);

        return new DemoExample("CRM RFQ progress and next action", preview, """
                FlowStepper stepper = FlowStepper.builder()
                    .steps("RFQ sent", "Awaiting quotes", "Compare quotes",
                           "Select supplier", "Purchase order")
                    .currentStep(rfq.getProgressStep())
                    .clickNavigation(FlowStepper.ClickNavigation.NONE)
                    .build();

                // Keep the process status informational. Drive real transitions
                // with the next-action button and the CRM service.
                Button remind = new Button("Send reminder to 2 suppliers",
                    e -> rfqService.sendReminders(rfq.getId()));
                """);
    }

    private DemoExample interactiveExample() {
        var stepper = new FlowStepper(List.of("Details", "Shipping", "Payment", "Confirm"));

        var stepLabel = new Span("Step 1 of 4");

        var prevBtn = new Button("← Previous");
        prevBtn.setEnabled(false);
        var nextBtn = new Button("Next →");

        // State
        int[] current = {0};
        int total = 4;

        prevBtn.addClickListener(event -> {
            event.getSource();
            if (current[0] > 0) {
                current[0]--;
                stepper.setCurrentStep(current[0]);
                stepLabel.setText("Step " + (current[0] + 1) + " of " + total);
                prevBtn.setEnabled(current[0] > 0);
                nextBtn.setEnabled(true);
                nextBtn.setText(current[0] == total - 1 ? "Finish" : "Next →");
            }
        });

        nextBtn.addClickListener(event -> {
            event.getSource();
            if (current[0] < total - 1) {
                current[0]++;
                stepper.setCurrentStep(current[0]);
                stepLabel.setText("Step " + (current[0] + 1) + " of " + total);
                prevBtn.setEnabled(true);
                nextBtn.setEnabled(current[0] < total - 1);
                nextBtn.setText(current[0] == total - 1 ? "Finish" : "Next →");
            }
        });

        var navRow = new Div(prevBtn, stepLabel, nextBtn);

        var container = new Div(stepper, navRow);

        return new DemoExample("Interactive (server-driven navigation)", container, """
                FlowStepper stepper = new FlowStepper(
                    List.of("Details", "Shipping", "Payment", "Confirm")
                );

                // Server-driven navigation:
                nextButton.addClickListener(e -> stepper.nextStep());
                prevButton.addClickListener(e -> stepper.prevStep());
                // Or jump to a specific step:
                stepper.goToStep(2);

                // Listen for step changes:
                stepper.addStepChangedListener(e ->
                    log.info("Now on step {}", e.getStep())
                );
                """);
    }

}

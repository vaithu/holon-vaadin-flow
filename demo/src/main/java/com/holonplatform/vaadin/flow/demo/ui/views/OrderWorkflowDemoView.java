package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.config.DemoCurrentUser;
import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;

import static com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig.DEMO_TENANT;

/**
 * Order list driving the two-stage approval workflow.
 *
 * <p>The action bar is not hard-coded: it is rebuilt from
 * {@link DefaultWorkflowEngine#getAvailableActions} for the selected order and
 * the acting user, so the view never has to know the state machine. Use the
 * user switcher to move through the flow — submit as {@code alice}, approve as
 * {@code manager}, then as {@code director}.
 */
@Route(value = "workflow-orders", layout = DemoMainLayout.class)
@PageTitle("Order workflow")
public class OrderWorkflowDemoView extends VerticalLayout {

    private final DefaultWorkflowEngine<WorkflowOrder> engine;
    private final WorkflowRepository<WorkflowOrder> orderRepository;
    private final Grid<WorkflowOrder> grid = new Grid<>(WorkflowOrder.class, false);
    private final HorizontalLayout actionBar = new HorizontalLayout();
    private final H2 title = new H2();

    public OrderWorkflowDemoView(DefaultWorkflowEngine<WorkflowOrder> engine,
                                 WorkflowRepository<WorkflowOrder> orderRepository) {
        this.engine = engine;
        this.orderRepository = orderRepository;

        addClassName("app-view");

        Paragraph description = new Paragraph(
                "A sales order that needs a manager sign-off above 10 000 and a director sign-off "
                        + "afterwards. The buttons below the grid are whatever the engine says the "
                        + "acting user may do with the selected order right now.");

        WorkflowUserSwitcher switcher = new WorkflowUserSwitcher();
        switcher.addUserChangedListener(e -> refresh());

        grid.addColumn(WorkflowOrder::getDocumentNumber).setHeader("Order #").setAutoWidth(true);
        grid.addColumn(WorkflowOrder::getCustomerName).setHeader("Customer").setAutoWidth(true);
        grid.addColumn(WorkflowOrder::getAmount).setHeader("Amount").setAutoWidth(true);
        grid.addComponentColumn(this::stateBadge).setHeader("State").setAutoWidth(true);
        grid.addColumn(WorkflowOrder::getCurrentStage).setHeader("Stage").setAutoWidth(true);
        grid.addSelectionListener(e -> refreshActionBar(e.getFirstSelectedItem().orElse(null)));

        actionBar.setSpacing(true);

        add(title, description, switcher, grid, actionBar);
        setSizeFull();
        refresh();
    }

    private Span stateBadge(WorkflowOrder order) {
        Span badge = new Span(order.getState().name());
        badge.getElement().getThemeList().add("badge");
        switch (order.getState()) {
            case COMPLETED -> badge.getElement().getThemeList().add("success");
            case REJECTED, RECALLED -> badge.getElement().getThemeList().add("error");
            case PENDING_APPROVAL -> badge.getElement().getThemeList().add("contrast");
            default -> { /* default badge styling */ }
        }
        return badge;
    }

    private void refresh() {
        title.setText("Orders — " + DemoCurrentUser.username());
        grid.setItems(orderRepository.findByTenantId(DEMO_TENANT));
        grid.deselectAll();
        refreshActionBar(null);
    }

    private void refreshActionBar(WorkflowOrder selected) {
        actionBar.removeAll();
        if (selected == null) {
            return;
        }
        List<WorkflowAction> available = engine.getAvailableActions(
                DEMO_TENANT, selected.getId(), DemoCurrentUser.username());
        for (WorkflowAction action : available) {
            Button button = new Button(action.displayName(), e -> perform(selected, action));
            switch (action) {
                case APPROVE -> button.addThemeVariants(ButtonVariant.LUMO_SUCCESS);
                case REJECT -> button.addThemeVariants(ButtonVariant.LUMO_ERROR);
                case RECALL, RETURN_TO_DRAFT -> button.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
                default -> { /* default */ }
            }
            actionBar.add(button);
        }
        if (available.isEmpty()) {
            actionBar.add(new Span("No actions available to " + DemoCurrentUser.username()
                    + " in state " + selected.getState()));
        }
    }

    /**
     * One call for every action: the engine dispatches on the action itself, so
     * the view never mirrors the state machine.
     */
    private void perform(WorkflowOrder order, WorkflowAction action) {
        try {
            engine.perform(DEMO_TENANT, order.getId(), DemoCurrentUser.username(),
                    action, action.displayName() + " from UI");
            Notification.show(action.displayName() + " applied to " + order.getDocumentNumber());
        } catch (RuntimeException ex) {
            Notification.show("Could not " + action.displayName().toLowerCase() + ": " + ex.getMessage(),
                    5000, Notification.Position.MIDDLE);
        }
        refresh();
    }
}

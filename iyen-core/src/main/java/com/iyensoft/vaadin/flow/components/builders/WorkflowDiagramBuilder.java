package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultWorkflowDiagramBuilder;

/** Builder for a reusable, read-only workflow map. */
public interface WorkflowDiagramBuilder extends WorkflowDiagramConfigurator<WorkflowDiagramBuilder>,
        ComponentBuilder<WorkflowDiagram, WorkflowDiagramBuilder> {

    static WorkflowDiagramBuilder create() {
        return new DefaultWorkflowDiagramBuilder();
    }
}

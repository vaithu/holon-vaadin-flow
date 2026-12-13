package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.WorkflowDiagram;
import com.iyensoft.vaadin.flow.components.builders.WorkflowDiagramBuilder;

/** Default workflow diagram builder. */
public class DefaultWorkflowDiagramBuilder extends AbstractWorkflowDiagramConfigurator<WorkflowDiagramBuilder>
        implements WorkflowDiagramBuilder {

    public DefaultWorkflowDiagramBuilder() {
        super(new WorkflowDiagram());
    }

    @Override
    public WorkflowDiagram build() {
        return getComponent();
    }

    @Override
    protected WorkflowDiagramBuilder getConfigurator() {
        return this;
    }
}

package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.WorkflowDiagram;
import com.iyensoft.vaadin.flow.components.builders.WorkflowDiagramConfigurator.BaseWorkflowDiagramConfigurator;

/** Configurator for an existing workflow diagram. */
public class DefaultWorkflowDiagramConfigurator
        extends AbstractWorkflowDiagramConfigurator<BaseWorkflowDiagramConfigurator>
        implements BaseWorkflowDiagramConfigurator {

    public DefaultWorkflowDiagramConfigurator(WorkflowDiagram component) {
        super(component);
    }

    @Override
    protected BaseWorkflowDiagramConfigurator getConfigurator() {
        return this;
    }
}

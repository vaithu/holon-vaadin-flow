package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.Link;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.Node;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultWorkflowDiagramConfigurator;

import java.util.List;

/** Fluent configuration shared by new and existing workflow diagrams. */
public interface WorkflowDiagramConfigurator<C extends WorkflowDiagramConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C> {

    C graph(List<Node> nodes, List<Link> links);

    /** Desktop preference; below 768px viewport or available width the diagram is always vertical. */
    C orientation(WorkflowDiagram.Orientation orientation);

    /** Shows current-step and next-step explanations above the map; enabled by default. */
    C guided(boolean guided);

    C ariaLabel(Localizable label);

    default C ariaLabel(String label) {
        return ariaLabel(Localizable.of(label));
    }

    static BaseWorkflowDiagramConfigurator configure(WorkflowDiagram diagram) {
        return new DefaultWorkflowDiagramConfigurator(diagram);
    }

    interface BaseWorkflowDiagramConfigurator
            extends WorkflowDiagramConfigurator<BaseWorkflowDiagramConfigurator> {
    }
}

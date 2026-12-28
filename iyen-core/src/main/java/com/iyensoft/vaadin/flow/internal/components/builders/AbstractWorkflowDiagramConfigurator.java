package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.Link;
import com.iyensoft.vaadin.flow.components.WorkflowDiagram.Node;
import com.iyensoft.vaadin.flow.components.builders.WorkflowDiagramConfigurator;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;

import java.util.List;
import java.util.Optional;

/** Standard Holon component hooks and workflow-specific configuration. */
public abstract class AbstractWorkflowDiagramConfigurator<C extends WorkflowDiagramConfigurator<C>>
        extends AbstractComponentConfigurator<WorkflowDiagram, C> implements WorkflowDiagramConfigurator<C> {

    protected AbstractWorkflowDiagramConfigurator(WorkflowDiagram component) {
        super(component);
    }

    @Override
    public C graph(List<Node> nodes, List<Link> links) {
        getComponent().setGraph(nodes, links);
        return getConfigurator();
    }

    @Override
    public C orientation(WorkflowDiagram.Orientation orientation) {
        getComponent().setOrientation(orientation);
        return getConfigurator();
    }

    @Override
    public C guided(boolean guided) {
        getComponent().setGuided(guided);
        return getConfigurator();
    }

    @Override
    public C ariaLabel(Localizable label) {
        getComponent().setAriaLabel(label);
        return getConfigurator();
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }
}

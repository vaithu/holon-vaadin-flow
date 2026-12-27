package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasComponents;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.html.Div;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Read-only workflow map with HTML node cards and SVG connections.
 * Horizontal positions are supplied by the application. Vertical layout follows node declaration order.
 * Small screens always use vertical layout. This component is not a workflow engine or an editor.
 * Create it through {@link Components#workflowDiagram()}.
 */
@Tag("workflow-diagram")
@StyleSheet("context://workflow-diagram.css")
@JsModule("./workflow-diagram.js")
public class WorkflowDiagram extends Component implements HasSize, HasComponents {

    private static final long serialVersionUID = 1L;

    /** Preferred desktop layout; phones always render vertically. */
    public enum Orientation {
        HORIZONTAL, VERTICAL
    }

    /** Process steps and conditional decisions have distinct visual markers. */
    public enum Kind {
        STEP, DECISION
    }

    /** Presentation state, independent of application-specific business statuses. */
    public enum State {
        PENDING, CURRENT, COMPLETE, ERROR
    }

    /** Immutable node. Positions are non-negative coordinates in the diagram canvas. */
    public record Node(String id, Localizable title, Localizable detail, int x, int y, State state, Kind kind)
            implements Serializable {
        public Node {
            requireId(id);
            Objects.requireNonNull(title, "Node title must not be null");
            Objects.requireNonNull(state, "Node state must not be null");
            Objects.requireNonNull(kind, "Node kind must not be null");
            if (x < 0 || y < 0 || x > 1_000_000 || y > 1_000_000) {
                throw new IllegalArgumentException("Node coordinates must be between 0 and 1000000");
            }
        }

        public Node(String id, Localizable title, Localizable detail, int x, int y, State state) {
            this(id, title, detail, x, y, state, Kind.STEP);
        }

        public static Node at(String id, String title, String detail, int x, int y) {
            return at(id, Localizable.of(title), detail == null ? null : Localizable.of(detail), x, y);
        }

        public static Node at(String id, Localizable title, Localizable detail, int x, int y) {
            return new Node(id, title, detail, x, y, State.PENDING);
        }

        public Node state(State state) {
            return new Node(id, title, detail, x, y, state, kind);
        }

        /** Marks this node as a question whose outgoing links describe the possible outcomes. */
        public Node decision() {
            return new Node(id, title, detail, x, y, state, Kind.DECISION);
        }
    }

    /** Directed connection; a bottom exit is useful for exception branches. */
    public record Link(String source, String target, Localizable label, boolean bottomExit,
                       boolean dashedLine, AccentColor tone) implements Serializable {
        public Link {
            requireId(source);
            requireId(target);
            if (source.equals(target)) {
                throw new IllegalArgumentException("Self-links are not supported");
            }
            if (tone != null && tone != AccentColor.SUCCESS && tone != AccentColor.WARNING
                    && tone != AccentColor.ERROR && tone != AccentColor.INFO) {
                throw new IllegalArgumentException("Link tone must be a semantic accent color");
            }
        }

        public static Link between(String source, String target) {
            return new Link(source, target, null, false, false, null);
        }

        public Link label(String label) {
            return label(Localizable.of(label));
        }

        public Link label(Localizable label) {
            return new Link(source, target, label, bottomExit, dashedLine, tone);
        }

        public Link fromBottom() {
            return new Link(source, target, label, true, dashedLine, tone);
        }

        public Link dashed() {
            return new Link(source, target, label, bottomExit, true, tone);
        }

        public Link tone(AccentColor tone) {
            return new Link(source, target, label, bottomExit, dashedLine, tone);
        }
    }

    private List<Node> nodes = List.of();
    private List<Link> links = List.of();
    private Localizable ariaLabel = Localizable.of("Workflow diagram", "workflow.diagram");
    private boolean guided = true;

    public WorkflowDiagram() {
        addClassName(CssClasses.CLASS_WORKFLOW_DIAGRAM);
        getElement().setAttribute("role", "region");
        setOrientation(Orientation.HORIZONTAL);
    }

    /** Replaces the entire graph atomically, rejecting duplicate IDs and missing link endpoints. */
    public void setGraph(List<Node> nodes, List<Link> links) {
        List<Node> newNodes = List.copyOf(Objects.requireNonNull(nodes, "Nodes must not be null"));
        List<Link> newLinks = List.copyOf(Objects.requireNonNull(links, "Links must not be null"));
        Map<String, Node> byId = new LinkedHashMap<>();
        for (Node node : newNodes) {
            if (byId.putIfAbsent(node.id(), node) != null) {
                throw new IllegalArgumentException("Duplicate workflow node: " + node.id());
            }
        }
        for (Link link : newLinks) {
            if (!byId.containsKey(link.source()) || !byId.containsKey(link.target())) {
                throw new IllegalArgumentException("Unknown workflow link endpoint: "
                        + link.source() + " -> " + link.target());
            }
        }
        this.nodes = newNodes;
        this.links = newLinks;
        render();
    }

    public List<Node> getNodes() {
        return nodes;
    }

    public List<Link> getLinks() {
        return links;
    }

    public void setOrientation(Orientation orientation) {
        getElement().setAttribute("orientation",
                Objects.requireNonNull(orientation, "Orientation must not be null").name().toLowerCase(Locale.ROOT));
    }

    public Orientation getOrientation() {
        return Orientation.valueOf(getElement().getAttribute("orientation").toUpperCase(Locale.ROOT));
    }

    /** Shows current-stage guidance and labeled next steps above the diagram (enabled by default). */
    public void setGuided(boolean guided) {
        this.guided = guided;
        render();
    }

    public boolean isGuided() {
        return guided;
    }

    public void setAriaLabel(Localizable label) {
        ariaLabel = Objects.requireNonNull(label, "Accessible label must not be null");
        getElement().setAttribute("aria-label", localize(ariaLabel));
    }

    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        render();
    }

    private void render() {
        removeAll();
        getElement().setAttribute("aria-label", localize(ariaLabel));
        Map<String, Node> byId = new LinkedHashMap<>();
        nodes.forEach(n -> byId.put(n.id(), n));
        if (guided) {
            renderGuidance(byId);
        }
        var viewport = Components.div().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_VIEWPORT)
                .elementConfiguration(element -> {
                    element.setAttribute("tabindex", "0");
                    element.setAttribute("role", "group");
                    element.setAttribute("aria-label", localize(ariaLabel));
                }).build();
        var canvas = Components.div().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_CANVAS)
                .elementConfiguration(element -> element.setAttribute("role", "list")).build();
        var connectors = Components.div().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_CONNECTORS)
                .elementConfiguration(element -> element.setAttribute("aria-hidden", "true")).build();
        canvas.add(connectors);
        viewport.add(canvas);
        add(viewport);

        var relationships = Components.div().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_RELATIONSHIPS)
                .elementConfiguration(element -> element.setAttribute("role", "list")).build();
        for (int linkIndex = 0; linkIndex < links.size(); linkIndex++) {
            Link link = links.get(linkIndex);
            Node source = byId.get(link.source());
            Node target = byId.get(link.target());
            String tone = link.tone() == null ? "neutral" : link.tone().name().toLowerCase(Locale.ROOT);
            if (link.label() != null) {
                final int index = linkIndex;
                var label = Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_LABEL + " " + CssClasses.CLASS_WORKFLOW_DIAGRAM_LINK_PREFIX + tone)
                        .text(localize(link.label()))
                        .elementConfiguration(element -> element.setAttribute("data-link-index", Integer.toString(index)))
                        .build();
                canvas.add(label);
            }
            var relationship = Components.span().text(localize(source.title()) + " -> " + localize(target.title())
                    + (link.label() == null ? "" : ": " + localize(link.label())))
                    .elementConfiguration(element -> {
                        element.setAttribute("role", "listitem");
                        element.setAttribute("data-source", link.source());
                        element.setAttribute("data-target", link.target());
                        element.setAttribute("data-bottom-exit", Boolean.toString(link.bottomExit()));
                        element.setAttribute("data-dashed", Boolean.toString(link.dashedLine()));
                        element.setAttribute("data-tone", tone);
                    }).build();
            relationships.add(relationship);
        }
        for (Node node : nodes) {
            var card = Components.div().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_NODE + " " + CssClasses.CLASS_WORKFLOW_DIAGRAM_NODE_PREFIX
                    + node.state().name().toLowerCase(Locale.ROOT))
                    .elementConfiguration(element -> {
                        element.setAttribute("data-node-id", node.id());
                        element.setAttribute("data-x", Integer.toString(node.x()));
                        element.setAttribute("data-y", Integer.toString(node.y()));
                        element.setAttribute("role", "listitem");
                        if (node.state() == State.CURRENT) {
                            element.setAttribute("aria-current", "step");
                        }
                        if (node.kind() == Kind.DECISION) {
                            element.getClassList().add(CssClasses.CLASS_WORKFLOW_DIAGRAM_NODE_DECISION);
                        }
                    }).build();
            var state = Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_STATE)
                    .text(localize(stateLabel(node.state()))).build();
            if (node.kind() == Kind.DECISION) {
                card.add(Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_DECISION)
                        .text(localize(Localizable.of("Decision", "workflow.decision"))).build());
            }
            var title = Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_TITLE).text(localize(node.title())).build();
            card.add(state, title);
            if (node.detail() != null) {
                card.add(Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_DETAIL).text(localize(node.detail())).build());
            }
            if (node.kind() == Kind.DECISION || links.stream().filter(l -> l.source().equals(node.id())).count() > 1) {
                card.add(nextSteps(node, byId));
            }
            canvas.add(card);
        }
        add(relationships);
    }

    private void renderGuidance(Map<String, Node> byId) {
        for (Node current : nodes) {
            if (current.state() != State.CURRENT) {
                continue;
            }
            var guide = Components.div().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_GUIDE).build();
            guide.add(Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_GUIDE_HEADING)
                    .text(localize(Localizable.of("You are here", "workflow.youAreHere")) + ": "
                            + localize(current.title())).build());
            if (current.detail() != null) {
                guide.add(Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_GUIDE_DETAIL)
                        .text(localize(current.detail())).build());
            }
            guide.add(Components.span().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_GUIDE_HEADING)
                    .text(localize(Localizable.of("What happens next", "workflow.whatNext"))).build(),
                    nextSteps(current, byId));
            add(guide);
        }
    }

    private Div nextSteps(Node node, Map<String, Node> byId) {
        var outcomes = Components.div().styleName(CssClasses.CLASS_WORKFLOW_DIAGRAM_OUTCOMES)
                .elementConfiguration(element -> element.setAttribute("role", "list")).build();
        for (Link link : links) {
            if (!link.source().equals(node.id())) {
                continue;
            }
            var outcome = Components.span().text((link.label() == null ? "" : localize(link.label()) + ": ")
                    + localize(byId.get(link.target()).title()))
                    .elementConfiguration(element -> element.setAttribute("role", "listitem")).build();
            outcomes.add(outcome);
        }
        if (outcomes.getComponentCount() == 0) {
            var done = Components.span().text(localize(Localizable.of("No further steps", "workflow.noFurtherSteps")))
                    .elementConfiguration(element -> element.setAttribute("role", "listitem"))
                    .build();
            outcomes.add(done);
        }
        return outcomes;
    }

    private static Localizable stateLabel(State state) {
        return switch (state) {
            case PENDING -> Localizable.of("Upcoming", "workflow.state.pending");
            case CURRENT -> Localizable.of("Current step", "workflow.state.current");
            case COMPLETE -> Localizable.of("Completed", "workflow.state.complete");
            case ERROR -> Localizable.of("Needs attention", "workflow.state.error");
        };
    }

    private static String localize(Localizable text) {
        return LocalizationProvider.localize(text).orElse(text.getMessage());
    }

    private static void requireId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Workflow node ID must not be blank");
        }
    }
}

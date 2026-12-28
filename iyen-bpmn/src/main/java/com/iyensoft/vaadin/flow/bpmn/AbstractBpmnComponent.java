/*
 * Copyright 2026 IyenSoft.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.iyensoft.vaadin.flow.bpmn;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.DomEvent;
import com.vaadin.flow.component.EventData;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.shared.Registration;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Shared server-side plumbing for the BPMN components, wrapping the parts of the
 * <a href="https://bpmn.io">bpmn.io</a> toolkit that both the {@link BpmnDesigner} and the
 * {@link BpmnViewer} expose: loading a diagram, exporting it, zooming, and decorating elements with
 * runtime state.
 *
 * <h3>Asynchronous reads</h3>
 * Everything that reads state out of the browser returns a {@link CompletableFuture}, because the
 * value has to travel to the client and back. Those futures complete on a <strong>non-UI
 * thread</strong>: to touch components from the result, re-enter through
 * {@link com.vaadin.flow.component.UI#access(com.vaadin.flow.server.Command) UI.access(...)}.
 *
 * <pre>{@code
 * designer.getDiagramXml().thenAccept(xml ->
 *         ui.access(() -> {
 *             service.save(xml);
 *             Notification.show("Saved");
 *         }));
 * }</pre>
 *
 * <h3>Sizing</h3>
 * bpmn-js measures its container, so the component needs a resolved, non-zero height. Give it
 * {@link #setSizeFull()} and make sure every ancestor has a definite height — in a
 * a vertical {@code Layout}, that usually means growing the component with
 * {@code layout.setFlexGrow(component)}.
 *
 * @since 12.0.1
 */
public abstract class AbstractBpmnComponent extends Component implements HasSize, HasStyle {

    /** bpmn-js npm package version this module is built against. */
    static final String BPMN_JS_VERSION = "18.30.1";

    /** Single JavaScript module defining both custom elements. */
    static final String JS_MODULE = "./iyen-bpmn.js";

    /**
     * The last known document: what was loaded, or the latest edit snapshot reported by the
     * browser. Flow builds a brand-new DOM element when a component is re-attached (tab switch,
     * lazy content), so the client's own state is gone and this is what restores it.
     */
    private String currentXml;
    private boolean attachedBefore;

    protected AbstractBpmnComponent() {
        setSizeFull();
        addListener(DiagramSnapshotEvent.class, e -> {
            if (!e.getXml().isBlank()) {
                currentXml = e.getXml();
            }
        });
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        if (attachedBefore && currentXml != null) {
            getElement().callJsFunction("importDiagram", currentXml);
        }
        attachedBefore = true;
    }

    // =========================================================================
    // Diagram content
    // =========================================================================

    /**
     * Loads a BPMN 2.0 XML document into the component, replacing whatever it currently shows.
     * <p>
     * A {@code null} or blank document, or one that does not look like BPMN, is replaced by a
     * {@linkplain BpmnDiagrams#emptyDiagram() new empty diagram} rather than failing — which keeps
     * "open a record that has no diagram yet" from being a special case at every call site.
     * <p>
     * Import happens asynchronously in the browser. Listen for
     * {@link #addDiagramReadyListener(ComponentEventListener)} to know when it finished, and
     * {@link #addImportFailedListener(ComponentEventListener)} to hear about malformed documents.
     *
     * @param bpmnXml BPMN 2.0 XML, may be {@code null}
     */
    public void setDiagram(String bpmnXml) {
        currentXml = BpmnDiagrams.orEmpty(bpmnXml);
        getElement().callJsFunction("importDiagram", currentXml);
    }

    /**
     * Reads the current diagram back as formatted BPMN 2.0 XML.
     *
     * @return a future completing with the XML; completes exceptionally if the client cannot
     *         serialise the diagram
     */
    public CompletableFuture<String> getDiagramXml() {
        return getElement().callJsFunction("exportXml").toCompletableFuture(String.class);
    }

    /**
     * Renders the current diagram to standalone SVG — useful for thumbnails, printing and PDF
     * export.
     * <p>
     * The exported SVG contains the diagram only. The bpmn.io watermark is a sibling DOM element
     * rather than part of the diagram SVG, so it does not appear in the export.
     *
     * @return a future completing with the SVG document
     */
    public CompletableFuture<String> getDiagramSvg() {
        return getElement().callJsFunction("exportSvg").toCompletableFuture(String.class);
    }

    // =========================================================================
    // Viewport
    // =========================================================================

    /** Scales and centres the diagram so the whole of it is visible. */
    public void zoomToFit() {
        getElement().callJsFunction("zoomToFit");
    }

    /** Zooms in one step (20%), keeping the viewport centre. */
    public void zoomIn() {
        getElement().callJsFunction("zoomIn");
    }

    /** Zooms out one step (20%), keeping the viewport centre. */
    public void zoomOut() {
        getElement().callJsFunction("zoomOut");
    }

    /**
     * Sets an absolute zoom level.
     *
     * @param zoom scale factor, {@code 1.0} being 100%
     */
    public void setZoom(double zoom) {
        getElement().callJsFunction("setZoom", zoom);
    }

    // =========================================================================
    // Runtime decoration
    // =========================================================================

    /**
     * Applies a visual marker to one element, to show runtime state such as "the token is here" or
     * "this step failed".
     *
     * @param elementId BPMN element id
     * @param marker    marker to apply
     */
    public void addMarker(String elementId, BpmnMarker marker) {
        getElement().callJsFunction("addMarker", elementId, marker.getCssClass());
    }

    /**
     * Applies the same marker to several elements at once — one round trip rather than N.
     *
     * @param elementIds BPMN element ids; {@code null} or empty is a no-op
     * @param marker     marker to apply
     */
    public void addMarkers(Collection<String> elementIds, BpmnMarker marker) {
        if (elementIds == null || elementIds.isEmpty()) {
            return;
        }
        getElement().callJsFunction("addMarkers", String.join(",", elementIds), marker.getCssClass());
    }

    /**
     * Removes a marker from one element.
     *
     * @param elementId BPMN element id
     * @param marker    marker to remove
     */
    public void removeMarker(String elementId, BpmnMarker marker) {
        getElement().callJsFunction("removeMarker", elementId, marker.getCssClass());
    }

    /** Removes every marker this component has applied, from every element. */
    public void clearMarkers() {
        getElement().callJsFunction("clearMarkers");
    }

    /**
     * Attaches a small text badge to an element — a counter, an assignee name, a status word.
     * <p>
     * The text is HTML-escaped on the client, so it is safe to pass values that came from a
     * database or a user.
     *
     * @param elementId BPMN element id; unknown ids are ignored
     * @param text      badge text; {@code null} is treated as empty
     */
    public void addBadge(String elementId, String text) {
        getElement().callJsFunction("addBadge", elementId, (text == null) ? "" : text);
    }

    /**
     * Attaches a badge built from raw HTML, for the cases {@link #addBadge(String, String)} cannot
     * express — an icon, a coloured span, a two-line layout.
     * <p>
     * <strong>The markup is inserted into the page unescaped.</strong> Never pass unvalidated user
     * input or database content to this method; build the markup from values you control, and use
     * {@link #addBadge(String, String)} for anything dynamic.
     *
     * @param elementId BPMN element id; unknown ids are ignored
     * @param html      trusted badge markup
     */
    public void addOverlay(String elementId, String html) {
        getElement().callJsFunction("addOverlay", elementId, html);
    }

    /** Removes every overlay and badge this component has added. */
    public void clearOverlays() {
        getElement().callJsFunction("clearOverlays");
    }

    // =========================================================================
    // Localisation
    // =========================================================================

    /**
     * Translates the toolkit's own UI — palette tooltips, context pad labels, the replace menu.
     * <p>
     * Keys are the English source strings bpmn-js uses as translation templates, for example
     * {@code "Create task"}, {@code "Append task"}, {@code "Remove"}. Placeholders in the form
     * <code>{type}</code> are preserved and substituted by the toolkit. Anything not in the map
     * falls back to English, so a partial dictionary is fine.
     *
     * <pre>{@code
     * designer.setTranslations(Map.of(
     *         "Create task",             "Aufgabe erstellen",
     *         "Create start event",      "Startereignis erstellen",
     *         "Create gateway",          "Gateway erstellen",
     *         "Remove",                  "Entfernen"));
     * }</pre>
     *
     * @param translations template-to-text mapping; {@code null} or empty restores English
     */
    public void setTranslations(Map<String, String> translations) {
        getElement().callJsFunction("setTranslations", toJsonObject(translations));
    }

    /**
     * Minimal JSON object writer for the translation dictionary.
     * <p>
     * Deliberately dependency-free: the module needs no JSON library for this one call, and
     * hand-rolling the escaping here is safer than assuming which Jackson version is on the
     * classpath of the consuming application.
     */
    private static String toJsonObject(Map<String, String> map) {
        if (map == null || map.isEmpty()) {
            return "{}";
        }
        StringBuilder json = new StringBuilder(map.size() * 32).append('{');
        boolean first = true;
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            if (!first) {
                json.append(',');
            }
            first = false;
            appendJsonString(json, entry.getKey());
            json.append(':');
            appendJsonString(json, (entry.getValue() == null) ? "" : entry.getValue());
        }
        return json.append('}').toString();
    }

    private static void appendJsonString(StringBuilder out, String value) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"'  -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (c < 0x20 || c == '\u2028' || c == '\u2029') {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    // =========================================================================
    // Events common to designer and viewer
    // =========================================================================

    /** Debounced copy of the edited document, so the server can restore it after re-attachment. */
    @DomEvent("bpmn-snapshot")
    public static class DiagramSnapshotEvent extends ComponentEvent<AbstractBpmnComponent> {

        private final String xml;

        public DiagramSnapshotEvent(AbstractBpmnComponent source, boolean fromClient,
                @EventData("event.detail.xml") String xml) {
            super(source, fromClient);
            this.xml = (xml == null) ? "" : xml;
        }

        String getXml() {
            return xml;
        }
    }

    /** Fired once a diagram has been imported and laid out successfully. */
    @DomEvent("bpmn-ready")
    public static class DiagramReadyEvent extends ComponentEvent<AbstractBpmnComponent> {
        public DiagramReadyEvent(AbstractBpmnComponent source, boolean fromClient) {
            super(source, fromClient);
        }
    }

    /**
     * Fired when a document could not be imported — malformed XML, or BPMN the toolkit cannot
     * render. The component keeps showing whatever it had before.
     */
    @DomEvent("bpmn-import-error")
    public static class ImportFailedEvent extends ComponentEvent<AbstractBpmnComponent> {

        private final String message;

        public ImportFailedEvent(AbstractBpmnComponent source, boolean fromClient,
                @EventData("event.detail.message") String message) {
            super(source, fromClient);
            this.message = (message == null) ? "" : message;
        }

        /** @return the client-side error message, never {@code null}. */
        public String getMessage() {
            return message;
        }
    }

    /** Fired when the user clicks a diagram element, in both the designer and the viewer. */
    @DomEvent("bpmn-element-click")
    public static class ElementClickEvent extends ComponentEvent<AbstractBpmnComponent> {

        private final BpmnElement element;

        public ElementClickEvent(AbstractBpmnComponent source, boolean fromClient,
                @EventData("event.detail.id") String id,
                @EventData("event.detail.type") String type,
                @EventData("event.detail.name") String name,
                @EventData("event.detail.documentation") String documentation) {
            super(source, fromClient);
            this.element = new BpmnElement(id, type, name, documentation);
        }

        /** @return the clicked element, never {@code null}. */
        public BpmnElement getElement() {
            return element;
        }
    }

    /**
     * Adds a listener notified when a diagram finished importing.
     *
     * @param listener the listener
     * @return a registration for removing it
     */
    public Registration addDiagramReadyListener(ComponentEventListener<DiagramReadyEvent> listener) {
        return addListener(DiagramReadyEvent.class, listener);
    }

    /**
     * Adds a listener notified when a diagram failed to import.
     *
     * @param listener the listener
     * @return a registration for removing it
     */
    public Registration addImportFailedListener(ComponentEventListener<ImportFailedEvent> listener) {
        return addListener(ImportFailedEvent.class, listener);
    }

    /**
     * Adds a listener notified when the user clicks a diagram element.
     *
     * @param listener the listener
     * @return a registration for removing it
     */
    public Registration addElementClickListener(ComponentEventListener<ElementClickEvent> listener) {
        return addListener(ElementClickEvent.class, listener);
    }
}




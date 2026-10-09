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

import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.DomEvent;
import com.vaadin.flow.component.EventData;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.shared.Registration;

import java.util.Optional;

/**
 * An editable BPMN 2.0 process designer: a canvas with a palette, context pad, undo/redo and
 * direct editing, wrapping the bpmn-js {@code Modeler}.
 *
 * <h3>Minimal usage</h3>
 * <pre>{@code
 * BpmnDesigner designer = new BpmnDesigner();
 * designer.setDiagram(service.loadXml(processId));      // or leave empty for a new process
 *
 * designer.addDiagramChangedListener(e -> saveButton.setEnabled(true));
 *
 * saveButton.addClickListener(e -> designer.getDiagramXml()
 *         .thenAccept(xml -> ui.access(() -> service.save(xml))));
 * }</pre>
 *
 * <h3>Editing element properties</h3>
 * This component deliberately does <strong>not</strong> bundle the bpmn-js properties panel.
 * Process properties need entity pickers, bean lookups, role lists, validation and I18N — all of
 * which already exist on the server. Listen for the selection and drive your own form:
 *
 * <pre>{@code
 * designer.addElementSelectedListener(e -> e.getElement().ifPresentOrElse(
 *         element -> propertyForm.edit(element),
 *         propertyForm::clear));
 *
 * // write a change back into the diagram
 * designer.updateProperty(elementId, "name", "Approve order");
 * }</pre>
 *
 * <h3>Attribution</h3>
 * bpmn-js renders a "powered by bpmn.io" logo in the bottom-right corner of the canvas, which its
 * licence requires to stay fully visible and unobstructed. Keep toolbars and side panels clear of
 * that corner, and keep any overlay you add below {@code z-index: 100}. See the module README.
 *
 * @see BpmnViewer for a read-only, non-editable rendering
 * @since 12.0.1
 */
@Tag("iyen-bpmn-designer")
@NpmPackage(value = "bpmn-js", version = AbstractBpmnComponent.BPMN_JS_VERSION)
@JsModule(AbstractBpmnComponent.JS_MODULE)
public class BpmnDesigner extends AbstractBpmnComponent {

    /**
     * Creates a designer showing a new, empty executable process.
     */
    public BpmnDesigner() {
        this(BpmnDiagrams.emptyDiagram());
    }

    /**
     * Creates a designer showing the given diagram.
     *
     * @param bpmnXml BPMN 2.0 XML; {@code null} or blank starts a new empty process
     */
    public BpmnDesigner(String bpmnXml) {
        setDiagram(bpmnXml);
    }

    // =========================================================================
    // Editing
    // =========================================================================

    /** Undoes the last modelling command. */
    public void undo() {
        getElement().callJsFunction("undo");
    }

    /** Redoes the last undone modelling command. */
    public void redo() {
        getElement().callJsFunction("redo");
    }

    /**
     * Sets a BPMN attribute on one element, as though the user had edited it.
     * <p>
     * The change goes through the modelling command stack, so it participates in undo/redo and
     * fires {@link DiagramChangedEvent} like any other edit. Use the BPMN attribute name:
     * {@code "name"}, {@code "id"}, or an engine-specific one such as
     * {@code "flowable:assignee"}.
     *
     * @param elementId BPMN element id
     * @param name      attribute name
     * @param value     new value; {@code null} clears the attribute
     */
    public void updateProperty(String elementId, String name, String value) {
        getElement().callJsFunction("updateProperty", elementId, name, value);
    }

    /**
     * Restricts which palette entries the user can drag onto the canvas.
     * <p>
     * Pass the diagram-js action names, e.g. {@code "create.start-event"},
     * {@code "create.end-event"}, {@code "create.task"}, {@code "create.exclusive-gateway"},
     * {@code "create.participant-expanded"}, plus the tools {@code "hand-tool"},
     * {@code "lasso-tool"}, {@code "space-tool"}, {@code "global-connect-tool"}.
     * <p>
     * <strong>This is a UX affordance, not enforcement.</strong> Hiding a palette entry does not
     * stop a user changing an existing element's type through the context pad, nor does it stop
     * imported XML containing other element types. Treat validation on save/deploy as the place
     * where the supported subset is actually enforced.
     * <p>
     * Calling it with no arguments restores the full palette.
     *
     * @param paletteActions the allowed action names
     */
    public void setPaletteEntries(String... paletteActions) {
        String joined = (paletteActions == null || paletteActions.length == 0)
                ? "" : String.join(",", paletteActions);
        getElement().callJsFunction("setPaletteEntries", joined);
    }

    /**
     * The conservative palette this module recommends for executable processes: start and end
     * events, a task, an exclusive gateway, a pool, and the navigation tools.
     * <p>
     * It matches the element vocabulary real-world specification diagrams actually use, and maps
     * onto the BPMN subset a process engine executes predictably.
     */
    public void setRestrictedPalette() {
        setPaletteEntries(
                "hand-tool", "lasso-tool", "space-tool", "global-connect-tool",
                "create.start-event", "create.end-event",
                "create.task", "create.exclusive-gateway",
                "create.participant-expanded");
    }

    // =========================================================================
    // Events
    // =========================================================================

    /**
     * Fired whenever the diagram is modified — any command that lands on the undo stack. Use it to
     * drive a dirty flag and enable the save button.
     * <p>
     * It fires per command, so it can be chatty during a drag. Debounce if you act on it
     * expensively.
     */
    @DomEvent("bpmn-changed")
    public static class DiagramChangedEvent extends ComponentEvent<BpmnDesigner> {
        public DiagramChangedEvent(BpmnDesigner source, boolean fromClient) {
            super(source, fromClient);
        }
    }

    /**
     * Fired when the selection changes, including when it is cleared — in which case
     * {@link #getElement()} is empty.
     */
    @DomEvent("bpmn-selection")
    public static class ElementSelectedEvent extends ComponentEvent<BpmnDesigner> {

        // BpmnElement is a Serializable record, so this field needs no 'transient' — and marking
        // a final field transient would leave it null after deserialization.
        private final BpmnElement element;

        public ElementSelectedEvent(BpmnDesigner source, boolean fromClient,
                @EventData("event.detail.id") String id,
                @EventData("event.detail.type") String type,
                @EventData("event.detail.name") String name,
                @EventData("event.detail.documentation") String documentation) {
            super(source, fromClient);
            // The client sends an empty id to mean "nothing is selected".
            this.element = (id == null || id.isBlank())
                    ? null
                    : new BpmnElement(id, type, name, documentation);
        }

        /**
         * @return the newly selected element, or empty when the selection was cleared or more than
         *         one element is selected
         */
        public Optional<BpmnElement> getElement() {
            return Optional.ofNullable(element);
        }
    }

    /**
     * Adds a listener notified on every modelling change.
     *
     * @param listener the listener
     * @return a registration for removing it
     */
    public Registration addDiagramChangedListener(
            ComponentEventListener<DiagramChangedEvent> listener) {
        return addListener(DiagramChangedEvent.class, listener);
    }

    /**
     * Adds a listener notified when the selected element changes.
     *
     * @param listener the listener
     * @return a registration for removing it
     */
    public Registration addElementSelectedListener(
            ComponentEventListener<ElementSelectedEvent> listener) {
        return addListener(ElementSelectedEvent.class, listener);
    }
}



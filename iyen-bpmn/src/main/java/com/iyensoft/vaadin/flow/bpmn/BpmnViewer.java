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

import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;

/**
 * A read-only BPMN 2.0 diagram renderer with pan and zoom, wrapping the bpmn-js
 * {@code NavigatedViewer}. The user can explore the diagram but cannot change it.
 *
 * <h3>Two things this is for</h3>
 * <ol>
 *   <li><strong>Runtime monitoring</strong> — render a deployed process and decorate it with the
 *       live state of one instance, using {@link #addMarker(String, BpmnMarker)} and
 *       {@link #addOverlay(String, String)}.</li>
 *   <li><strong>Specification diagrams</strong> — render the {@code .bpmn} files that document how
 *       use cases fit together. These are ordinary BPMN with {@code isExecutable="false"} and no
 *       engine namespace, and need no process engine to be useful.</li>
 * </ol>
 *
 * <h3>Monitoring example</h3>
 * <pre>{@code
 * BpmnViewer viewer = new BpmnViewer();
 * viewer.setDiagram(repository.getProcessXml(definitionId));
 *
 * viewer.addDiagramReadyListener(e -> {
 *     viewer.addMarkers(runtime.completedActivityIds(instanceId), BpmnMarker.COMPLETED);
 *     viewer.addMarkers(runtime.activeActivityIds(instanceId),    BpmnMarker.ACTIVE);
 * });
 * }</pre>
 *
 * Decorate only after {@code bpmn-ready}: before the import finishes there are no elements to
 * decorate, and the calls are silently ignored.
 *
 * <h3>Specification diagram example</h3>
 * <pre>{@code
 * BpmnViewer viewer = new BpmnViewer(Files.readString(processPath));
 *
 * // tasks named "UC-004 Find Owners" link straight to the specification
 * viewer.addElementClickListener(e -> e.getElement().useCaseId()
 *         .ifPresent(id -> ui.navigate(UseCaseView.class, id)));
 * }</pre>
 *
 * <h3>Attribution</h3>
 * The viewer renders the same "powered by bpmn.io" logo as the designer, so the same layout
 * constraint applies: keep the bottom-right corner of the canvas clear. See the module README.
 *
 * @see BpmnDesigner for an editable canvas
 * @since 12.0.1
 */
@Tag("iyen-bpmn-viewer")
@NpmPackage(value = "bpmn-js", version = AbstractBpmnComponent.BPMN_JS_VERSION)
@JsModule(AbstractBpmnComponent.JS_MODULE)
public class BpmnViewer extends AbstractBpmnComponent {

    /** Creates an empty viewer. Call {@link #setDiagram(String)} to give it something to show. */
    public BpmnViewer() {
        // Nothing is imported until setDiagram is called, so the canvas starts blank.
    }

    /**
     * Creates a viewer showing the given diagram.
     *
     * @param bpmnXml BPMN 2.0 XML; {@code null} or blank shows an empty diagram
     */
    public BpmnViewer(String bpmnXml) {
        setDiagram(bpmnXml);
    }
}


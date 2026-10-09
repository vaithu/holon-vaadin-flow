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

/**
 * Visual markers that can be applied to a diagram element to convey runtime state.
 * <p>
 * Each constant maps to a CSS class applied by {@code canvas.addMarker(...)} on the client. The
 * corresponding styles ship with this module; applications may override them by targeting the same
 * class names.
 *
 * @see AbstractBpmnComponent#addMarker(String, BpmnMarker)
 * @since 12.0.1
 */
public enum BpmnMarker {

    /** The process token is currently at this element. */
    ACTIVE("iyen-bpmn-active"),

    /** This element has been executed and completed. */
    COMPLETED("iyen-bpmn-completed"),

    /** Execution of this element failed, or an incident is attached to it. */
    FAILED("iyen-bpmn-failed"),

    /** This element is skipped, unreachable, or otherwise not applicable. */
    SKIPPED("iyen-bpmn-skipped"),

    /** Generic emphasis, e.g. a search hit or a validation warning. */
    HIGHLIGHT("iyen-bpmn-highlight");

    private final String cssClass;

    BpmnMarker(String cssClass) {
        this.cssClass = cssClass;
    }

    /**
     * The CSS class applied to the element on the client.
     *
     * @return the CSS class name, never {@code null}
     */
    public String getCssClass() {
        return cssClass;
    }
}


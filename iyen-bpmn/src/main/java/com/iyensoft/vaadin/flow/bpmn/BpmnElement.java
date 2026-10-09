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

import java.io.Serializable;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An immutable snapshot of a BPMN diagram element, as reported by the client when the selection
 * changes or an element is clicked.
 * <p>
 * This is a <em>view</em> of the element at one moment, not a live handle. To change the element,
 * call {@link BpmnDesigner#updateProperty(String, String, String)} with its {@link #id()}.
 *
 * @param id            the BPMN element id, e.g. {@code "Activity_Approve"}; never {@code null}
 * @param type          the qualified BPMN type, e.g. {@code "bpmn:UserTask"}; never {@code null}
 * @param name          the element label; empty string when unnamed, never {@code null}
 * @param documentation the first {@code <bpmn:documentation>} entry; empty when absent, never
 *                      {@code null}
 * @since 12.0.1
 */
public record BpmnElement(String id, String type, String name, String documentation)
        implements Serializable {

    /**
     * Matches a leading use case identifier in an element name, e.g. {@code "UC-004 Find Owners"}.
     * <p>
     * This supports the common convention — used by the AI Unified Process reference diagrams — of
     * naming a task after the use case it realises, so a diagram can be rendered with each task
     * linking to its specification.
     */
    private static final Pattern USE_CASE_ID = Pattern.compile("^\\s*(UC-\\d+)\\b");

    /**
     * Canonicalising constructor: {@code null} names and documentation become empty strings, so
     * callers never have to null-check them.
     *
     * @throws IllegalArgumentException if {@code id} or {@code type} is {@code null} or blank
     */
    public BpmnElement {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("BPMN element id must not be null or blank");
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("BPMN element type must not be null or blank");
        }
        name = (name == null) ? "" : name;
        documentation = (documentation == null) ? "" : documentation;
    }

    /**
     * The BPMN type without its namespace prefix: {@code "bpmn:UserTask"} becomes
     * {@code "UserTask"}.
     *
     * @return the local type name, never {@code null}
     */
    public String simpleType() {
        int colon = type.indexOf(':');
        return (colon < 0) ? type : type.substring(colon + 1);
    }

    /**
     * Whether this element is of the given BPMN type, comparing ignoring any namespace prefix.
     *
     * @param bpmnType type to test, with or without prefix — {@code "UserTask"} and
     *                 {@code "bpmn:UserTask"} both match
     * @return whether the types are the same
     */
    public boolean isType(String bpmnType) {
        if (bpmnType == null) {
            return false;
        }
        int colon = bpmnType.indexOf(':');
        String simple = (colon < 0) ? bpmnType : bpmnType.substring(colon + 1);
        return simpleType().equalsIgnoreCase(simple);
    }

    /** @return whether this is a {@code bpmn:UserTask}. */
    public boolean isUserTask() {
        return isType("UserTask");
    }

    /** @return whether this is a {@code bpmn:ServiceTask}. */
    public boolean isServiceTask() {
        return isType("ServiceTask");
    }

    /** @return whether this is any kind of task (user, service, script, send, …). */
    public boolean isTask() {
        return simpleType().endsWith("Task");
    }

    /** @return whether this is any kind of gateway. */
    public boolean isGateway() {
        return simpleType().endsWith("Gateway");
    }

    /** @return whether this is any kind of event (start, end, boundary, intermediate). */
    public boolean isEvent() {
        return simpleType().endsWith("Event");
    }

    /** @return whether this is a sequence flow (a connection, not a node). */
    public boolean isSequenceFlow() {
        return isType("SequenceFlow");
    }

    /**
     * Extracts a leading use case identifier from the element {@linkplain #name() name}, if the
     * diagram follows the {@code "UC-004 Find Owners by Last Name"} convention.
     *
     * @return the use case id such as {@code "UC-004"}, or empty when the name does not start with
     *         one
     */
    public Optional<String> useCaseId() {
        Matcher m = USE_CASE_ID.matcher(name);
        return m.find() ? Optional.of(m.group(1)) : Optional.empty();
    }

    /**
     * A short human-readable label for logs and captions: the name when there is one, otherwise the
     * simple type and id.
     *
     * @return a display label, never {@code null}
     */
    public String displayLabel() {
        return name.isBlank() ? simpleType() + " (" + id + ")" : name;
    }
}


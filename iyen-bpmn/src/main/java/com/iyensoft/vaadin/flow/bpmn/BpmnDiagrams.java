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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Static helpers for producing and inspecting BPMN 2.0 XML documents.
 * <p>
 * This class deliberately performs only <em>lightweight, string level</em> inspection. It is a
 * convenience layer for the UI (deciding whether a diagram is blank, reading the process id for a
 * breadcrumb, and so on) and is <strong>not</strong> a BPMN parser or validator. Authoritative
 * parsing and validation belong to the process engine that consumes the XML.
 *
 * @since 12.0.1
 */
public final class BpmnDiagrams {

    /** BPMN 2.0 MODEL namespace. */
    public static final String NS_BPMN = "http://www.omg.org/spec/BPMN/20100524/MODEL";
    /** BPMN 2.0 diagram interchange namespace. */
    public static final String NS_BPMNDI = "http://www.omg.org/spec/BPMN/20100524/DI";
    /** Flowable extension namespace. */
    public static final String NS_FLOWABLE = "http://flowable.org/bpmn";

    /** Default process id used by {@link #emptyDiagram()}. */
    public static final String DEFAULT_PROCESS_ID = "Process_1";

    private static final Pattern PROCESS_ID_PATTERN =
            Pattern.compile("<(?:\\w+:)?process\\b[^>]*\\bid\\s*=\\s*\"([^\"]+)\"");

    private static final Pattern DEFINITIONS_PATTERN =
            Pattern.compile("<(?:\\w+:)?definitions\\b");

    /**
     * Template for a new, empty executable process containing a single start event.
     * {@code %1$s} is the process id.
     */
    private static final String EMPTY_TEMPLATE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                              xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                              xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                              xmlns:flowable="http://flowable.org/bpmn"
                              id="Definitions_%1$s"
                              targetNamespace="http://iyensoft.com/bpmn">
              <bpmn:process id="%1$s" name="%1$s" isExecutable="true">
                <bpmn:startEvent id="StartEvent_1" name="Start"/>
              </bpmn:process>
              <bpmndi:BPMNDiagram id="BPMNDiagram_1">
                <bpmndi:BPMNPlane id="BPMNPlane_1" bpmnElement="%1$s">
                  <bpmndi:BPMNShape id="BPMNShape_StartEvent_1" bpmnElement="StartEvent_1">
                    <dc:Bounds x="180" y="160" width="36" height="36"/>
                  </bpmndi:BPMNShape>
                </bpmndi:BPMNPlane>
              </bpmndi:BPMNDiagram>
            </bpmn:definitions>
            """;

    private BpmnDiagrams() {
        // static utility class
    }

    /**
     * Returns a new, empty executable process diagram using {@link #DEFAULT_PROCESS_ID}.
     *
     * @return BPMN 2.0 XML, never {@code null}
     */
    public static String emptyDiagram() {
        return emptyDiagram(DEFAULT_PROCESS_ID);
    }

    /**
     * Returns a new, empty executable process diagram with the given process id.
     *
     * @param processId the BPMN process id; must be a valid XML NCName
     * @return BPMN 2.0 XML, never {@code null}
     * @throws IllegalArgumentException if {@code processId} is {@code null}, blank, or contains
     *         characters that are illegal in an XML id
     */
    public static String emptyDiagram(String processId) {
        if (processId == null || processId.isBlank()) {
            throw new IllegalArgumentException("Process id must not be null or blank");
        }
        // Guard against XML injection through the id: BPMN ids are XML NCNames.
        if (!processId.matches("[A-Za-z_][A-Za-z0-9_.\\-]*")) {
            throw new IllegalArgumentException(
                    "Process id is not a valid XML NCName: '" + processId + "'");
        }
        return EMPTY_TEMPLATE.formatted(processId);
    }

    /**
     * Returns {@code true} if the given string looks like a BPMN definitions document.
     * <p>
     * This is a cheap shape check used to fail fast on obviously wrong input (an empty string, a
     * stack trace, an HTML error page). It does not validate the document against the BPMN schema.
     *
     * @param xml candidate XML, may be {@code null}
     * @return whether the input contains a {@code <definitions>} element
     */
    public static boolean looksLikeBpmn(String xml) {
        return xml != null && !xml.isBlank() && DEFINITIONS_PATTERN.matcher(xml).find();
    }

    /**
     * Extracts the id of the first {@code <process>} element in the document.
     *
     * @param xml BPMN 2.0 XML, may be {@code null}
     * @return the process id, or {@code null} if the document contains no process element
     */
    public static String readProcessId(String xml) {
        if (xml == null || xml.isBlank()) {
            return null;
        }
        Matcher m = PROCESS_ID_PATTERN.matcher(xml);
        return m.find() ? m.group(1) : null;
    }

    /**
     * Returns the given XML if it {@linkplain #looksLikeBpmn(String) looks like BPMN}, otherwise a
     * {@linkplain #emptyDiagram() new empty diagram}. Useful when loading possibly-null persisted
     * content into a designer.
     *
     * @param xml BPMN 2.0 XML, may be {@code null} or blank
     * @return usable BPMN 2.0 XML, never {@code null}
     */
    public static String orEmpty(String xml) {
        return looksLikeBpmn(xml) ? xml : emptyDiagram();
    }
}


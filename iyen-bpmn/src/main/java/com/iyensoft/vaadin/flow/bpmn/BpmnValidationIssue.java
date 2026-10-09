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

/**
 * One problem found by {@link BpmnValidator}.
 *
 * @param severity  how bad it is
 * @param elementId the offending BPMN element id, or empty when the problem concerns the document
 *                  as a whole; never {@code null}
 * @param rule      stable machine-readable rule identifier, e.g. {@code "user-task.no-assignee"} —
 *                  use this rather than the message when branching in code or filtering
 * @param message   human-readable explanation, never {@code null}
 * @since 12.0.1
 */
public record BpmnValidationIssue(
        Severity severity,
        String elementId,
        String rule,
        String message) implements Serializable {

    /** How seriously to take an issue. */
    public enum Severity {
        /**
         * The process is broken: it will not deploy, or it will behave unpredictably at runtime.
         * Block the save or deploy.
         */
        ERROR,
        /**
         * The process will deploy, but something is very probably wrong — a task nobody can claim,
         * a service task that does nothing. Show it; let the user decide.
         */
        WARNING,
        /** Worth mentioning, not worth blocking. */
        INFO
    }

    public BpmnValidationIssue {
        if (severity == null) {
            throw new IllegalArgumentException("severity must not be null");
        }
        if (rule == null || rule.isBlank()) {
            throw new IllegalArgumentException("rule must not be null or blank");
        }
        elementId = (elementId == null) ? "" : elementId;
        message = (message == null) ? "" : message;
    }

    static BpmnValidationIssue error(String elementId, String rule, String message) {
        return new BpmnValidationIssue(Severity.ERROR, elementId, rule, message);
    }

    static BpmnValidationIssue warning(String elementId, String rule, String message) {
        return new BpmnValidationIssue(Severity.WARNING, elementId, rule, message);
    }

    /** @return whether this issue should block a save or deploy. */
    public boolean isError() {
        return severity == Severity.ERROR;
    }

    /**
     * A one-line rendering suitable for a log or a notification.
     *
     * @return e.g. {@code "ERROR [Activity_1] user-task.no-assignee: ..."}
     */
    public String describe() {
        StringBuilder out = new StringBuilder(severity.name());
        if (!elementId.isEmpty()) {
            out.append(" [").append(elementId).append(']');
        }
        return out.append(' ').append(rule).append(": ").append(message).toString();
    }
}


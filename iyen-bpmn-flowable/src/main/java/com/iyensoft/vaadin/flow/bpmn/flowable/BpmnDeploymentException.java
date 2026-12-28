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

package com.iyensoft.vaadin.flow.bpmn.flowable;

import com.iyensoft.vaadin.flow.bpmn.BpmnValidationIssue;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Thrown by {@link BpmnDeployer} when a diagram is refused, either because it has validation
 * errors or because the engine itself could not parse it.
 * <p>
 * {@link #getIssues()} carries the structured findings so a UI can list them against their
 * elements instead of showing one opaque message.
 *
 * @since 12.0.1
 */
public class BpmnDeploymentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<BpmnValidationIssue> issues;

    public BpmnDeploymentException(String message, List<BpmnValidationIssue> issues) {
        super(message);
        this.issues = List.copyOf(issues);
    }

    public BpmnDeploymentException(String message, Throwable cause) {
        super(message, cause);
        this.issues = List.of();
    }

    /** Validation findings (errors and warnings); empty when the engine rejected the XML. */
    public List<BpmnValidationIssue> getIssues() {
        return issues;
    }

    /** One line per error, for logs and notifications. */
    public String describeErrors() {
        return issues.stream()
                .filter(BpmnValidationIssue::isError)
                .map(BpmnValidationIssue::describe)
                .collect(Collectors.joining("\n"));
    }
}

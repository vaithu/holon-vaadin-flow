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

/**
 * The outcome of a successful {@link BpmnDeployer#deploy} call.
 *
 * @param deploymentId  engine deployment id
 * @param definitionId  engine process definition id, unique per version
 * @param key           the process id in the XML; what you pass to
 *                      {@link WorkflowService#start}
 * @param name          process name
 * @param version       definition version; redeploying a changed diagram increments it
 * @param warnings      non-blocking validation findings
 *
 * @since 12.0.1
 */
public record DeployedProcess(
        String deploymentId,
        String definitionId,
        String key,
        String name,
        int version,
        List<BpmnValidationIssue> warnings) {
}

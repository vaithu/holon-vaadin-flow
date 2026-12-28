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

import com.iyensoft.vaadin.flow.bpmn.BpmnDiagrams;
import com.iyensoft.vaadin.flow.bpmn.BpmnValidationIssue;
import com.iyensoft.vaadin.flow.bpmn.BpmnValidator;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * Validates a BPMN diagram and deploys it to the Flowable engine.
 *
 * <p>The designer produces XML; this is the step that turns it into something runnable. It is
 * deliberately thin: the rules come from {@link BpmnValidator}, so the findings a user sees in the
 * designer are exactly the ones that gate deployment.
 *
 * <pre>{@code
 * designer.getDiagramXml().thenAccept(xml -> ui.access(() -> {
 *     try {
 *         DeployedProcess p = deployer.deploy(xml, "Invoice approval");
 *         Notification.show("Deployed " + p.key() + " v" + p.version());
 *     } catch (BpmnDeploymentException ex) {
 *         showIssues(ex.getIssues());
 *     }
 * }));
 * }</pre>
 *
 * <p>Deploying an unchanged diagram is a no-op that returns the existing version (duplicate
 * filtering), so a "Save and deploy" button can be pressed freely without minting versions.
 *
 * @since 12.0.1
 */
public class BpmnDeployer {

    private final RepositoryService repositoryService;
    private final BpmnValidator validator;

    public BpmnDeployer(RepositoryService repositoryService, BpmnValidator validator) {
        this.repositoryService = repositoryService;
        this.validator = validator;
    }

    /**
     * Validates and deploys.
     *
     * @param bpmnXml        a BPMN 2.0 document with one executable process
     * @param deploymentName display name for the deployment; falls back to the process id
     * @return the deployed process definition
     * @throws BpmnDeploymentException if validation reports an error or the engine rejects the XML
     */
    public DeployedProcess deploy(String bpmnXml, String deploymentName) {
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new BpmnDeploymentException("No BPMN document was provided", List.of());
        }
        List<BpmnValidationIssue> issues = validator.validate(bpmnXml);
        if (issues.stream().anyMatch(BpmnValidationIssue::isError)) {
            throw new BpmnDeploymentException("The diagram has validation errors and was not deployed", issues);
        }

        String processId = BpmnDiagrams.readProcessId(bpmnXml);
        if (processId == null) {
            throw new BpmnDeploymentException("The diagram has no process id", issues);
        }
        String name = deploymentName == null || deploymentName.isBlank() ? processId : deploymentName;

        Deployment deployment;
        try {
            deployment = repositoryService.createDeployment()
                    .name(name)
                    // The engine decides a resource is BPMN from its suffix.
                    .addString(processId + ".bpmn20.xml", bpmnXml)
                    .enableDuplicateFiltering()
                    .deploy();
        } catch (RuntimeException ex) {
            // Flowable's own parser is stricter than any linter; surface its message.
            throw new BpmnDeploymentException("The engine rejected the diagram: " + ex.getMessage(), ex);
        }

        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .deploymentId(deployment.getId())
                .list().stream().findFirst()
                .orElseThrow(() -> new BpmnDeploymentException(
                        "Deployment succeeded but contains no executable process. "
                        + "Check that the process has isExecutable=\"true\".", issues));

        return new DeployedProcess(deployment.getId(), definition.getId(), definition.getKey(),
                definition.getName(), definition.getVersion(),
                issues.stream().filter(i -> !i.isError()).toList());
    }

    /**
     * The BPMN XML of the latest deployed version of a process, e.g. to load it back into a
     * {@code BpmnDesigner} or render it in a {@code BpmnViewer}.
     */
    public Optional<String> latestXml(String processKey) {
        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(processKey)
                .latestVersion()
                .singleResult();
        if (definition == null) {
            return Optional.empty();
        }
        try (InputStream in = repositoryService.getProcessModel(definition.getId())) {
            return Optional.of(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the model of " + definition.getId(), ex);
        }
    }

    /** Latest deployed version of each process, for a "definitions" listing. */
    public List<ProcessDefinition> latestDefinitions() {
        return repositoryService.createProcessDefinitionQuery()
                .latestVersion()
                .orderByProcessDefinitionName().asc()
                .list();
    }
}

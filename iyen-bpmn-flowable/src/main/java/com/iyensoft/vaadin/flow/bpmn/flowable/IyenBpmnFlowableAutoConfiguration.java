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

import com.iyensoft.vaadin.flow.bpmn.BpmnValidator;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Registers {@link BpmnDeployer} and {@link WorkflowService} on top of the engine beans that
 * Flowable's own Spring Boot starter provides. Every bean backs off if you define your own.
 *
 * <p>The engine itself is configured by Flowable's starter against your application
 * {@code DataSource}; the properties that matter most are:
 * <pre>
 * flowable.database-schema-update=true      # create/upgrade the ACT_* tables on startup
 * flowable.async-executor-activate=true     # run timers and async continuations
 * flowable.history-level=audit              # needed for ActivityState (the default)
 * </pre>
 *
 * @since 12.0.1
 */
@AutoConfiguration(afterName = "org.flowable.spring.boot.ProcessEngineAutoConfiguration")
@ConditionalOnClass(RepositoryService.class)
public class IyenBpmnFlowableAutoConfiguration {

    /**
     * The linter used before every deployment. Define your own {@link BpmnValidator} bean to
     * restrict the supported element types, e.g.
     * {@code new BpmnValidator().withSupportedTypes(Set.of("startEvent", ...))}.
     */
    @Bean
    @ConditionalOnMissingBean
    public BpmnValidator bpmnValidator() {
        return new BpmnValidator();
    }

    @Bean
    @ConditionalOnMissingBean
    public BpmnDeployer bpmnDeployer(RepositoryService repositoryService, BpmnValidator validator) {
        return new BpmnDeployer(repositoryService, validator);
    }

    @Bean
    @ConditionalOnMissingBean
    public WorkflowService workflowService(RuntimeService runtimeService, TaskService taskService,
                                           HistoryService historyService) {
        return new WorkflowService(runtimeService, taskService, historyService);
    }
}

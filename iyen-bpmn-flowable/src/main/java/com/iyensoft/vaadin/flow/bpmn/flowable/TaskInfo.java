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

import java.time.Instant;
import java.util.Map;

/**
 * A user task waiting for a person, in a shape that is safe to hand to a Vaadin grid: plain
 * values, no engine objects.
 *
 * @param taskId        engine task id; pass to {@link WorkflowService#complete}
 * @param name          task name from the diagram, e.g. "Manager approval"
 * @param activityId    the diagram element id; use it to highlight the task in a viewer
 * @param businessKey   the key the process was started with, typically your entity id
 * @param processKey    the process definition key
 * @param assignee      who has claimed it, or {@code null} while it is still unclaimed
 * @param created       when the task was created
 * @param variables     the process variables, for showing context such as the amount
 *
 * @since 12.0.1
 */
public record TaskInfo(
        String taskId,
        String name,
        String activityId,
        String businessKey,
        String processKey,
        String assignee,
        Instant created,
        Map<String, Object> variables) {

    /** {@code true} when somebody has claimed the task. */
    public boolean isClaimed() {
        return assignee != null;
    }
}

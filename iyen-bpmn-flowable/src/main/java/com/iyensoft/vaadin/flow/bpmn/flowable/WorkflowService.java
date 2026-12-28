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

import org.flowable.common.engine.api.FlowableTaskAlreadyClaimedException;
import org.flowable.common.engine.impl.identity.Authentication;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.task.api.TaskQuery;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The runtime side of a workflow: start a process, show people their tasks, record their
 * decisions, and report where an instance is.
 *
 * <p>This is the layer a Vaadin view talks to. It returns plain records ({@link TaskInfo},
 * {@link ActivityState}) rather than engine objects, so nothing Flowable-specific leaks into the
 * UI and results can go straight into a grid.
 *
 * <h3>Identity</h3>
 * Flowable stores user and group ids as plain strings and does not own your users. Every method
 * that acts <em>for</em> someone takes the user id and that user's groups from the caller, which
 * is expected to read them from its own security context (Spring Security, the Holon realm...).
 * The groups are matched against {@code flowable:candidateGroups} in the diagram.
 *
 * <h3>Business key</h3>
 * {@link #start} takes a business key, typically your entity id ("INV-1001"). It is the join
 * between the engine and your own tables: the engine never copies your invoice, it just remembers
 * the key, and you load the row yourself.
 *
 * @since 12.0.1
 */
public class WorkflowService {

    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final HistoryService historyService;

    public WorkflowService(RuntimeService runtimeService, TaskService taskService,
                           HistoryService historyService) {
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.historyService = historyService;
    }

    // ── Start ────────────────────────────────────────────────────────────────

    /**
     * Starts a process instance.
     *
     * @param processKey  the process id in the diagram
     * @param businessKey your entity id; must be unique per process for state lookups to be exact
     * @param starterId   who started it; available in the diagram as {@code flowable:initiator}
     * @param variables   process variables used by conditions and delegates, e.g. {@code amount}
     * @return the engine's process instance id
     */
    public String start(String processKey, String businessKey, String starterId,
                        Map<String, Object> variables) {
        requireText(processKey, "processKey");
        requireText(businessKey, "businessKey");
        String previous = Authentication.getAuthenticatedUserId();
        Authentication.setAuthenticatedUserId(starterId);
        try {
            return runtimeService.createProcessInstanceBuilder()
                    .processDefinitionKey(processKey)
                    .businessKey(businessKey)
                    .variables(variables == null ? Map.of() : variables)
                    .start()
                    .getId();
        } finally {
            Authentication.setAuthenticatedUserId(previous);
        }
    }

    // ── Task inbox ───────────────────────────────────────────────────────────

    /**
     * Tasks this user can act on: ones assigned to them, plus unclaimed ones offered to any of
     * their groups. Tasks already claimed by someone else are excluded.
     */
    public List<TaskInfo> inbox(String userId, Collection<String> groups) {
        return inbox(userId, groups, MAX_INBOX);
    }

    /** Upper bound for {@link #inbox(String, Collection)}, so a huge backlog cannot exhaust memory. */
    static final int MAX_INBOX = 500;

    /**
     * Like {@link #inbox(String, Collection)} with an explicit cap on the number of tasks read
     * (oldest first).
     */
    public List<TaskInfo> inbox(String userId, Collection<String> groups, int maxResults) {
        requireText(userId, "userId");
        List<Task> tasks = visibleTasks(userId, groups).includeProcessVariables()
                .orderByTaskCreateTime().asc().listPage(0, Math.max(1, maxResults));
        List<Task> mine = tasks.stream()
                .filter(t -> t.getAssignee() == null || t.getAssignee().equals(userId))
                .toList();
        if (mine.isEmpty()) {
            return List.of();
        }

        // One query for all the business keys instead of one per row.
        Set<String> instanceIds = mine.stream().map(Task::getProcessInstanceId).collect(Collectors.toSet());
        Map<String, ProcessInstance> instances = runtimeService.createProcessInstanceQuery()
                .processInstanceIds(instanceIds)
                .list().stream()
                .collect(Collectors.toMap(ProcessInstance::getId, p -> p));

        return mine.stream().map(t -> {
            ProcessInstance pi = instances.get(t.getProcessInstanceId());
            return new TaskInfo(
                    t.getId(),
                    t.getName(),
                    t.getTaskDefinitionKey(),
                    pi == null ? null : pi.getBusinessKey(),
                    pi == null ? null : pi.getProcessDefinitionKey(),
                    t.getAssignee(),
                    t.getCreateTime().toInstant(),
                    t.getProcessVariables() == null ? new HashMap<>() : new HashMap<>(t.getProcessVariables()));
        }).toList();
    }

    /**
     * Records a person's decision and moves the process on.
     * <p>
     * The user must be able to see the task (assigned to them, or offered to one of their groups);
     * otherwise this throws instead of letting anyone complete any task id they can guess. An
     * unclaimed task is claimed first, so the audit trail shows who decided.
     *
     * @param variables the decision, e.g. {@code Map.of("managerApproved", true)}; becomes
     *                  process variables that gateway conditions can read
     * @param comment   optional free text, kept in the task history
     * @throws SecurityException if the user may not act on this task
     */
    public void complete(String taskId, String userId, Collection<String> groups,
                         Map<String, Object> variables, String comment) {
        requireText(taskId, "taskId");
        requireText(userId, "userId");
        Task task = visibleTasks(userId, groups).taskId(taskId).singleResult();
        if (task == null || (task.getAssignee() != null && !task.getAssignee().equals(userId))) {
            throw new SecurityException("User '" + userId + "' may not complete task " + taskId);
        }

        String previous = Authentication.getAuthenticatedUserId();
        Authentication.setAuthenticatedUserId(userId);
        try {
            if (task.getAssignee() == null) {
                try {
                    taskService.claim(taskId, userId);
                } catch (FlowableTaskAlreadyClaimedException ex) {
                    // Someone else won the race between our check and the claim.
                    throw new SecurityException("Task " + taskId + " was claimed by another user", ex);
                }
            }
            if (comment != null && !comment.isBlank()) {
                taskService.addComment(taskId, task.getProcessInstanceId(), comment);
            }
            taskService.complete(taskId, variables == null ? Map.of() : variables);
        } finally {
            Authentication.setAuthenticatedUserId(previous);
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    /** Matches tasks assigned to the user, or offered to any of their groups. */
    private TaskQuery visibleTasks(String userId, Collection<String> groups) {
        TaskQuery query = taskService.createTaskQuery().active();
        if (groups == null || groups.isEmpty()) {
            // The engine rejects an empty group list, so fall back to assignment only.
            return query.taskAssignee(userId);
        }
        return query.or().taskAssignee(userId).taskCandidateGroupIn(groups).endOr();
    }

    // ── Live state ───────────────────────────────────────────────────────────

    /**
     * Where the instance with this business key is, for decorating a viewer. Works for running
     * and finished instances, and returns the most recent one if the key was reused.
     */
    public Optional<ActivityState> activityState(String processKey, String businessKey) {
        requireText(processKey, "processKey");
        requireText(businessKey, "businessKey");
        List<HistoricProcessInstance> instances = historyService.createHistoricProcessInstanceQuery()
                .processDefinitionKey(processKey)
                .processInstanceBusinessKey(businessKey)
                .orderByProcessInstanceStartTime().desc()
                .list();
        if (instances.isEmpty()) {
            return Optional.empty();
        }
        HistoricProcessInstance instance = instances.getFirst();

        Set<String> completed = new HashSet<>();
        Set<String> active = new HashSet<>();
        for (HistoricActivityInstance a : historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(instance.getId()).list()) {
            (a.getEndTime() == null ? active : completed).add(a.getActivityId());
        }
        // A loop can leave an element both finished and running; running wins.
        completed.removeAll(active);

        return Optional.of(new ActivityState(instance.getId(), processKey, completed, active,
                instance.getEndTime() != null));
    }
}

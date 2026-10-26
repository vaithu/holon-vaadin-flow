package com.holonplatform.workflow;

import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.persistence.memory.InMemoryApprovalTaskRepository;
import com.holonplatform.workflow.core.persistence.memory.InMemoryWorkflowDefinitionRepository;
import com.holonplatform.workflow.core.persistence.memory.InMemoryWorkflowRepository;
import com.holonplatform.workflow.core.persistence.memory.InMemoryWorkflowTransitionRepository;
import com.holonplatform.workflow.core.rule.RuleFactory;
import com.holonplatform.workflow.event.WorkflowEvent;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test fixture: an engine on in-memory repositories with a controllable
 * clock, a scripted user directory and an event recorder.
 * <p>
 * Cast: {@code alice} (creates documents; sales; managed by bob),
 * {@code bob} (role manager; managed by carol), {@code carol} (role director),
 * {@code dave} (role manager), {@code fin} (role finance; department finance).
 */
public class Env {

    public static final String T1 = "tenant-1";
    public static final String T2 = "tenant-2";

    public static class TestDoc extends WorkflowDocument {
    }

    public static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-05T09:00:00Z");

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }

        public void advance(Duration d) { now = now.plus(d); }
    }

    public static class TestDirectory implements ApproverDirectory {
        final Map<String, Set<String>> roles = new HashMap<>();
        final Map<String, String> departments = new HashMap<>();
        final Map<String, String> managers = new HashMap<>();

        @Override public Set<String> rolesOf(String tenantId, String userId) { return roles.getOrDefault(userId, Set.of()); }
        @Override public Optional<String> departmentOf(String tenantId, String userId) { return Optional.ofNullable(departments.get(userId)); }
        @Override public Optional<String> managerOf(String tenantId, String userId) { return Optional.ofNullable(managers.get(userId)); }
    }

    /** Records every published event, in order. */
    public static class Recorder {
        public final List<WorkflowEvent> events = new ArrayList<>();

        public <E extends WorkflowEvent> List<E> of(Class<E> type) {
            return events.stream().filter(type::isInstance).map(type::cast).toList();
        }

        public List<String> names() {
            return events.stream().map(e -> e.getClass().getSimpleName()).toList();
        }
    }

    public final MutableClock clock = new MutableClock();
    public final InMemoryWorkflowRepository<TestDoc> docs = new InMemoryWorkflowRepository<>(clock, null);
    public final InMemoryApprovalTaskRepository tasks = new InMemoryApprovalTaskRepository();
    public final InMemoryWorkflowTransitionRepository transitions = new InMemoryWorkflowTransitionRepository();
    public final InMemoryWorkflowDefinitionRepository definitions = new InMemoryWorkflowDefinitionRepository();
    public final TestDirectory directory = new TestDirectory();
    public final Recorder recorder = new Recorder();
    public final RuleFactory ruleFactory = new RuleFactory();
    public DefaultWorkflowEngine<TestDoc> engine;
    private final AtomicInteger counter = new AtomicInteger();

    public Env() {
        this(false, TransactionRunner.NONE);
    }

    public Env(boolean allowSelfApproval, TransactionRunner tx) {
        directory.roles.put("bob", Set.of("manager"));
        directory.roles.put("dave", Set.of("manager"));
        directory.roles.put("carol", Set.of("director"));
        directory.roles.put("fin", Set.of("finance"));
        directory.departments.put("alice", "sales");
        directory.departments.put("fin", "finance");
        directory.managers.put("alice", "bob");
        directory.managers.put("bob", "carol");

        engine = DefaultWorkflowEngine.builder(docs, transitions, tasks, definitions)
                .approverDirectory(directory)
                .ruleFactory(ruleFactory)
                .transactionRunner(tx)
                .clock(clock)
                .allowSelfApproval(allowSelfApproval)
                .build();
        engine.registerListener(recorder.events::add);
    }

    /** Publishes {@code type} for tenant with approvals on and the given rules. */
    public Env define(String tenant, String type, RuleDefinition... rules) {
        engine.publishWorkflowDefinition(tenant,
                WorkflowDefinition.singleStage(tenant, type, true, List.of(rules)));
        return this;
    }

    /** Publishes a multi-stage definition for the given (tenant, type). */
    public Env publishStages(String tenant, String type, com.holonplatform.workflow.core.model.ApprovalStage... stages) {
        engine.publishWorkflowDefinition(tenant,
                new WorkflowDefinition(tenant, type, true, List.of(stages)));
        return this;
    }

    public TestDoc draft(String tenant, String creator, String type, String amount) {
        TestDoc d = new TestDoc();
        d.setTenantId(tenant);
        d.setDocumentType(type);
        d.setDocumentNumber(type.toUpperCase() + "-" + counter.incrementAndGet());
        d.setCreatedBy(creator);
        d.setAmount(amount == null ? null : new BigDecimal(amount));
        return docs.save(d);
    }

    public TestDoc reload(TestDoc d) {
        return docs.findById(d.getTenantId(), d.getId()).orElseThrow();
    }

    public WorkflowState stateOf(TestDoc d) {
        return reload(d).getState();
    }

    public List<ApprovalTask> tasksOf(TestDoc d) {
        return tasks.findByDocumentId(d.getTenantId(), d.getId());
    }

    public List<ApprovalTask> tasksOf(TestDoc d, ApprovalTask.Status status) {
        return tasksOf(d).stream().filter(t -> t.getStatus() == status).toList();
    }

    /** Submitted document that needs manager approval (amount over 10000). */
    public TestDoc pendingManagerApproval() {
        define(T1, "order", RuleDefinition.amount("10000", "manager"));
        TestDoc d = draft(T1, "alice", "order", "12500");
        engine.submitDocument(T1, d.getId(), "alice");
        recorder.events.clear();
        return d;
    }
}

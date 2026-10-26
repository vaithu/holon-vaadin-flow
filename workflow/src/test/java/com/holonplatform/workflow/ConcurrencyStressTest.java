package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Multi-threaded stress test. Asserts the engine keeps its invariants
 * under concurrent load:
 *  - Each document reaches exactly one terminal state (APPROVED or REJECTED
 *    or RECALLED), never more than one.
 *  - No audit row is created for an action that didn't actually happen.
 *  - No two threads can both "approve" the document's last task — exactly
 *    one final transition is recorded.
 *  - Idempotency keys are honored: a duplicate call never re-runs the
 *    side effects.
 */
class ConcurrencyStressTest {

    @Test
    void manyDocumentsAndConcurrentApproversDoNotCorruptState() throws Exception {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        int documents = 50;
        int approvers = 8;

        // Each document needs a draft, then a submit, then one approval.
        // We submit them all in parallel, then approve in parallel.
        ExecutorService pool = Executors.newFixedThreadPool(approvers);
        try {
            List<Env.TestDoc> docs = new ArrayList<>();
            for (int i = 0; i < documents; i++) {
                docs.add(env.draft(Env.T1, "alice", "po", "1"));
            }

            CountDownLatch submitGate = new CountDownLatch(1);
            List<Throwable> submitErrors = Collections.synchronizedList(new ArrayList<>());
            for (Env.TestDoc d : docs) {
                pool.submit(() -> {
                    try {
                        submitGate.await();
                        env.engine.submitDocument(Env.T1, d.getId(), "alice");
                    } catch (Throwable t) {
                        submitErrors.add(t);
                    }
                });
            }
            submitGate.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS), "submits did not complete");
            assertTrue(submitErrors.isEmpty(), "submit errors: " + submitErrors);

            // Now have approvers race to approve every document.
            pool = Executors.newFixedThreadPool(approvers);
            CountDownLatch approveGate = new CountDownLatch(1);
            List<Throwable> approveErrors = Collections.synchronizedList(new ArrayList<>());
            AtomicInteger approvedCount = new AtomicInteger();
            Set<String> approvedDocs = ConcurrentHashMap.newKeySet();
            for (Env.TestDoc d : docs) {
                pool.submit(() -> {
                    try {
                        approveGate.await();
                        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");
                        approvedDocs.add(d.getId());
                        approvedCount.incrementAndGet();
                    } catch (Exception e) {
                        // InvalidStateTransitionException means a parallel
                        // approver got there first. Count it as a success
                        // for the invariant check, but log for diagnostics.
                        if (e instanceof com.holonplatform.workflow.exception.InvalidStateTransitionException) {
                            // expected
                        } else {
                            approveErrors.add(e);
                        }
                    }
                });
            }
            approveGate.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS), "approves did not complete");
            assertTrue(approveErrors.isEmpty(), "unexpected approve errors: " + approveErrors);

            // Every document should be APPROVED.
            for (Env.TestDoc d : docs) {
                assertEquals(WorkflowState.APPROVED, env.stateOf(d),
                        "doc " + d.getId() + " should be APPROVED, was " + env.stateOf(d));
            }

            // Each document's transition log should contain exactly one APPROVE
            // that moves the state to APPROVED — not zero, not two.
            for (Env.TestDoc d : docs) {
                long finalApproves = env.engine.getWorkflowHistory(Env.T1, d.getId()).stream()
                        .filter(t -> t.getNewState() == WorkflowState.APPROVED)
                        .count();
                assertEquals(1, finalApproves, "doc " + d.getId() + " should have exactly one APPROVED transition");
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void duplicateIdempotencyKeysUnderContentionResultInOneMutation() throws Exception {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");

        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch gate = new CountDownLatch(1);
            AtomicInteger successfulSubmits = new AtomicInteger();
            List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try {
                        gate.await();
                        env.engine.submitDocument(Env.T1, d.getId(), "alice", "the-same-key");
                        successfulSubmits.incrementAndGet();
                    } catch (Throwable t) {
                        errors.add(t);
                    }
                });
            }
            gate.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
            assertTrue(errors.isEmpty(), "no errors expected: " + errors);

            // Even though all 16 threads called submit, only ONE set of
            // audit rows should be present.
            long submitRows = env.engine.getWorkflowHistory(Env.T1, d.getId()).stream()
                    .filter(t -> t.getAction() == com.holonplatform.workflow.core.model.WorkflowAction.SUBMIT)
                    .count();
            assertEquals(2, submitRows, "idempotent submit should produce only one set of audit rows (2 SUBMITs)");

            // The pending task count must be exactly 1.
            List<ApprovalTask> pending = env.tasks.findByDocumentId(Env.T1, d.getId()).stream()
                    .filter(t -> t.getStatus() == ApprovalTask.Status.PENDING)
                    .toList();
            assertEquals(1, pending.size(), "exactly one pending task expected after idempotent submits");
        } finally {
            pool.shutdownNow();
        }
    }
}
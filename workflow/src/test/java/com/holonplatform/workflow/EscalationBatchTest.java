package com.holonplatform.workflow;

import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.RuleDefinition;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Escalation runs in one transaction per call, regardless of how many tasks
 * are overdue. Verifies the contract via a counting TransactionRunner so the
 * test can attribute the number of begin/commit pairs to engine operations.
 */
class EscalationBatchTest {

    /** Counts begins/commits so the test can assert one transaction per engine call. */
    static final class CountingTx implements TransactionRunner {
        final AtomicInteger begin = new AtomicInteger();
        final AtomicInteger commit = new AtomicInteger();

        @Override public <T> T execute(java.util.function.Supplier<T> work) {
            begin.incrementAndGet();
            T result = work.get();
            commit.incrementAndGet();
            return result;
        }
    }

    @Test
    void multipleOverdueTasksEscalateInOneTransaction() {
        CountingTx tx = new CountingTx();
        Env env = new Env(false, tx);
        env.define(Env.T1, "order", RuleDefinition.role("order", "manager").withEscalation(1, "director"));

        // Three overdue docs at the same time.
        List<Env.TestDoc> docs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
            env.engine.submitDocument(Env.T1, d.getId(), "alice");
            docs.add(d);
        }
        int beginsAfterSubmits = tx.begin.get(); // 3
        env.clock.advance(Duration.ofDays(2));

        List<String> escalated = env.engine.escalateOverdueTasks(Env.T1);
        assertEquals(3, escalated.size(), "every overdue task should be escalated");
        assertEquals(beginsAfterSubmits + 1, tx.begin.get(),
                "the whole batch must run in a single transaction");
        assertEquals(beginsAfterSubmits + 1, tx.commit.get(), "every begin must commit (no failure here)");

        for (Env.TestDoc d : docs) {
            assertEquals(1, env.tasksOf(d, ApprovalTask.Status.ESCALATED).size());
            assertEquals(1, env.tasksOf(d, ApprovalTask.Status.PENDING).size(),
                    "each doc should have one fresh PENDING task for the director");
        }
    }

    @Test
    void escalatingNothingStillGoesThroughOneTransaction() {
        CountingTx tx = new CountingTx();
        Env env = new Env(false, tx);
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager")); // no escalation role

        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.clock.advance(Duration.ofDays(365));

        int beginsBefore = tx.begin.get();
        List<String> escalated = env.engine.escalateOverdueTasks(Env.T1);
        assertEquals(List.of(), escalated);
        assertEquals(beginsBefore + 1, tx.begin.get(),
                "even a no-op escalation must still take a transaction, so callers can rely on the boundary");
    }

    @Test
    void escalatingASingleOverdueTaskUsesExactlyOneTransaction() {
        CountingTx tx = new CountingTx();
        Env env = new Env(false, tx);
        env.define(Env.T1, "order", RuleDefinition.role("order", "manager").withEscalation(1, "director"));

        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.clock.advance(Duration.ofDays(2));

        int beginsBefore = tx.begin.get();
        List<String> escalated = env.engine.escalateOverdueTasks(Env.T1);
        assertEquals(1, escalated.size());
        assertEquals(beginsBefore + 1, tx.begin.get());
    }
}

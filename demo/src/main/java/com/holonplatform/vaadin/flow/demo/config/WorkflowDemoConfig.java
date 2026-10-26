package com.holonplatform.vaadin.flow.demo.config;

import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.DocumentNumberGenerator;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Wiring for the order-approval workflow demo.
 *
 * <p>Everything structural comes from the {@code holon-workflow-spring-boot}
 * starter: it discovers {@link WorkflowOrder}, registers its repository and a
 * {@code DefaultWorkflowEngine<WorkflowOrder>}, adds the engine's own tables to
 * the JPA mapping, publishes the {@code @RequiresApproval} definition and runs
 * the overdue-approval sweep. What is left here is the part only the
 * application can answer: who holds which role, how order numbers look, and
 * some seed data.
 */
@Configuration
public class WorkflowDemoConfig {

    private static final Logger LOG = LoggerFactory.getLogger(WorkflowDemoConfig.class);

    /** The demo is single-tenant; this is the tenant the starter publishes definitions for. */
    public static final String DEMO_TENANT = "default-tenant";

    /** The users the demo lets you impersonate, in presentation order. */
    public static final List<String> DEMO_USERS = List.of("alice", "manager", "director");

    /**
     * In-memory directory: alice raises orders, manager approves stage 1,
     * director approves stage 2 and receives escalations. The starter's default
     * grants nobody any role, so this is the one bean a real application always
     * has to supply too.
     */
    @Bean
    public ApproverDirectory approverDirectory() {
        return new ApproverDirectory() {

            @Override
            public Set<String> rolesOf(String tenantId, String userId) {
                return switch (userId) {
                    case "manager" -> Set.of("manager");
                    case "director" -> Set.of("director");
                    default -> Set.of();
                };
            }

            @Override
            public Optional<String> departmentOf(String tenantId, String userId) {
                return Optional.empty();
            }

            @Override
            public Optional<String> managerOf(String tenantId, String userId) {
                return "alice".equals(userId) ? Optional.of("manager") : Optional.empty();
            }
        };
    }

    /**
     * Overrides the starter's default numbering to get {@code ORD-0001} instead
     * of {@code WORKFLOWORDER-000001}. A real application must back this with a
     * database sequence — a JVM-local counter does not survive a restart and is
     * not cluster-safe.
     */
    @Bean
    public DocumentNumberGenerator documentNumberGenerator() {
        AtomicLong counter = new AtomicLong();
        return (tenantId, documentType) -> "ORD-%04d".formatted(counter.incrementAndGet());
    }

    /**
     * Three orders that between them exercise both stages and the
     * "no approval needed" path. The repository injected here is the one the
     * starter registered for {@link WorkflowOrder}.
     */
    @Bean
    public CommandLineRunner seedWorkflowOrders(WorkflowRepository<WorkflowOrder> repository) {
        return args -> {
            if (!repository.findByTenantId(DEMO_TENANT).isEmpty()) {
                return;
            }
            repository.save(new WorkflowOrder(DEMO_TENANT, "Acme Corp", new BigDecimal("12500.00"), "alice"));
            repository.save(new WorkflowOrder(DEMO_TENANT, "Globex", new BigDecimal("50.00"), "alice"));
            repository.save(new WorkflowOrder(DEMO_TENANT, "Initech", new BigDecimal("9999.99"), "alice"));
            LOG.info("Seeded 3 demo workflow orders for tenant {}", DEMO_TENANT);
        };
    }
}

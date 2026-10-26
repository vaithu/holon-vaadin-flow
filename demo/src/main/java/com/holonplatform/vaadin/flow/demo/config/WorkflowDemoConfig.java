package com.holonplatform.vaadin.flow.demo.config;

import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.workflow.api.DocumentNumberGenerator;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Wiring for the order-approval workflow demo.
 *
 * <p>Everything structural comes from the {@code holon-workflow-spring-boot}
 * starter: it discovers {@link WorkflowOrder}, registers its repository and a
 * {@code DefaultWorkflowEngine<WorkflowOrder>}, adds the engine's own tables to
 * the JPA mapping, publishes the {@code @RequiresApproval} definition and runs
 * the overdue-approval sweep. What is left here is the part only the
 * application can answer: who holds which role (see
 * {@link SecurityApproverDirectory}, which reads it off Spring Security), how
 * order numbers look, and some seed data.
 */
@Configuration
public class WorkflowDemoConfig {

    private static final Logger LOG = LoggerFactory.getLogger(WorkflowDemoConfig.class);

    /** The demo is single-tenant; this is the tenant the starter publishes definitions for. */
    public static final String DEMO_TENANT = "default-tenant";

    /** The users the demo lets you impersonate, in presentation order. */
    public static final List<String> DEMO_USERS = List.of("alice", "manager", "director");

    /**
     * The demo's user store. Any {@link UserDetailsService} would do — JDBC,
     * LDAP, your own — and {@link SecurityApproverDirectory} turns whatever it
     * returns into the role names the {@code @RequiresApproval} stages use:
     * alice raises orders, manager approves stage 1, director approves stage 2
     * and receives escalations.
     *
     * <p>No {@code SecurityFilterChain} is declared: the demo does not
     * authenticate anyone, it only needs somewhere to look roles up. The
     * passwords are never used.
     */
    @Bean
    public UserDetailsService demoUserDetailsService() {
        return new InMemoryUserDetailsManager(
                User.withUsername("alice").password("{noop}demo").roles("USER").build(),
                User.withUsername("manager").password("{noop}demo").roles("MANAGER").build(),
                User.withUsername("director").password("{noop}demo").roles("DIRECTOR").build());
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

    /*
     * Multi-tenancy, for reference — nothing to do in this single-tenant demo.
     *
     * The engine takes tenantId as an explicit parameter, so request threads
     * need no extra wiring: pass whatever your tenant framework resolved, e.g.
     *
     *     engine.perform(TenantContext.require().tenantId(), orderId, userId, action, comment);
     *
     * The starter, though, also works on threads with no request behind them:
     * the escalation sweep and the startup @RequiresApproval publish. If data
     * access is routed per tenant — a schema-per-tenant DataSource, a
     * tenant-scoped Datastore, a row-level-security session variable — bind the
     * tenant around those by declaring a WorkflowTenantBinder. With holon-saas:
     *
     *     @Bean
     *     WorkflowTenantBinder workflowTenantBinder(TenantDetailsLoader loader) {
     *         return new WorkflowTenantBinder() {
     *             @Override public <T> T callInTenant(String tenantId, Supplier<T> action) {
     *                 return TenantContextTemplate.call(loader.load(tenantId), action);
     *             }
     *         };
     *     }
     *
     * An anonymous class rather than a lambda, because the method is generic.
     * The starter binds outside the transaction, so the connection is acquired
     * with the right schema already selected. List the tenants to sweep and
     * publish for in holon.workflow.tenant-ids, or declare a
     * TenantDefinitionPublisher bean when they are only known at runtime.
     *
     * Without a binder the starter uses a pass-through, which is correct here
     * and for any discriminator-column setup: tenantId is filtered in every
     * query regardless.
     */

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

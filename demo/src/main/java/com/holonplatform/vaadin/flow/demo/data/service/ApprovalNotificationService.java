package com.holonplatform.vaadin.flow.demo.data.service;

import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.event.ApprovalCreatedEvent;
import com.holonplatform.workflow.event.ApprovalEscalatedEvent;
import com.holonplatform.workflow.event.DocumentApprovedEvent;
import com.holonplatform.workflow.event.DocumentRejectedEvent;
import com.holonplatform.workflow.event.StageAdvancedEvent;
import com.holonplatform.workflow.event.WorkflowEvent;
import com.holonplatform.workflow.event.WorkflowEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Collects workflow events into a per-tenant, in-memory notification inbox that
 * {@code OrderWorkflowDemoView} renders as a banner.
 *
 * <p>It is a plain {@code @Component} implementing
 * {@link WorkflowEventListener}: the {@code holon-workflow-spring-boot} starter
 * registers every such bean on every engine it builds, so no manual wiring is
 * needed.
 *
 * <p>Demo-grade on purpose — a real application would persist notifications or
 * push them to a message broker instead of keeping them in a map.
 */
@Component
public class ApprovalNotificationService implements WorkflowEventListener {

    private static final Logger LOG = LoggerFactory.getLogger(ApprovalNotificationService.class);

    /** The users the demo knows about; used to expand a role into its holders. */
    private static final List<String> DEMO_USERS = List.of("alice", "manager", "director");

    public record Notification(String tenantId, String documentId, String message,
                               Set<String> forUsers, LocalDateTime createdAt) {
    }

    private final Map<String, List<Notification>> byTenant = new ConcurrentHashMap<>();
    private final ApproverDirectory directory;

    public ApprovalNotificationService(ApproverDirectory directory) {
        this.directory = directory;
    }

    @Override
    public void onEvent(WorkflowEvent event) {
        switch (event) {
            case ApprovalCreatedEvent created -> record(created.getTenantId(), created.getDocumentId(),
                    "Approval needed for order " + created.getDocumentId(),
                    created.getAssignedTo(), created.getAssignedRole());
            case StageAdvancedEvent adv -> LOG.info("Order {} advanced from stage '{}' to stage '{}'",
                    adv.getDocumentId(), adv.getFromStage(), adv.getToStage());
            case ApprovalEscalatedEvent esc -> LOG.info("Order {} escalated to {} (task {} was not actioned)",
                    esc.getDocumentId(), esc.getEscalatedToRole(), esc.getOriginalTaskId());
            case DocumentApprovedEvent approved -> LOG.info("Order {} approved by {}",
                    approved.getDocumentId(), approved.getUserId());
            case DocumentRejectedEvent rejected -> LOG.info("Order {} rejected by {}: {}",
                    rejected.getDocumentId(), rejected.getUserId(), rejected.getComment());
            default -> { /* not surfaced in the demo UI */ }
        }
    }

    private void record(String tenantId, String documentId, String message, String toUser, String toRole) {
        Set<String> users = new HashSet<>();
        if (toUser != null) {
            users.add(toUser);
        }
        if (toRole != null) {
            for (String candidate : DEMO_USERS) {
                if (directory.rolesOf(tenantId, candidate).contains(toRole)) {
                    users.add(candidate);
                }
            }
        }
        byTenant.computeIfAbsent(tenantId, t -> new CopyOnWriteArrayList<>())
                .add(new Notification(tenantId, documentId, message, users, LocalDateTime.now()));
    }

    /** Notifications addressed to {@code userId}, newest last. */
    public List<Notification> forUser(String tenantId, String userId) {
        return byTenant.getOrDefault(tenantId, List.of()).stream()
                .filter(n -> n.forUsers().contains(userId))
                .toList();
    }
}

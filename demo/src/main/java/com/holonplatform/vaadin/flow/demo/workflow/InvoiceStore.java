package com.holonplatform.vaadin.flow.demo.workflow;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory invoices plus an "outbox" of notifications, so the demo runs with no schema of its own.
 * In a real application this is your JPA repository and your mail service.
 */
@Component
public class InvoiceStore {

    /** A message the workflow "sent". */
    public record OutboxMessage(Instant at, String to, String text) {
    }

    private final Map<String, Invoice> invoices = new ConcurrentHashMap<>();
    private final List<OutboxMessage> outbox = new CopyOnWriteArrayList<>();
    private final AtomicInteger sequence = new AtomicInteger(1000);

    public Invoice create(String customer, BigDecimal amount, String createdBy) {
        String id = "INV-" + sequence.incrementAndGet();
        Invoice invoice = new Invoice(id, customer, amount, Invoice.Status.DRAFT, createdBy);
        invoices.put(id, invoice);
        return invoice;
    }

    public Optional<Invoice> find(String id) {
        return Optional.ofNullable(invoices.get(id));
    }

    public void setStatus(String id, Invoice.Status status) {
        invoices.computeIfPresent(id, (k, v) -> v.withStatus(status));
    }

    public List<Invoice> all() {
        return invoices.values().stream().sorted(Comparator.comparing(Invoice::id).reversed()).toList();
    }

    public void send(String to, String text) {
        outbox.add(new OutboxMessage(Instant.now(), to, text));
    }

    /** Newest first. */
    public List<OutboxMessage> outbox() {
        return outbox.stream().sorted(Comparator.comparing(OutboxMessage::at).reversed()).toList();
    }
}

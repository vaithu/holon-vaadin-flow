package com.holonplatform.vaadin.flow.demo.workflow;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** In-memory "HR system" for the onboarding demo: the hires, and the welcome messages sent. */
@Component
public class OnboardingStore {

    public enum Status {
        REGISTERED, IN_PREPARATION, READY
    }

    public record Hire(String id, String name, String role, Status status, String registeredBy) {
        Hire withStatus(Status newStatus) {
            return new Hire(id, name, role, newStatus, registeredBy);
        }
    }

    public record Message(Instant at, String to, String text) {
    }

    private final Map<String, Hire> hires = new ConcurrentHashMap<>();
    private final List<Message> outbox = new CopyOnWriteArrayList<>();
    private final AtomicInteger sequence = new AtomicInteger(100);

    public Hire register(String name, String role, String registeredBy) {
        String id = "EMP-" + sequence.incrementAndGet();
        Hire hire = new Hire(id, name, role, Status.REGISTERED, registeredBy);
        hires.put(id, hire);
        return hire;
    }

    public Optional<Hire> find(String id) {
        return Optional.ofNullable(hires.get(id));
    }

    public void setStatus(String id, Status status) {
        hires.computeIfPresent(id, (k, v) -> v.withStatus(status));
    }

    public List<Hire> all() {
        return hires.values().stream().sorted(Comparator.comparing(Hire::id).reversed()).toList();
    }

    public void send(String to, String text) {
        outbox.add(new Message(Instant.now(), to, text));
    }

    public List<Message> outbox() {
        return outbox.stream().sorted(Comparator.comparing(Message::at).reversed()).toList();
    }
}

package com.holonplatform.vaadin.flow.chat.components;

import com.holonplatform.vaadin.flow.chat.ChatUser;
import com.holonplatform.vaadin.flow.chat.i18n.ChatI18N;
import com.holonplatform.vaadin.flow.chat.internal.SignalTopics;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;
import com.vaadin.flow.signals.shared.SharedMapSignal;

import java.io.Serial;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Real-time "is typing..." indicator powered by shared signals with
 * Signal-driven reactive rendering and debounce-based auto-clear.
 *
 * <h3>Signal architecture</h3>
 * <pre>
 *  startTyping()
 *    ├── SharedMapSignal.put(userId, now)  ─► every session: typing-effect()
 *    │                                            └── recomputeSignals()
 *    │                                                  ├── displayText.set("Alice is typing…")
 *    │                                                  └── isVisible.set(true)
 *    │                                                        └─► Signal.effect() fires
 *    │                                                              └── label.setText(…) ✓
 *    └── SCHEDULER.schedule(TYPING_TIMEOUT_MS)
 *          └── ui.access(stopTyping)
 *                └── SharedMapSignal.remove(userId)
 *                       └── (same chain) isVisible.set(false)
 * </pre>
 */
@StyleSheet("context://typing-indicator.css")
public class TypingIndicator extends Composite<Div> {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Milliseconds of idle time before the typing entry is auto-cleared. */
    private static final long TYPING_TIMEOUT_MS = 4_000L;

    /** Shared daemon scheduler for auto-clear debounce (pooled — handles high concurrency). */
    private static final ScheduledExecutorService SCHEDULER =
            Executors.newScheduledThreadPool(
                    Math.max(2, Runtime.getRuntime().availableProcessors()),
                    runnable -> {
                        Thread t = new Thread(runnable, "typing-indicator-debounce");
                        t.setDaemon(true);
                        return t;
                    });

    private final ChatUser localUser;

    /** Local snapshot: userId → last keystroke instant (null = stopped). */
    private final Map<String, Instant> typingSnapshot = new ConcurrentHashMap<>();

    /**
     * Signal holding the label text — updated by {@link #recomputeSignals()}.
     * {@code Signal.effect()} in {@link #onAttach} observes this and updates the DOM.
     */
    private final ValueSignal<String> displayText = new ValueSignal<>("");

    /**
     * Signal controlling indicator visibility.
     * Setting it to {@code false} automatically hides the component via the effect.
     */
    private final ValueSignal<Boolean> isVisible = new ValueSignal<>(false);

    /** Debounce handle — cancelled and rescheduled on every keystroke. */
    private ScheduledFuture<?> clearTask;

    private String roomId;
    private SharedMapSignal<Instant> typingMap;
    private SharedMapSignal<String> namesMap;
    private Registration topicRegistration;

    private final Span dots = new Span();
    private final Span label = new Span();

    /**
     * Creates a new typing indicator bound to the given user and room.
     *
     * @param localUser information about the currently logged-in user (not null)
     * @param roomId    identifies the chat room topic (not null)
     */
    public TypingIndicator(ChatUser localUser, String roomId) {
        if (localUser == null) throw new IllegalArgumentException("localUser must not be null");
        if (roomId == null || roomId.isBlank()) throw new IllegalArgumentException("roomId must not be blank");

        this.localUser = localUser;
        this.roomId = roomId;

        getContent().addClassName("typing-indicator");
        getContent().getElement().setAttribute("role", "status");
        getContent().getElement().setAttribute("aria-live", "polite");
        getContent().getElement().setAttribute("aria-atomic", "true");
        getContent().getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Typing status", ChatI18N.TYPING_ARIA_LABEL));

        dots.addClassName("typing-indicator__dots");
        dots.add(new Span(), new Span(), new Span());

        label.addClassName("typing-indicator__label");

        getContent().add(dots, label);
    }

    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        openTopicConnection();
        Signal.effect(getContent(), () -> {
            getContent().setVisible(isVisible.get());
            label.setText(displayText.get());
        });
    }

    @Override
    protected void onDetach(DetachEvent event) {
        stopTyping();
        cancelClearTask();
        closeTopicConnection();
        super.onDetach(event);
    }

    /**
     * Marks the local user as currently typing.
     * Resets the auto-clear debounce timer — call on every keystroke.
     */
    public void startTyping() {
        if (typingMap != null) {
            typingMap.put(localUser.getId(), Instant.now());
        }
        if (namesMap != null) {
            String name = localUser.getName() != null && !localUser.getName().isBlank()
                    ? localUser.getName() : localUser.getId();
            namesMap.put(localUser.getId(), name);
        }

        cancelClearTask();
        getUI().ifPresent(ui ->
                clearTask = SCHEDULER.schedule(
                        () -> ui.access(this::stopTyping),
                        TYPING_TIMEOUT_MS,
                        TimeUnit.MILLISECONDS));
    }

    /**
     * Marks the local user as no longer typing.
     * Also called automatically after {@value #TYPING_TIMEOUT_MS} ms of idle keystrokes.
     */
    public void stopTyping() {
        if (typingMap != null) {
            typingMap.remove(localUser.getId());
        }
        cancelClearTask();
    }

    /**
     * Moves the indicator to another room topic.
     *
     * @param roomId the new room id
     */
    public void setTopic(String roomId) {
        if (roomId == null || roomId.isBlank()) throw new IllegalArgumentException("roomId must not be blank");
        if (roomId.equals(this.roomId)) return;
        stopTyping();
        closeTopicConnection();
        this.roomId = roomId;
        if (isAttached()) {
            openTopicConnection();
        }
    }

    private void openTopicConnection() {
        typingMap = SignalTopics.typing(roomId);
        namesMap = SignalTopics.typingNames(roomId);
        topicRegistration = Signal.effect(getContent(), () -> {
            Map<String, Instant> snapshot = new ConcurrentHashMap<>();
            typingMap.get().forEach((userId, signal) -> {
                Instant typedAt = signal.get();
                if (typedAt != null) {
                    snapshot.put(userId, typedAt);
                }
            });
            typingSnapshot.clear();
            typingSnapshot.putAll(snapshot);
            recomputeSignals();
        });
    }

    private void closeTopicConnection() {
        if (topicRegistration != null) {
            topicRegistration.remove();
            topicRegistration = null;
        }
        typingMap = null;
        namesMap = null;
        typingSnapshot.clear();
        displayText.set("");
        isVisible.set(false);
    }

    /**
     * Recomputes the active-typers list and publishes results to signals.
     * {@code Signal.effect()} in {@link #onAttach} then automatically syncs the DOM.
     */
    private void recomputeSignals() {
        Instant cutoff = Instant.now().minusMillis(TYPING_TIMEOUT_MS);

        List<String> activeNames = typingSnapshot.entrySet().stream()
                .filter(entry -> !entry.getKey().equals(localUser.getId()))
                .filter(entry -> entry.getValue().isAfter(cutoff))
                .map(entry -> resolveDisplayName(entry.getKey()))
                .sorted()
                .toList();

        if (activeNames.isEmpty()) {
            displayText.set("");
            isVisible.set(false);
        } else {
            String text = switch (activeNames.size()) {
                case 1 -> LocalizationProvider.localize(
                        "{0} is typing\u2026", ChatI18N.TYPING_SINGLE, activeNames.getFirst());
                case 2 -> LocalizationProvider.localize(
                        "{0} and {1} are typing\u2026", ChatI18N.TYPING_TWO,
                        activeNames.get(0), activeNames.get(1));
                default -> LocalizationProvider.localize(
                        "Several people are typing\u2026", ChatI18N.TYPING_SEVERAL);
            };
            displayText.set(text);
            isVisible.set(true);
        }
    }

    private void cancelClearTask() {
        if (clearTask != null) {
            clearTask.cancel(false);
            clearTask = null;
        }
    }

    private String resolveDisplayName(String userId) {
        if (namesMap != null) {
            var nameSignal = namesMap.peek().get(userId);
            String name = nameSignal != null ? nameSignal.peek() : null;
            if (name != null && !name.isBlank()) return name;
        }
        return userId;
    }
}

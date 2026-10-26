package com.holonplatform.vaadin.flow.ai.provider;

import com.vaadin.flow.component.ai.common.AIAttachment;
import com.vaadin.flow.component.ai.common.ChatMessage;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A dependency-free {@link LLMProvider} decorator that adds a "stop generating" capability the
 * core Vaadin AI module does not expose: {@code AIOrchestrator} has no built-in way to cancel a
 * turn already in flight (no such method exists as of 25.3, which ships the AI integration as a
 * preview feature).
 *
 * <p>Wrap any delegate provider with {@link #wrap(LLMProvider)} and pass the wrapper wherever the
 * delegate would normally go (e.g. {@code AIOrchestrator.builder(wrapped, systemPrompt)}). Keep a
 * reference to the wrapper itself so a UI "Stop" button can call {@link #cancelCurrent()} while a
 * response is streaming.
 *
 * <h3>How cancellation works</h3>
 * <p>Each call to {@link #stream(LLMRequest)} is raced against a per-turn {@link Sinks.Empty}
 * cancellation signal via {@code Flux.takeUntilOther(...)}: as soon as that signal completes, the
 * downstream subscription completes and — critically — Reactor <em>cancels the upstream
 * subscription</em>, which most reactive HTTP clients (including Spring AI's Ollama/OpenAI
 * clients) propagate as cancellation of the in-flight HTTP request. No further tokens are
 * delivered to the UI after cancellation, even if the underlying model keeps generating server-side.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * CancellableLLMProvider cancellable = CancellableLLMProvider.wrap(llmProvider);
 *
 * Button stop = new Button("Stop", VaadinIcon.STOP.create());
 * stop.addClickListener(e -> cancellable.cancelCurrent());
 *
 * AIOrchestrator orchestrator = AIOrchestrator.builder(cancellable, systemPrompt)
 *     .withMessageList(messageList)
 *     .withInput(messageInput)
 *     .withRequestListener(event -> stop.setVisible(true))
 *     .withResponseListener(event -> getUI().ifPresent(ui -> ui.access(() -> stop.setVisible(false))))
 *     .build();
 * }</pre>
 *
 * @see com.vaadin.flow.component.ai.orchestrator.AIOrchestrator
 */
public final class CancellableLLMProvider implements LLMProvider {

    private final LLMProvider delegate;
    private final transient AtomicReference<Sinks.Empty<Void>> currentCancelSignal = new AtomicReference<>();

    private CancellableLLMProvider(LLMProvider delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
    }

    /**
     * Wraps the given {@link LLMProvider} with cancellation support.
     *
     * @param delegate the provider to wrap (not null)
     * @return a new {@link CancellableLLMProvider}
     */
    public static CancellableLLMProvider wrap(LLMProvider delegate) {
        return new CancellableLLMProvider(delegate);
    }

    @Override
    public Flux<String> stream(LLMRequest request) {
        Sinks.Empty<Void> stopSignal = Sinks.empty();
        currentCancelSignal.set(stopSignal);
        return delegate.stream(request)
                .takeUntilOther(stopSignal.asMono())
                .doFinally(signalType -> currentCancelSignal.compareAndSet(stopSignal, null));
    }

    @Override
    public void setHistory(List<ChatMessage> history, Map<String, List<AIAttachment>> attachmentsByMessageId) {
        delegate.setHistory(history, attachmentsByMessageId);
    }

    /**
     * Cancels the currently in-flight response, if any. Safe to call when no response is in
     * flight (a no-op in that case).
     *
     * @return {@code true} if a response was actually in flight and has been cancelled,
     *         {@code false} if there was nothing to cancel
     */
    public boolean cancelCurrent() {
        Sinks.Empty<Void> stopSignal = currentCancelSignal.getAndSet(null);
        if (stopSignal != null) {
            stopSignal.tryEmitEmpty();
            return true;
        }
        return false;
    }

}

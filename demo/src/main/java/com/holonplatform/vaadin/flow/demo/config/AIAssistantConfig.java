package com.holonplatform.vaadin.flow.demo.config;

import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.ai.provider.SpringAILLMProvider;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

/**
 * Wires the {@link LLMProvider} bean used by {@code ProductAIAssistantDemoView}'s
 * {@code AIAssistant}.
 *
 * <p>{@link ChatModel} is auto-configured by {@code spring-ai-starter-model-ollama} from the
 * {@code spring.ai.ollama.*} properties in {@code application.properties} — a locally-running
 * <a href="https://ollama.com">Ollama</a> server, free and requiring no API key. The application
 * still boots and the demo view still renders even if Ollama isn't running; LLM calls simply fail
 * with a connection error until {@code ollama serve} is started (and the configured model has
 * been pulled).
 *
 * <p>The {@link LLMProvider} bean is {@code prototype}-scoped: each {@code AIOrchestrator} may
 * only use a single {@code SpringAILLMProvider} instance, and a new {@code ProductAIAssistantDemoView}
 * (hence a new {@code AIOrchestrator}) is created on every navigation to the route — reusing a
 * singleton here would make the second visitor's assistant throw
 * {@code IllegalStateException: SpringAILLMProvider is already in use by another AIOrchestrator}.
 *
 * <p>Built with a custom, smaller-window {@link ChatClient} (rather than
 * {@code new SpringAILLMProvider(chatModel)}, whose built-in memory keeps the last 30 messages)
 * because, on CPU-only local Ollama inference, every turn resends the <em>entire</em> conversation
 * history and the model reprocesses it from scratch — latency grows with each turn (observed: a
 * plain "hi" went from ~9s to ~35s after just two more short exchanges). Capping history to the
 * last {@value #MEMORY_WINDOW} messages keeps that reprocessing cost roughly constant instead of
 * growing for the rest of the session, at the cost of the assistant "forgetting" anything further
 * back. (A hosted/GPU-backed model would not need this — the fix is specific to free, local,
 * CPU-bound inference.)
 */
@Configuration
public class AIAssistantConfig {

    /**
     * How many recent chat messages (user + assistant, combined) are resent as context on every
     * turn. Lower keeps CPU-only local inference fast as the conversation grows; higher keeps
     * more of the conversation "in mind" at the cost of speed. 8 keeps roughly the last 4
     * exchanges without the multi-minute blowup a full 30-message window causes locally.
     */
    private static final int MEMORY_WINDOW = 8;

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    LLMProvider llmProvider(ChatModel chatModel) {
        MessageWindowChatMemory chatMemory = MessageWindowChatMemory.builder()
                .maxMessages(MEMORY_WINDOW)
                .build();
        ChatClient chatClient = ChatClient.builder(chatModel)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultAdvisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, "default"))
                .build();
        return new SpringAILLMProvider(chatClient);
    }

}


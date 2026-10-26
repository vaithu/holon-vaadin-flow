package com.holonplatform.vaadin.flow.demo.config;

import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.ai.provider.SpringAILLMProvider;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
 */
@Configuration
public class AIAssistantConfig {

    @Bean
    LLMProvider llmProvider(ChatModel chatModel) {
        return new SpringAILLMProvider(chatModel);
    }

}

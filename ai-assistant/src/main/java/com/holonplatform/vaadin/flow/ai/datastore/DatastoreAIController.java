package com.holonplatform.vaadin.flow.ai.datastore;

import com.vaadin.flow.component.ai.orchestrator.AIController;
import com.vaadin.flow.component.ai.orchestrator.RequestListener;
import com.vaadin.flow.component.ai.orchestrator.ResponseListener;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.ai.provider.ToolException;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * A Holon-Datastore-backed {@link AIController} implementation.
 *
 * <p>Instead of the commercial {@code GridAIController} / {@code ChartAIController} /
 * {@code FormAIController} (which require a {@code vaadin-ai-extensions-flow} subscription and
 * are banned in this stack), this controller exposes a fixed, well-described set of
 * {@link AITool}s whose {@code execute} bodies delegate to a Holon {@code Datastore} /
 * {@code BeanDatastoreHelper} / {@code *Service}. This bounds what the LLM can do to exactly the
 * operations you register, which is preferable to open-ended SQL whenever the use case allows it.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * DatastoreAIController controller = DatastoreAIController.builder()
 *     .withTool(new CustomerFindByTierTool(customerService))
 *     .withTool(new CustomerCountTool(customerService))
 *     .build();
 *
 * AIOrchestrator orchestrator = AIOrchestrator.builder(provider, systemPrompt)
 *     .withMessageList(messageList)
 *     .withInput(messageInput)
 *     .withController(controller)
 *     .build();
 * }</pre>
 *
 * <p><b>One controller per orchestrator.</b> To combine tools from several feature areas,
 * register them all on a single {@link DatastoreAIController} instance rather than trying to
 * attach more than one controller to the same {@code AIOrchestrator}.
 */
public final class DatastoreAIController implements AIController {

    private static final Pattern TOOL_NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

    private static final System.Logger LOG = System.getLogger(DatastoreAIController.class.getName());

    private static final Predicate<String> DENY_ALL = permission -> false;

    private final Map<String, AITool> tools;
    private final Supplier<Predicate<String>> permissionResolver;
    private final ActionConfirmer confirmer;

    /** The permissions of the user who sent the current request, captured on the UI thread. */
    private volatile Predicate<String> permissions = DENY_ALL;

    private DatastoreAIController(Map<String, AITool> tools, Supplier<Predicate<String>> permissionResolver,
            ActionConfirmer confirmer) {
        this.tools = Collections.unmodifiableMap(tools);
        this.permissionResolver = permissionResolver;
        this.confirmer = confirmer;
    }

    @Override
    public List<LLMProvider.ToolSpec> getTools() {
        List<LLMProvider.ToolSpec> specs = new ArrayList<>(tools.size());
        tools.values().forEach(tool -> specs.add(toToolSpec(tool)));
        return specs;
    }

    @Override
    public void onRequest(RequestListener.RequestEvent event) {
        // Tools run on a background thread where the security context is not bound: snapshot who is asking now.
        permissions = permissionResolver != null ? permissionResolver.get() : DENY_ALL;
    }

    @Override
    public void onResponse(ResponseListener.ResponseEvent event) {
        permissions = DENY_ALL;
    }

    private String run(AITool tool, JsonNode arguments) {
        final String permission = tool.getRequiredPermission();
        if (permission != null && !permissions.test(permission)) {
            LOG.log(System.Logger.Level.WARNING, "AI tool {0} denied: missing permission {1}", tool.getName(),
                    permission);
            throw new ToolException("The current user is not permitted to do this (" + tool.getName()
                    + "). Tell the user they lack the permission; do not retry.");
        }
        if (tool.isWrite() && confirmer != null) {
            final String action = tool.describeAction(arguments);
            if (!confirmer.confirm(action)) {
                LOG.log(System.Logger.Level.INFO, "AI action declined by the user: {0}", action);
                throw new ToolException("The user declined this action. Do not retry it; acknowledge and ask "
                        + "what they would like instead.");
            }
            LOG.log(System.Logger.Level.INFO, "AI action confirmed: {0}", action);
        }
        return tool.execute(arguments);
    }

    private LLMProvider.ToolSpec toToolSpec(AITool tool) {
        return new LLMProvider.ToolSpec() {
            @Override
            public String getName() {
                return tool.getName();
            }

            @Override
            public String getDescription() {
                return tool.getDescription();
            }

            @Override
            public String getParametersSchema() {
                return tool.getParametersSchema();
            }

            @Override
            public String execute(JsonNode arguments) {
                return run(tool, arguments);
            }
        };
    }

    /**
     * Creates a new builder for a {@link DatastoreAIController}.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for {@link DatastoreAIController}.
     */
    public static final class Builder {

        private final Map<String, AITool> tools = new LinkedHashMap<>();
        private Supplier<Predicate<String>> permissionResolver;
        private ActionConfirmer confirmer;
        private boolean unconfirmed;

        private Builder() {
        }

        /**
         * Registers a tool. Tool names must be unique and match
         * {@code ^[a-zA-Z0-9_-]{1,64}$}.
         *
         * @param tool the tool to register (not null)
         * @return this builder
         * @throws IllegalArgumentException if the tool name is invalid or already registered
         */
        public Builder withTool(AITool tool) {
            Objects.requireNonNull(tool, "tool must not be null");
            final String name = tool.getName();
            if (name == null || !TOOL_NAME_PATTERN.matcher(name).matches()) {
                throw new IllegalArgumentException(
                        "Invalid tool name [" + name + "]: must match " + TOOL_NAME_PATTERN.pattern());
            }
            if (tools.containsKey(name)) {
                throw new IllegalArgumentException("A tool named [" + name + "] is already registered");
            }
            tools.put(name, tool);
            return this;
        }

        /**
         * Sets how the permissions of the current user are resolved. The supplier is called on the
         * UI thread at the start of every request and must return a predicate that stays valid on
         * a background thread, so capture the authentication inside it:
         * <pre>{@code
         * .withPermissions(() -> {
         *     Authentication auth = authContext.getAuthentication().orElse(null);
         *     return permission -> auth != null && auth.isPermitted(permission);
         * })
         * }</pre>
         *
         * @param resolver resolves the permission check of the current user (not null)
         * @return this builder
         */
        public Builder withPermissions(Supplier<Predicate<String>> resolver) {
            this.permissionResolver = Objects.requireNonNull(resolver, "resolver must not be null");
            return this;
        }

        /**
         * Sets how a write is confirmed by the user before it runs. Required when a
         * {@link AITool#isWrite() write} tool is registered, unless
         * {@link #withoutConfirmation()} is used.
         *
         * @param confirmer the confirmer (not null)
         * @return this builder
         */
        public Builder withConfirmer(ActionConfirmer confirmer) {
            this.confirmer = Objects.requireNonNull(confirmer, "confirmer must not be null");
            return this;
        }

        /**
         * Lets write tools run without asking the user. Only for actions that are safe to run
         * unattended and undoable; the permission check still applies.
         *
         * @return this builder
         */
        public Builder withoutConfirmation() {
            this.unconfirmed = true;
            return this;
        }

        /**
         * Builds the controller.
         *
         * @return a new {@link DatastoreAIController}
         * @throws IllegalStateException if no tool has been registered, if a tool requires a
         *         permission but no permission resolver is set, if a write tool has no permission,
         *         or if a write tool has no confirmer
         */
        public DatastoreAIController build() {
            if (tools.isEmpty()) {
                throw new IllegalStateException(
                        "At least one AITool is required. Call .withTool(...) before .build().");
            }
            for (AITool tool : tools.values()) {
                if (tool.isWrite() && tool.getRequiredPermission() == null) {
                    throw new IllegalStateException(
                            "Write tool [" + tool.getName() + "] must declare getRequiredPermission()");
                }
                if (tool.getRequiredPermission() != null && permissionResolver == null) {
                    throw new IllegalStateException("Tool [" + tool.getName()
                            + "] requires a permission: call .withPermissions(...)");
                }
                if (tool.isWrite() && confirmer == null && !unconfirmed) {
                    throw new IllegalStateException("Write tool [" + tool.getName()
                            + "] needs a confirmer: call .withConfirmer(...) or .withoutConfirmation()");
                }
            }
            return new DatastoreAIController(tools, permissionResolver, confirmer);
        }

    }

}

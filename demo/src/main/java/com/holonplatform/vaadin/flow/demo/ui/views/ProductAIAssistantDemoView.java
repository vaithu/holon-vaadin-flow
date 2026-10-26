package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.ai.datastore.AITool;
import com.holonplatform.vaadin.flow.ai.datastore.DatastoreAIController;
import com.holonplatform.vaadin.flow.ai.provider.CancellableLLMProvider;
import com.holonplatform.vaadin.flow.components.builders.SplitLayoutBuilder;
import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.vaadin.flow.component.ai.orchestrator.AIOrchestrator;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Demo page combining an {@code iyen-core} {@link ListingBundle} (Grid + pagination + search) for
 * {@link Product} with a Holon-Datastore-backed AI chat assistant, shown in an on-demand right
 * pane.
 *
 * <p>Click "AI Assistant" to slide the chat panel in; type a question (e.g. <em>"find products in
 * the Electronics category"</em> or <em>"how many products do we have?"</em>) and the assistant
 * answers using two whitelisted tools — {@code Product_search} and {@code Product_stats} — that
 * delegate to {@link ProductService}, which is itself backed by the Holon Datastore. {@code
 * Product_search} also pushes the matched text into the grid's own search field so the chat
 * answer and the grid stay in sync.
 *
 * <p>The chat is wired directly on {@code AIOrchestrator} (rather than through the higher-level
 * {@code AIAssistant} convenience component) for two reasons not exposed by that component's
 * builder:
 * <ul>
 *   <li><b>A "Stop" button</b> — {@code AIOrchestrator} has no built-in way to cancel a turn
 *       already in flight, so the {@link LLMProvider} is wrapped with {@link CancellableLLMProvider}
 *       and a {@code withRequestListener}/{@code withResponseListener} pair toggles the button and
 *       disables the input while a response is streaming.</li>
 *   <li><b>A ChatGPT/Claude-style sticky layout</b> — a scrollable message area with the input bar
 *       pinned to the bottom of the panel, rather than both scrolling together.</li>
 * </ul>
 *
 * <p>Requires the {@code com.vaadin.experimental.aiComponents} feature flag (see
 * {@code vaadin-featureflags.properties}), {@code @Push} (see {@code DemoApplication}), and an
 * {@link LLMProvider} bean — see {@code application.properties} ({@code spring.ai.ollama.*}),
 * backed by a free, local <a href="https://ollama.com">Ollama</a> server (no API key needed). A
 * tool-calling-capable model (e.g. {@code qwen2.5:7b}) is required — smaller 3B-class models tend
 * to print the tool-call JSON back as chat text instead of actually invoking the tool.
 */
@PageTitle("Product AI Assistant – Holon Demo")
@Route(value = "product-ai-assistant", layout = DemoMainLayout.class)
public class ProductAIAssistantDemoView extends Div {

    private static final String SYSTEM_PROMPT = """
            You are a helpful assistant for the Product catalog demo. Use the Product_search tool \
            when the user asks to find or filter products by name or category — it also updates \
            the grid below to match. Use the Product_stats tool for ANY question about the total \
            number, count, or quantity of products, however it is phrased — e.g. "how many \
            products", "how many products here", "how many products do we have", "total products", \
            "number of products". Only pass activeOnly=true when the user explicitly asks about \
            active/available products specifically; otherwise call it with activeOnly=false (or no \
            argument) to report the full catalogue count. Never answer a count/stats question from \
            Product_search — always use Product_stats for those. Keep answers concise and mention \
            how many matches were found.""";

    private final transient ProductService productService;

    private ListingBundle<Product> bundle;

    public ProductAIAssistantDemoView(ProductService productService, LLMProvider llmProvider) {
        this.productService = productService;

        addClassName("app-view");

        add(new H1("Product AI Assistant"),
                new Paragraph(
                        "A ListingBundle for Product paired with a Holon-Datastore-backed AIAssistant, "
                        + "shown in an on-demand right pane. Try asking: \"find products in the "
                        + "Electronics category\" or \"how many active products do we have?\""));

        Div gridPanel = buildGridPanel();
        Div aiPanel = buildAssistantPanel(llmProvider);
        aiPanel.setVisible(false);

        SplitLayout split = SplitLayoutBuilder.create()
                .primaryComponent(gridPanel)
                .secondaryComponent(aiPanel)
                .build();
        split.setSizeFull();
        split.setHeight("640px");
        split.setSplitterPosition(100); // AI pane starts collapsed/hidden

        Button toggleAi = new Button("AI Assistant", VaadinIcon.MAGIC.create());
        toggleAi.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        toggleAi.addClickListener(e -> {
            boolean show = !aiPanel.isVisible();
            aiPanel.setVisible(show);
            split.setSplitterPosition(show ? 65 : 100);
            toggleAi.setText(show ? "Hide AI Assistant" : "AI Assistant");
        });

        HorizontalLayout toolbar = new HorizontalLayout(toggleAi);
        toolbar.setAlignItems(FlexComponent.Alignment.CENTER);

        add(toolbar, split);
    }

    // ── Grid (ListingBundle) ──────────────────────────────────────────────────

    private Div buildGridPanel() {
        bundle = Components.listing(Product.class)
                .columns("id", "name", "category", "price", "active")
                .pageSizes(5, 10, 25)
                .defaultPageSize(10)
                .search("Search by name or category…")
                .fetch((q, text, sort) -> productService.fetch(q.getOffset(), q.getLimit(), text))
                .build();
        return new Div(bundle.toolbar(), bundle.grid(), bundle.footer());
    }

    // ── AI Assistant (right pane) ─────────────────────────────────────────────

    private Div buildAssistantPanel(LLMProvider llmProvider) {
        DatastoreAIController controller = DatastoreAIController.builder()
                .withTool(new ProductSearchTool())
                .withTool(new ProductStatsTool())
                .build();

        MessageList messageList = new MessageList();
        messageList.setMarkdown(true);
        messageList.setWidthFull();

        MessageInput messageInput = new MessageInput();
        // Deliberately NOT setWidthFull(): that sets a hard width:100%, which always claims the
        // entire input-bar row regardless of flex-grow/min-width and pushes the Stop button
        // past the panel's right edge (and off the viewport). Instead let flex-grow:1 (set below
        // via inputBar.setFlexGrow) size it, with min-width:0 so it can still shrink to make room.
        messageInput.setWidth(null);
        // vaadin-message-input ships with its own default of flex: 1 0 auto (flex-shrink:0), so
        // it refuses to shrink at all even with min-width:0 — overriding the whole shorthand to
        // flex-shrink:1/flex-basis:0 is what actually lets it make room for the Stop button.
        messageInput.getStyle().set("flex", "1 1 0").set("min-width", "0");

        Button stopButton = new Button("Stop", VaadinIcon.STOP.create());
        stopButton.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_SMALL);
        stopButton.setVisible(false);
        // Never shrink/wrap the Stop button away, regardless of how narrow the pane is.
        stopButton.getStyle().set("flex", "0 0 auto");

        // Wrapping the provider adds the "Stop" capability AIOrchestrator does not expose itself
        // (see CancellableLLMProvider javadoc) — cancelling here stops the in-flight HTTP request
        // to Ollama, not just the UI rendering of further tokens.
        CancellableLLMProvider cancellableProvider = CancellableLLMProvider.wrap(llmProvider);

        stopButton.addClickListener(e -> {
            if (cancellableProvider.cancelCurrent()) {
                setAssistantBusy(messageInput, stopButton, false);
                Notification.show("Response stopped.", 2000, Notification.Position.BOTTOM_START);
            }
        });

        AIOrchestrator.builder(cancellableProvider, SYSTEM_PROMPT)
                .withMessageList(messageList)
                .withInput(messageInput)
                .withController(controller)
                // Fired on the UI thread right before the request is sent — safe to touch
                // components directly here.
                .withRequestListener(event -> setAssistantBusy(messageInput, stopButton, true))
                // May fire from a background thread once streaming completes/errors/is cancelled.
                .withResponseListener(event -> getUI().ifPresent(
                        ui -> ui.access(() -> setAssistantBusy(messageInput, stopButton, false))))
                .build();

        // ── ChatGPT/Claude-style layout: a scrollable message area with the input bar pinned to
        // the bottom of the panel, instead of both scrolling together. ─────────────────────────
        Div messagesArea = new Div(messageList);
        messagesArea.addClassName("product-ai-demo__messages");
        messagesArea.getStyle()
                .set("flex", "1 1 auto")
                .set("min-height", "0")
                .set("overflow-y", "auto")
                .set("padding", "0 var(--lumo-space-s)");

        HorizontalLayout inputBar = new HorizontalLayout(messageInput, stopButton);
        inputBar.addClassName("product-ai-demo__input-bar");
        inputBar.setWidthFull();
        inputBar.setFlexGrow(1, messageInput);
        inputBar.setAlignItems(FlexComponent.Alignment.CENTER);
        inputBar.getStyle()
                .set("position", "sticky")
                .set("bottom", "0")
                .set("flex", "0 0 auto")
                .set("background", "var(--lumo-base-color)")
                .set("border-top", "1px solid var(--lumo-contrast-10pct)")
                .set("padding", "var(--lumo-space-s)");

        Div panel = new Div(messagesArea, inputBar);
        panel.addClassName("product-ai-demo__assistant-panel");
        panel.setHeightFull();
        panel.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("padding-left", "var(--lumo-space-m)");
        return panel;
    }

    /** Toggles the "waiting for the assistant" UI state: disables the input and shows "Stop". */
    private static void setAssistantBusy(MessageInput messageInput, Button stopButton, boolean busy) {
        messageInput.setEnabled(!busy);
        stopButton.setVisible(busy);
    }

    /**
     * Extracts free text from a tool argument node, tolerating models (e.g. {@code qwen2.5}) that
     * sometimes send a nested object instead of the plain string the JSON schema declares — e.g.
     * {@code {"query": {"category": "Electronics"}}} instead of {@code {"query": "Electronics"}}.
     * A plain {@code .asString()} call throws {@code JsonNodeException} in that case; this method
     * flattens any shape into a single search string instead of failing the tool call outright.
     */
    private static String extractQueryText(JsonNode node) {
        if (node == null || node.isNull()) {
            return "";
        }
        if (node.isTextual()) {
            return node.asString();
        }
        if (node.isObject() || node.isArray()) {
            StringBuilder flattened = new StringBuilder();
            node.forEach(child -> {
                String childText = extractQueryText(child);
                if (!childText.isBlank()) {
                    if (!flattened.isEmpty()) {
                        flattened.append(' ');
                    }
                    flattened.append(childText);
                }
            });
            return flattened.toString();
        }
        return node.toString();
    }

    /**
     * Finds products by name/category and syncs the grid's own search field to the same text, so
     * the chat answer and the visible grid rows stay consistent.
     */
    private final class ProductSearchTool implements AITool {

        @Override
        public String getName() {
            return "Product_search";
        }

        @Override
        public String getDescription() {
            return "Finds products whose name or category contains the given text, and filters "
                    + "the visible grid to the same text.";
        }

        @Override
        public String getParametersSchema() {
            return """
                    { "type": "object",
                      "properties": {
                        "query": { "type": "string",
                          "description": "Free text matched against product name or category" }
                      },
                      "required": ["query"] }""";
        }

        @Override
        public String execute(JsonNode arguments) {
            String query = extractQueryText(arguments.get("query"));
            List<Product> matches = productService.search(query);

            // Keep the grid in sync with what the assistant just answered. execute() may run on a
            // background thread (Spring AI's tool-calling loop does, with a streaming provider),
            // where touching a UI component directly throws "Cannot access state in VaadinSession
            // or UI without locking the session" — route it through ui.access() instead.
            getUI().ifPresent(ui -> ui.access(
                    () -> bundle.getSearchOptional().ifPresent(field -> field.setValue(query))));

            if (matches.isEmpty()) {
                return "No products found matching \"" + query + "\".";
            }
            String preview = matches.stream()
                    .limit(10)
                    .map(p -> "%s (%s, %s)".formatted(p.getName(), p.getCategory(), p.getPrice()))
                    .collect(Collectors.joining("; "));
            return "Found " + matches.size() + " product(s) matching \"" + query + "\": " + preview
                    + (matches.size() > 10 ? "; ..." : "");
        }
    }

    /**
     * Aggregate stats (count / average price) over all products or active products only.
     */
    private final class ProductStatsTool implements AITool {

        @Override
        public String getName() {
            return "Product_stats";
        }

        @Override
        public String getDescription() {
            return "Returns aggregate statistics (total count, active count, average price) "
                    + "over the product catalogue.";
        }

        @Override
        public String getParametersSchema() {
            return """
                    { "type": "object",
                      "properties": {
                        "activeOnly": { "type": "boolean",
                          "description": "If true, compute statistics only over active products" }
                      } }""";
        }

        @Override
        public String execute(JsonNode arguments) {
            boolean activeOnly = arguments.hasNonNull("activeOnly") && arguments.get("activeOnly").asBoolean();
            List<Product> all = productService.findAll();
            List<Product> scoped = activeOnly ? productService.findActive() : all;

            BigDecimal avgPrice = scoped.stream()
                    .map(Product::getPrice)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            int priced = (int) scoped.stream().filter(p -> p.getPrice() != null).count();
            if (priced > 0) {
                avgPrice = avgPrice.divide(BigDecimal.valueOf(priced), 2, RoundingMode.HALF_UP);
            }

            return "Total products: " + all.size() + ". "
                    + (activeOnly ? "Active products: " + scoped.size() + ". " : "")
                    + "Average price" + (activeOnly ? " (active only)" : "") + ": "
                    + (priced > 0 ? avgPrice : "n/a") + ".";
        }
    }
}

package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.ai.components.AIAssistant;
import com.holonplatform.vaadin.flow.ai.datastore.AITool;
import com.holonplatform.vaadin.flow.ai.datastore.DatastoreAIController;
import com.holonplatform.vaadin.flow.components.builders.SplitLayoutBuilder;
import com.holonplatform.vaadin.flow.demo.data.entity.Product;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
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
 * {@link Product} with a Holon-Datastore-backed {@link AIAssistant}, shown in an on-demand right
 * pane.
 *
 * <p>Click "AI Assistant" to slide the chat panel in; type a question (e.g. <em>"find products in
 * the Electronics category"</em> or <em>"how many active products do we have?"</em>) and the
 * assistant answers using two whitelisted tools — {@code Product_search} and {@code
 * Product_stats} — that delegate to {@link ProductService}, which is itself backed by the Holon
 * Datastore. {@code Product_search} also pushes the matched text into the grid's own search field
 * so the chat answer and the grid stay in sync.
 *
 * <p>Requires the {@code com.vaadin.experimental.aiComponents} feature flag (see
 * {@code vaadin-featureflags.properties}), {@code @Push} (see {@code DemoApplication}), and an
 * {@link LLMProvider} bean — see {@code application.properties} ({@code spring.ai.ollama.*}),
 * backed by a free, local <a href="https://ollama.com">Ollama</a> server (no API key needed).
 */
@PageTitle("Product AI Assistant – Holon Demo")
@Route(value = "product-ai-assistant", layout = DemoMainLayout.class)
public class ProductAIAssistantDemoView extends Div {

    private static final String SYSTEM_PROMPT = """
            You are a helpful assistant for the Product catalog demo. Use the Product_search tool \
            when the user asks to find or filter products by name or category — it also updates \
            the grid below to match. Use the Product_stats tool for aggregate questions (counts, \
            average price). Keep answers concise and mention how many matches were found.""";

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

        AIAssistant assistant = AIAssistant.builder(llmProvider, SYSTEM_PROMPT)
                .withController(controller)
                .fullSize()
                .build();

        Div panel = new Div(assistant);
        panel.addClassName("product-ai-demo__assistant-panel");
        panel.setHeightFull();
        panel.getStyle().set("padding-left", "var(--lumo-space-m)");
        return panel;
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
            String query = arguments.get("query").asString();
            List<Product> matches = productService.search(query);

            // Keep the grid in sync with what the assistant just answered.
            bundle.getSearchOptional().ifPresent(field -> field.setValue(query));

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

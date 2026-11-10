package com.holonplatform.vaadin.flow.ai.chart.demo;

import com.holonplatform.vaadin.flow.ai.chart.ChartJsAIController;
import com.holonplatform.vaadin.flow.ai.chart.ChartQuerySpec.ChartDataResolver;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJsComponent;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.vaadin.flow.component.ai.orchestrator.AIOrchestrator;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * End-to-end demo of {@link ChartJsAIController}: a chat panel whose LLM can re-render a Holon
 * {@link ChartJsComponent} in response to natural-language requests such as
 * <em>"show total sales per region as a pie chart"</em>.
 *
 * <h3>How it works</h3>
 * <ol>
 *   <li>The view builds a {@link ChartJsComponent} showing an initial, hard-coded chart.</li>
 *   <li>A {@link ChartJsAIController} is created for that component, whitelisting the group-by
 *       properties ({@code region}, {@code tier}), the aggregatable measure ({@code amount}) and
 *       the chart types the LLM may pick.</li>
 *   <li>The controller exposes exactly one tool, {@code Chart_render}, whose JSON schema is derived
 *       from those whitelists — the LLM can only choose among allowed values, it never writes SQL
 *       and never names an un-whitelisted property.</li>
 *   <li>When the tool is called, the controller validates the arguments, builds a
 *       {@link com.holonplatform.vaadin.flow.ai.chart.ChartQuerySpec ChartQuerySpec} and hands it to
 *       the application-supplied resolver ({@link InMemorySalesChartDataResolver} here, a Holon
 *       {@code Datastore} aggregate query in production). The returned {@code label -> value} pairs
 *       are pushed into the chart, which is then refreshed.</li>
 * </ol>
 *
 * <h3>Running it in an application</h3>
 * Add {@code @Route("ai-chart-demo")} to this class, enable the Vaadin AI preview feature flag
 * ({@code com.vaadin.experimental.aiComponents}), then call {@link #startOrchestrator(LLMProvider)}
 * with your provider, e.g. {@code new SpringAILLMProvider(chatModel)}:
 *
 * <pre>{@code
 * ChartJsAIDemoView view = new ChartJsAIDemoView();
 * view.startOrchestrator(new SpringAILLMProvider(chatModel));
 * }</pre>
 *
 * The orchestrator is deliberately <em>not</em> created in the constructor so that the view — and
 * the chart/controller wiring it demonstrates — can be unit tested without an LLM, a Vaadin session
 * or a browser. See {@code ChartJsAIControllerDemoTest}.
 */
public class ChartJsAIDemoView extends VerticalLayout {

    private static final long serialVersionUID = 1L;

    /** System prompt telling the LLM what it may do with the chart. */
    public static final String SYSTEM_PROMPT = """
            You are a sales analytics assistant. The user can ask you to visualise the sales data.
            Whenever a visualisation is requested, call the Chart_render tool, choosing the chart \
            type, the group-by dimension and the aggregate operation that best answer the question. \
            Only the values listed in the tool schema are allowed. Never invent data: the tool \
            performs the query itself and renders the result.""";

    private final MessageList messageList;
    private final MessageInput messageInput;
    private final ChartJsComponent chart;
    private final transient ChartJsAIController chartController;

    /**
     * Constructor using the {@link SalesRecord#sampleData() sample dataset}.
     */
    public ChartJsAIDemoView() {
        this(new InMemorySalesChartDataResolver());
    }

    /**
     * Constructor.
     *
     * @param dataResolver the resolver executing the validated chart queries (not null)
     */
    public ChartJsAIDemoView(ChartDataResolver dataResolver) {
        // Initial chart: SUM of amount per region, i.e. what the AI would render for
        // "total sales per region as a bar chart".
        chart = ChartJs.builder()
                .type(ChartType.BAR)
                .categories("East", "North", "South", "West")
                .addSeries("SUM of amount", 2100, 2300, 600, 650)
                .chartTitle("Sales")
                .width("100%").height("400px")
                .build();
        chart.setAriaLabel("Sales chart, re-rendered by the AI assistant on request");

        chartController = ChartJsAIController.builder(chart)
                .withGroupableProperty(SalesRecord.REGION)
                .withGroupableProperty(SalesRecord.TIER)
                .withAggregateProperty(SalesRecord.AMOUNT)
                .withAllowedChartTypes(ChartType.BAR, ChartType.LINE, ChartType.PIE, ChartType.DOUGHNUT)
                .withDataResolver(dataResolver)
                .build();

        messageList = new MessageList();
        messageInput = new MessageInput();
        messageInput.setWidthFull();

        setSizeFull();
        add(chart, messageList, messageInput);
        setFlexGrow(1, messageList);
    }

    /**
     * Creates and starts the {@link AIOrchestrator} binding the chat UI, the given LLM provider and
     * the chart controller together.
     *
     * <p>Call this once, from application code that has a real {@link LLMProvider}.
     *
     * @param provider the LLM provider (not null)
     * @return the created orchestrator
     */
    public AIOrchestrator startOrchestrator(LLMProvider provider) {
        return AIOrchestrator.builder(provider, SYSTEM_PROMPT)
                .withMessageList(messageList)
                .withInput(messageInput)
                .withController(chartController)
                .withAssistantName("Sales Assistant")
                .build();
    }

    /**
     * Returns the chart the AI controller renders into.
     *
     * @return the chart component
     */
    public ChartJsComponent getChart() {
        return chart;
    }

    /**
     * Returns the AI controller exposing the {@code Chart_render} tool.
     *
     * @return the chart AI controller
     */
    public ChartJsAIController getChartController() {
        return chartController;
    }

}

package com.holonplatform.vaadin.flow.ai.chart.demo;

import com.holonplatform.vaadin.flow.components.chartjs.ChartJsComponent;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Walks through the {@link ChartJsAIDemoView} demo, simulating the LLM tool calls an
 * {@code AIOrchestrator} would make — no LLM, Vaadin session or browser required.
 *
 * <p>Each test plays the part of one user request, feeding the {@code Chart_render} tool the exact
 * JSON arguments an LLM would produce and asserting on the resulting chart element properties.
 */
class ChartJsAIControllerDemoTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ChartJsAIDemoView view;
    private LLMProvider.ToolSpec chartRenderTool;

    @BeforeEach
    void setUp() {
        view = new ChartJsAIDemoView();
        List<LLMProvider.ToolSpec> tools = view.getChartController().getTools();
        assertThat(tools).hasSize(1);
        chartRenderTool = tools.get(0);
    }

    private String callTool(String argumentsJson) {
        JsonNode arguments = JSON.readTree(argumentsJson);
        return chartRenderTool.execute(arguments);
    }

    private String dataJson() {
        return view.getChart().getElement().getProperty("dataJson");
    }

    private String chartType() {
        return view.getChart().getElement().getProperty("chartType");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // What the LLM sees: a single, whitelist-derived tool
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void the_llm_is_offered_exactly_one_chart_tool() {
        assertThat(chartRenderTool.getName()).isEqualTo("Chart_render");
        assertThat(chartRenderTool.getDescription())
                .contains(SalesRecord.REGION, SalesRecord.TIER, SalesRecord.AMOUNT);
    }

    @Test
    void the_tool_schema_only_exposes_whitelisted_values() {
        String schema = chartRenderTool.getParametersSchema();

        assertThat(schema).contains("\"region\",\"tier\"");
        assertThat(schema).contains("\"amount\"");
        assertThat(schema).contains("\"BAR\",\"LINE\",\"PIE\",\"DOUGHNUT\"");
        assertThat(schema).contains("\"COUNT\",\"SUM\",\"AVG\",\"MIN\",\"MAX\"");
        // Un-whitelisted chart types must not leak into the schema
        assertThat(schema).doesNotContain("SCATTER");
        assertThat(JSON.readTree(schema).get("required").toString())
                .isEqualTo("[\"chartType\",\"groupBy\",\"operation\"]");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // "Show total sales per region as a bar chart"
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void sum_of_amount_per_region_renders_a_bar_chart() {
        String result = callTool("""
                {"chartType":"BAR","groupBy":"region","operation":"SUM","aggregateProperty":"amount"}""");

        assertThat(result).isEqualTo("Chart rendered as BAR with 4 categories.");
        assertThat(chartType()).isEqualTo("bar");
        assertThat(dataJson())
                .contains("\"East\"", "\"North\"", "\"South\"", "\"West\"")
                .contains("\"label\":\"SUM of amount\"")
                // East 2000+100, North 1200+300+800, South 450+150, West 650
                .contains("\"data\":[2100.0,2300.0,600.0,650.0]");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // "How many orders per tier? Use a pie chart"
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void count_per_tier_renders_a_pie_chart_without_an_aggregate_property() {
        String result = callTool("""
                {"chartType":"PIE","groupBy":"tier","operation":"COUNT"}""");

        assertThat(result).isEqualTo("Chart rendered as PIE with 3 categories.");
        assertThat(chartType()).isEqualTo("pie");
        assertThat(dataJson())
                .contains("\"Bronze\"", "\"Gold\"", "\"Silver\"")
                .contains("\"label\":\"COUNT\"")
                // Bronze 2, Gold 3, Silver 3
                .contains("\"data\":[2,3,3]");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // "What's the average order value per tier?" — chart switches type and data
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void a_follow_up_request_re_renders_the_same_chart_component() {
        ChartJsComponent chart = view.getChart();
        callTool("""
                {"chartType":"BAR","groupBy":"region","operation":"SUM","aggregateProperty":"amount"}""");

        callTool("""
                {"chartType":"LINE","groupBy":"tier","operation":"AVG","aggregateProperty":"amount"}""");

        assertThat(view.getChart()).isSameAs(chart);
        assertThat(chartType()).isEqualTo("line");
        assertThat(dataJson())
                .contains("\"label\":\"AVG of amount\"")
                .doesNotContain("\"North\"");
    }

    @Test
    void min_and_max_operations_are_supported() {
        callTool("""
                {"chartType":"BAR","groupBy":"tier","operation":"MIN","aggregateProperty":"amount"}""");
        assertThat(dataJson()).contains("\"label\":\"MIN of amount\"", "\"data\":[100.0,800.0,300.0]");

        callTool("""
                {"chartType":"BAR","groupBy":"tier","operation":"MAX","aggregateProperty":"amount"}""");
        assertThat(dataJson()).contains("\"label\":\"MAX of amount\"", "\"data\":[150.0,2000.0,650.0]");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Guard rails: a hallucinating LLM cannot reach un-whitelisted data
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void grouping_by_a_non_whitelisted_property_is_rejected() {
        assertThatThrownBy(() -> callTool("""
                {"chartType":"BAR","groupBy":"salary","operation":"COUNT"}"""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("group-by property [salary] is not allowed");
    }

    @Test
    void aggregating_a_non_whitelisted_property_is_rejected() {
        assertThatThrownBy(() -> callTool("""
                {"chartType":"BAR","groupBy":"region","operation":"SUM","aggregateProperty":"cost"}"""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aggregate property [cost] is not allowed");
    }

    @Test
    void a_chart_type_outside_the_allowed_set_is_rejected() {
        assertThatThrownBy(() -> callTool("""
                {"chartType":"SCATTER","groupBy":"region","operation":"COUNT"}"""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCATTER");
    }

    @Test
    void a_non_count_operation_without_an_aggregate_property_is_rejected() {
        assertThatThrownBy(() -> callTool("""
                {"chartType":"BAR","groupBy":"region","operation":"SUM"}"""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aggregateProperty is required");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // View composition
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void the_demo_view_composes_chart_and_chat_ui() {
        assertThat(view.getComponentCount()).isEqualTo(3);
        assertThat(view.getChart().getElement().getTag()).isEqualTo("holon-chartjs");
        assertThat(ChartJsAIDemoView.SYSTEM_PROMPT).contains("Chart_render");
    }

}

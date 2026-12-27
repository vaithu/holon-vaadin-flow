package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.property.PropertyBox;
import com.iyensoft.vaadin.flow.components.LineItemEditor;
import com.iyensoft.vaadin.flow.components.TotalsCard;
import com.iyensoft.vaadin.flow.components.TotalsRow;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.BigDecimalField;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import static com.iyensoft.vaadin.flow.lines.LineSchemaAndPricingTest.INDIA;
import static com.iyensoft.vaadin.flow.lines.LineSchemaAndPricingTest.PROVIDER;
import static com.iyensoft.vaadin.flow.lines.LineSchemaAndPricingTest.TAXES;
import static com.iyensoft.vaadin.flow.lines.LineSchemaAndPricingTest.line;
import static org.assertj.core.api.Assertions.assertThat;

class LineEditorTest {

    private static final AgreementDiscountPolicy AGREEMENTS = new AgreementDiscountPolicy(List.of(
            DiscountAgreement.line("kumar", "10").forItem("web"),
            DiscountAgreement.line("kumar", "5").forGroup("Hardware"),
            DiscountAgreement.line("kumar", "2"),
            DiscountAgreement.document("kumar", "5")),
            item -> "laptop".equals(item) ? "Hardware" : null);

    private static LineEditor mockupEditor() {
        return mockupEditor(LineEditor.builder(PROVIDER, TAXES));
    }

    private static LineEditor mockupEditor(LineEditorBuilder builder) {
        Locale.setDefault(Locale.ENGLISH);
        LineEditor editor = builder
                .context(INDIA.with(LineContext.CURRENCY, "INR"))
                .discountPolicy(AGREEMENTS)
                .lookup(LineKeys.ITEM, ctx -> List.of("web", "laptop", "manual"))
                .build();
        LineSchema schema = editor.getSchema();
        editor.setLines(List.of(
                line(schema, "web", "1", "45000", "10", "18"),
                line(schema, "laptop", "2", "68000", "5", "18"),
                line(schema, "manual", "10", "400", "2", "5")));
        return editor;
    }

    private static LineItemEditor.Column<PropertyBox> column(LineEditor editor, String key) {
        return editor.getEditor().getColumns().stream().filter(c -> c.getKey().equals(key)).findFirst().orElseThrow();
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static void typeInto(Component cell, Object value) {
        HasValue field = (HasValue) cell;
        Object old = field.getValue();
        field.setValue(value);
        ComponentUtil.fireEvent(cell,
                new AbstractField.ComponentValueChangeEvent(cell, field, old, true));
    }

    private static String text(Component computedCell) {
        return ((Span) ((Div) computedCell).getComponentAt(0)).getText();
    }

    private static final LineSchemaProvider GUARDED = LineSchemaProvider.of(
            LineSchemaAndPricingTest.FIELDS.stream().map(f -> switch (f.key()) {
                case LineKeys.DISCOUNT_PCT -> f.visibleTo("DISCOUNT_VIEW", "SALES_MANAGER").editableBy("DISCOUNT_EDIT");
                case LineKeys.RATE -> f.editableBy("RATE_EDIT");
                default -> f;
            }).toList(), TAXES);

    private static List<String> totalsLabels(LineEditor editor) {
        return find(editor, TotalsCard.class).getFirst().getRows().stream().map(r -> r.getLabel().getText())
                .toList();
    }

    @Test
    void permissions_byDefault_showAndAllowEveryColumn() {
        LineEditor editor = mockupEditor(LineEditor.builder(GUARDED, TAXES));

        assertThat(editor.getEditor().getColumns()).extracting(LineItemEditor.Column::getKey)
                .contains(LineKeys.DISCOUNT_PCT, LineKeys.RATE);
        assertThat(column(editor, LineKeys.RATE).render(editor.getLines().get(0))).isInstanceOf(HasValue.class);
        assertThat(totalsLabels(editor)).contains("Gross", "Line discounts");
    }

    @Test
    void permissions_hideAColumnAndItsTotals_butStillPriceIt() {
        LineEditor editor = mockupEditor(LineEditor.builder(GUARDED, TAXES).permissions(p -> false));
        PropertyBox web = editor.getLines().get(0);

        assertThat(editor.getEditor().getColumns()).extracting(LineItemEditor.Column::getKey)
                .doesNotContain(LineKeys.DISCOUNT_PCT);
        assertThat(totalsLabels(editor)).doesNotContain("Gross", "Line discounts")
                .startsWith("Amount").contains("Total");
        assertThat(((Div) column(editor, LineKeys.NET).render(web)).getComponentCount()).isEqualTo(1);
        assertThat(editor.getResult().total()).isEqualByComparingTo("194143.90");
    }

    @Test
    void permissions_showAColumnWithoutAnInput_toWhoMaySeeButNotChangeIt() {
        LineEditor editor = mockupEditor(LineEditor.builder(GUARDED, TAXES)
                .permissions(p -> p.equals("SALES_MANAGER")));
        PropertyBox web = editor.getLines().get(0);

        Component discount = column(editor, LineKeys.DISCOUNT_PCT).render(web);
        assertThat(discount).isNotInstanceOf(HasValue.class);
        assertThat(text(discount)).isEqualTo("10%");
        assertThat(column(editor, LineKeys.RATE).render(web)).isNotInstanceOf(HasValue.class);
        assertThat(column(editor, LineKeys.QUANTITY).render(web)).isInstanceOf(HasValue.class);
        assertThat(totalsLabels(editor)).contains("Gross", "Line discounts");
    }

    @Test
    void columns_followTheSchemaOfTheContext() {
        LineEditor editor = mockupEditor();

        assertThat(editor.getEditor().getColumns()).extracting(LineItemEditor.Column::getKey)
                .containsExactly("item", "hsn", "taxRate", "quantity", "rate", "discountPct", "net", "taxable",
                        "tax_CGST", "tax_SGST", "total", "description");
        assertThat(column(editor, "taxRate").getHeader()).isEqualTo("GST Rate");
        assertThat(column(editor, "description").isDetail()).isTrue();
    }

    @Test
    void totals_matchTheMockup_withTheCustomersDocumentDiscount() {
        LineEditor editor = mockupEditor();

        assertThat(editor.getDocumentDiscount()).isEqualTo(DocumentDiscount.percent(new BigDecimal("5")));
        assertThat(editor.getResult().taxable()).isEqualByComparingTo("164939");
        assertThat(editor.getResult().total()).isEqualByComparingTo("194143.90");
    }

    @Test
    void editingAnInput_repricesAndUpdatesComputedCellsInPlace() {
        LineEditor editor = mockupEditor();
        PropertyBox web = editor.getLines().get(0);
        Component net = column(editor, LineKeys.NET).render(web);
        assertThat(text(net)).contains("40,500");

        typeInto(column(editor, LineKeys.QUANTITY).render(web), new BigDecimal("2"));

        assertThat(editor.getSchema().decimal(web, LineKeys.NET)).isEqualByComparingTo("81000");
        assertThat(text(net)).contains("81,000");
        assertThat(editor.getResult().gross()).isEqualByComparingTo("230000");
    }

    @Test
    void pickingAnItem_proposesTheAgreedDiscount_andShowsWhenItIsChanged() {
        LineEditor editor = mockupEditor();
        editor.getEditor().addRow();
        PropertyBox added = editor.getLines().get(3);

        typeInto(column(editor, LineKeys.ITEM).render(added), "laptop");

        assertThat(editor.getSchema().decimal(added, LineKeys.DISCOUNT_PCT)).isEqualByComparingTo("5");
        BigDecimalField discount = (BigDecimalField) column(editor, LineKeys.DISCOUNT_PCT).render(added);
        assertThat(discount.getHelperText()).isEqualTo("Agreed 5%");

        typeInto(discount, new BigDecimal("8"));

        assertThat(discount.getHelperText()).isEqualTo("Agreed 5% · changed");
    }

    @Test
    void changingTheContext_swapsColumnsAndKeepsTheEnteredValues() {
        LineEditor editor = mockupEditor();
        editor.setDocumentDiscount(DocumentDiscount.amount(new BigDecimal("100")));

        editor.setContext(LineContext.of(LineContext.COUNTRY, "DE", LineContext.CUSTOMER, "kumar",
                LineContext.CURRENCY, "EUR"));

        assertThat(editor.getEditor().getColumns()).extracting(LineItemEditor.Column::getKey)
                .contains("unit", "tax_VAT").doesNotContain("hsn", "tax_CGST");
        assertThat(editor.getLines()).hasSize(3);
        assertThat(editor.getSchema().get(editor.getLines().get(1), LineKeys.ITEM)).isEqualTo("laptop");
        assertThat(editor.getDocumentDiscount()).isEqualTo(DocumentDiscount.amount(new BigDecimal("100")));
        assertThat(editor.getResult().taxes()).containsOnlyKeys(new TaxComponent("VAT", "VAT"));
    }

    private static <C extends Component> List<C> find(Component root, Class<C> type) {
        List<C> found = new java.util.ArrayList<>();
        root.getChildren().forEach(child -> {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            }
            found.addAll(find(child, type));
        });
        return found;
    }

    private static TotalsRow totalsRow(LineEditor editor, String label) {
        return find(editor, TotalsCard.class).getFirst().getRows().stream()
                .filter(r -> r.getLabel().getText().startsWith(label)).findFirst().orElseThrow();
    }

    @Test
    void bulkDelete_removesTheSelectedLinesAndReprices() {
        LineEditor editor = mockupEditor(LineEditor.builder(PROVIDER, TAXES).bulkDelete());
        LineItemEditor<PropertyBox> lines = editor.getEditor();
        assertThat(lines.getDeleteSelectedButton().isVisible()).isFalse();

        lines.select(editor.getLines().get(0), true);
        lines.select(editor.getLines().get(2), true);

        assertThat(lines.getDeleteSelectedButton().isVisible()).isTrue();
        assertThat(lines.getDeleteSelectedButton().getText()).isEqualTo("Delete selected (2)");
        lines.getDeleteSelectedButton().click();

        assertThat(editor.getLines()).extracting(l -> editor.getSchema().get(l, LineKeys.ITEM))
                .containsExactly("laptop");
        assertThat(editor.getResult().gross()).isEqualByComparingTo("136000");
        assertThat(lines.getSelectedRows()).isEmpty();
        assertThat(lines.getDeleteSelectedButton().isVisible()).isFalse();
    }

    @Test
    void bulkDelete_tellsEqualLinesApart() {
        LineEditor editor = mockupEditor(LineEditor.builder(PROVIDER, TAXES).bulkDelete());
        LineSchema schema = editor.getSchema();
        PropertyBox first = line(schema, "web", "1", "100", "0", "18");
        PropertyBox twin = line(schema, "web", "1", "100", "0", "18");
        editor.setLines(List.of(first, twin));
        PropertyBox kept = editor.getLines().get(0);

        editor.getEditor().select(editor.getLines().get(1), true);
        editor.getEditor().deleteSelected();

        assertThat(editor.getLines()).hasSize(1);
        assertThat(editor.getLines().get(0)).isSameAs(kept);
    }

    @Test
    void replacingTheLines_clearsTheSelection() {
        LineEditor editor = mockupEditor(LineEditor.builder(PROVIDER, TAXES).bulkDelete());
        editor.getEditor().select(editor.getLines().get(0), true);

        editor.setContext(LineContext.of(LineContext.COUNTRY, "DE", LineContext.CURRENCY, "EUR"));

        assertThat(editor.getEditor().getSelectedRows()).isEmpty();
        assertThat(editor.getEditor().getColumns()).isNotEmpty();
    }

    @Test
    void editableLines_keepComponentInputs_andRenderTheDeleteButtonAndTogglesInTheBrowser() {
        LineEditor editor = mockupEditor();
        var grid = find(editor, com.vaadin.flow.component.grid.Grid.class).getFirst();

        assertThat(column(editor, LineKeys.QUANTITY).getLitRenderer()).isNull();
        assertThat(grid.getColumnByKey("__delete").getRenderer())
                .isInstanceOf(com.vaadin.flow.data.renderer.LitRenderer.class);
        Component toggle = editor.getEditor().getToggleDetailsButton();
        assertThat(toggle.getElement().getNode()
                .getFeature(com.vaadin.flow.internal.nodefeature.ElementListenerMap.class)
                .getExpressions("click")).isEmpty();
    }

    @Test
    void bulkAdd_putsTheCountInFrontOfTheOneAddButton() {
        LineEditor editor = mockupEditor(LineEditor.builder(PROVIDER, TAXES).bulkAdd());
        LineItemEditor<PropertyBox> lines = editor.getEditor();
        var count = find(editor, com.vaadin.flow.component.textfield.IntegerField.class).getFirst();
        int before = lines.getRows().size();

        assertThat(lines.getAddButton().getText()).isEqualTo("Add item");
        count.setValue(3);
        assertThat(lines.getAddButton().getText()).isEqualTo("Add 3 items");
        lines.getAddButton().click();
        assertThat(lines.getRows()).hasSize(before + 3);
        assertThat(find(editor, com.vaadin.flow.component.button.Button.class))
                .extracting(b -> b.getText()).noneMatch(t -> t != null && t.contains("Add Rows"));
    }

    @Test
    void percentInputs_haveNoSuffix_becauseTheHeaderSaysPercent() {
        LineEditor editor = mockupEditor();
        var field = (com.vaadin.flow.component.textfield.BigDecimalField) column(editor, LineKeys.DISCOUNT_PCT)
                .render(editor.getLines().get(0));
        assertThat(field.getSuffixComponent()).isNull();
    }

    @Test
    void duplicateRow_insertsACopyBelow_keepingTheAgreedDiscount() {
        LineEditor editor = mockupEditor();
        LineItemEditor<PropertyBox> lines = editor.getEditor();
        PropertyBox laptop = editor.getLines().get(1);
        assertThat(lines.getElement().hasAttribute("data-ile-copy")).isTrue();

        PropertyBox copy = lines.duplicateRow(laptop);

        assertThat(copy).isNotNull().isNotSameAs(laptop);
        assertThat(editor.getLines()).hasSize(4);
        assertThat(editor.getLines().get(2)).isSameAs(copy);
        assertThat(editor.getSchema().decimal(copy, LineKeys.QUANTITY)).isEqualByComparingTo("2");
        assertThat(editor.agreedPercent(copy)).isEqualTo(editor.agreedPercent(laptop));
        assertThat(lines.getElement().getAttribute("data-ile-rows")).isEqualTo("4");
        assertThat(editor.getResult().total()).isGreaterThan(new BigDecimal("194143.90"));
    }

    @Test
    void moveRow_reordersWithinBounds() {
        LineEditor editor = mockupEditor();
        LineItemEditor<PropertyBox> lines = editor.getEditor();
        PropertyBox web = editor.getLines().get(0);

        assertThat(lines.moveRow(web, -1)).isFalse();
        assertThat(lines.moveRow(web, 1)).isTrue();
        assertThat(editor.getLines().get(1)).isSameAs(web);
        assertThat(lines.moveRow(web, 2)).isFalse();
        assertThat(lines.moveRow(web, 1)).isTrue();
        assertThat(editor.getLines().get(2)).isSameAs(web);
    }

    @Test
    void keyShortcuts_doNothingWhenReadOnly() throws Exception {
        LineEditor editor = mockupEditor(LineEditor.builder(PROVIDER, TAXES).readOnly());
        LineItemEditor<PropertyBox> lines = editor.getEditor();
        assertThat(lines.getElement().hasAttribute("data-ile-add")).isFalse();
        assertThat(lines.getElement().hasAttribute("data-ile-copy")).isFalse();
        assertThat(lines.getElement().hasAttribute("data-ile-move")).isFalse();

        var append = LineItemEditor.class.getDeclaredMethod("keyAppend", String.class);
        append.setAccessible(true);
        append.invoke(lines, LineKeys.ITEM);
        var duplicate = LineItemEditor.class.getDeclaredMethod("keyDuplicate", int.class, String.class);
        duplicate.setAccessible(true);
        duplicate.invoke(lines, 0, LineKeys.ITEM);
        var move = LineItemEditor.class.getDeclaredMethod("keyMove", int.class, int.class, String.class);
        move.setAccessible(true);
        move.invoke(lines, 0, 1, LineKeys.ITEM);

        assertThat(editor.getLines()).hasSize(3);
        assertThat(editor.getSchema().get(editor.getLines().get(0), LineKeys.ITEM)).isEqualTo("web");
    }

    @Test
    void keyAppend_addsOneLine_untilTheEditorIsFull() throws Exception {
        LineEditor editor = mockupEditor();
        LineItemEditor<PropertyBox> lines = editor.getEditor();
        lines.setMaxRows(4);
        var append = LineItemEditor.class.getDeclaredMethod("keyAppend", String.class);
        append.setAccessible(true);

        append.invoke(lines, LineKeys.ITEM);
        append.invoke(lines, LineKeys.ITEM);

        assertThat(editor.getLines()).hasSize(4);
        assertThat(lines.getElement().hasAttribute("data-ile-add")).isFalse();
    }

    @Test
    void readOnly_showsValuesWithoutEditControls_andKeepsTheTotals() {
        LineEditor editor = mockupEditor(LineEditor.builder(PROVIDER, TAXES).readOnly().bulkAdd().bulkDelete());
        LineItemEditor<PropertyBox> lines = editor.getEditor();
        PropertyBox web = editor.getLines().get(0);

        assertThat(text(column(editor, LineKeys.ITEM).render(web))).isEqualTo("web");
        assertThat(text(column(editor, LineKeys.DISCOUNT_PCT).render(web))).isEqualTo("10%");
        assertThat(lines.getColumns()).allSatisfy(c -> assertThat(c.getLitRenderer()).isNotNull());
        assertThat(find(editor, com.vaadin.flow.component.grid.Grid.class).getFirst().getColumnByKey("__delete"))
                .isNull();
        assertThat(find(editor, com.vaadin.flow.component.grid.Grid.class).getFirst().getColumnByKey("__select"))
                .isNull();
        assertThat(find(editor, com.vaadin.flow.component.button.Button.class))
                .filteredOn(Component::isVisible).extracting(b -> b.getText())
                .doesNotContain("Add item");
        assertThat(find(editor, com.vaadin.flow.component.textfield.IntegerField.class))
                .noneMatch(Component::isVisible);
        assertThat(lines.getDeleteSelectedButton().isVisible()).isFalse();
        assertThat(lines.validateRows()).isEmpty();
        assertThat(editor.getResult().total()).isEqualByComparingTo("194143.90");
    }

    @Test
    @SuppressWarnings("unchecked")
    void pickedItems_getTheAgreedDiscountAndTheItemListeners() throws Exception {
        LineEditor editor = mockupEditor(LineEditor.builder(PROVIDER, TAXES)
                .onChange(LineKeys.ITEM, (schema, line) -> schema.set(line, LineKeys.RATE, new BigDecimal("68000")))
                .itemPicker("Pick items", List.of("laptop"), s -> s, null, s -> s));
        java.lang.reflect.Field mapperField = LineItemEditor.class.getDeclaredField("pickerRowMapper");
        mapperField.setAccessible(true);
        var mapper = (java.util.function.BiFunction<Object, Integer, PropertyBox>) mapperField.get(editor.getEditor());

        PropertyBox picked = mapper.apply("laptop", 3);

        LineSchema schema = editor.getSchema();
        assertThat(schema.get(picked, LineKeys.ITEM)).isEqualTo("laptop");
        assertThat(schema.decimal(picked, LineKeys.QUANTITY)).isEqualByComparingTo("3");
        assertThat(schema.decimal(picked, LineKeys.RATE)).isEqualByComparingTo("68000");
        assertThat(schema.decimal(picked, LineKeys.DISCOUNT_PCT)).isEqualByComparingTo("5");
        assertThat(editor.agreedPercent(picked)).contains(new BigDecimal("5"));
    }

    @Test
    void totals_followTheMockupOrder_andSplitDiscountsPerLine() {
        LineEditor editor = mockupEditor();

        assertThat(find(editor, TotalsCard.class).getFirst().getRows())
                .extracting(r -> r.getLabel().getText())
                .containsExactly("Gross", "Line discounts", "Amount", "Document discount (5%)", "Taxable value",
                        "CGST", "SGST", "Total");
        TotalsRow documentDiscount = totalsRow(editor, "Document discount");
        assertThat(documentDiscount.getBreakdown()).extracting(r -> r.getLabel().getText())
                .containsExactly("1. web", "2. laptop", "3. manual");
        assertThat(documentDiscount.isExpanded()).isFalse();
        assertThat(documentDiscount.getBreakdownToggle().getElement().getAttribute("aria-expanded"))
                .isEqualTo("false");
        assertThat(documentDiscount.getElement().getChildren()
                .filter(e -> e.getClassList().contains(CssClasses.CLASS_TOTALS_CARD_BREAKDOWN)).findFirst().orElseThrow()
                .hasAttribute("hidden")).isTrue();
        assertThat(documentDiscount.getBreakdownToggle().getElement().getChildren().map(e -> e.getText()))
                .containsExactly("per line", "hide");
    }

    @Test
    void theFooterIsUpdatedInPlace_soAnOpenBreakdownStaysOpen() {
        LineEditor editor = mockupEditor();
        TotalsCard card = find(editor, TotalsCard.class).getFirst();
        TotalsRow lineDiscounts = totalsRow(editor, "Line discounts");
        lineDiscounts.setExpanded(true);

        PropertyBox web = editor.getLines().get(0);
        typeInto(column(editor, LineKeys.QUANTITY).render(web), new BigDecimal("2"));

        assertThat(find(editor, TotalsCard.class)).containsExactly(card);
        assertThat(totalsRow(editor, "Line discounts")).isSameAs(lineDiscounts);
        assertThat(lineDiscounts.isExpanded()).isTrue();
        assertThat(lineDiscounts.getBreakdownToggle().getElement().getAttribute("aria-expanded")).isEqualTo("true");
        assertThat(lineDiscounts.getBreakdown().getFirst().getValue().getText()).contains("9,000");
    }
}

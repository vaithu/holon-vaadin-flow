package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.vaadin.flow.components.Input;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.LineItemEditor;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.iyensoft.vaadin.flow.lines.LineSchemaAndPricingTest.PROVIDER;
import static com.iyensoft.vaadin.flow.lines.LineSchemaAndPricingTest.TAXES;
import static com.iyensoft.vaadin.flow.lines.LineSchemaAndPricingTest.line;
import static org.assertj.core.api.Assertions.assertThat;

class LineEditorFormStepTest {

    @BeforeEach
    void ui() {
        Locale.setDefault(Locale.ENGLISH);
        UI.setCurrent(new UI());
    }

    @AfterEach
    void noUi() {
        UI.setCurrent(null);
    }

    private final List<Quote> saved = new ArrayList<>();

    private EntityFormBuilder.Form<Quote> form() {
        return Components.entityForm(Quote.class, Quote::new)
                .entityLabel("quotation")
                .initialValues(q -> {
                    q.setCountry("IN");
                    q.setCustomer("kumar");
                })
                .formStep("Customer", "Who and where", s -> s.fields("customer", "country"))
                .formStep("Items", "What is quoted", s -> s.lines(
                        () -> LineEditor.builder(PROVIDER, TAXES).requireLines(),
                        q -> LineContext.of(LineContext.COUNTRY, q.getCountry(), LineContext.CUSTOMER,
                                q.getCustomer(), LineContext.PLACE_OF_SUPPLY, "INTRA"),
                        (q, lines) -> {
                            q.setLines(lines.getLines());
                            q.setTotal(lines.getResult().total().toPlainString());
                        }))
                .saveEntity(q -> {
                    saved.add(q);
                    return null;
                })
                .build();
    }

    private static LineEditor lineEditor(EntityFormBuilder.Form<Quote> form) {
        return find(form.steps().get(1), LineEditor.class).getFirst();
    }

    @SuppressWarnings("unchecked")
    private static Input<String> input(EntityFormBuilder.Form<Quote> form, String property) {
        return (Input<String>) form.steps().get(0).findContentPanels().get(0).getForm().getBindings()
                .filter(b -> property.equals(b.getProperty().getName())).findFirst().orElseThrow().getElement();
    }

    private static <C extends Component> List<C> find(Component root, Class<C> type) {
        List<C> found = new ArrayList<>();
        root.getChildren().forEach(child -> {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            } else {
                found.addAll(find(child, type));
            }
        });
        return found;
    }

    @Test
    void theLinesStep_startsInTheContextOfTheDefaults() {
        LineEditor lines = lineEditor(form());

        assertThat(lines.getContext().get(LineContext.COUNTRY)).contains("IN");
        assertThat(lines.getEditor().getColumns()).extracting(LineItemEditor.Column::getKey).contains("hsn");
    }

    @Test
    void changingAFieldOfTheForm_switchesTheColumns_andKeepsTheLines() {
        EntityFormBuilder.Form<Quote> form = form();
        LineEditor lines = lineEditor(form);
        lines.setLines(List.of(line(lines.getSchema(), "web", "1", "45000", "0", "18")));

        input(form, "country").setValue("DE");

        assertThat(lines.getContext().get(LineContext.COUNTRY)).contains("DE");
        assertThat(lines.getEditor().getColumns()).extracting(LineItemEditor.Column::getKey)
                .contains("tax_VAT").doesNotContain("hsn");
        assertThat(lines.getLines()).hasSize(1);
    }

    @Test
    void save_isRefusedWithoutLines() {
        EntityFormBuilder.Form<Quote> form = form();

        assertThat(form.save()).isFalse();
        assertThat(saved).isEmpty();
    }

    @Test
    void save_copiesTheLinesAndTotalsIntoTheEntity() {
        EntityFormBuilder.Form<Quote> form = form();
        LineEditor lines = lineEditor(form);
        lines.setLines(List.of(line(lines.getSchema(), "web", "1", "45000", "0", "18")));

        assertThat(form.save()).isTrue();

        assertThat(saved).hasSize(1);
        assertThat(saved.getFirst().getLines()).hasSize(1);
        assertThat(saved.getFirst().getCountry()).isEqualTo("IN");
        assertThat(saved.getFirst().getTotal()).isNotBlank();
    }

    public static class Quote {

        private String customer;
        private String country;
        private String total;
        private List<PropertyBox> lines = new ArrayList<>();

        public String getCustomer() {
            return customer;
        }

        public void setCustomer(String customer) {
            this.customer = customer;
        }

        public String getCountry() {
            return country;
        }

        public void setCountry(String country) {
            this.country = country;
        }

        public String getTotal() {
            return total;
        }

        public void setTotal(String total) {
            this.total = total;
        }

        public List<PropertyBox> getLines() {
            return lines;
        }

        public void setLines(List<PropertyBox> lines) {
            this.lines = lines;
        }
    }
}

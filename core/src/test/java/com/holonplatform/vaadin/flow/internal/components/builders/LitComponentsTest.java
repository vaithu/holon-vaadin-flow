package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.data.renderer.LitRenderer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LitComponentsTest {

    private static String templateOf(LitRenderer<?> renderer) {
        try {
            Field f = LitRenderer.class.getDeclaredField("templateExpression");
            f.setAccessible(true);
            return (String) f.get(renderer);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static LitRendererBuilder<String> builder() {
        return LitRendererBuilder.create();
    }

    @Test
    void staticStringsAreEscapedAndBindingsKept() {
        String t = templateOf(builder()
                .badge(b -> b.text("`${alert(1)}` <b> ${item.name}").ariaLabel("a\"b\\"))
                .build());
        assertThat(t).doesNotContain("${alert").doesNotContain("`").doesNotContain("<b>")
                .contains("${item.name}").contains("aria-label=\"a&#34;b&#92;\"");
    }

    @Test
    void invalidNamesAreRejected() {
        assertThatThrownBy(() -> builder().element("div onload", e -> {}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder().badge(b -> b.attribute("onclick", "x()")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder().badge(b -> b.onClick("a();b")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder().when("alert(1)", c -> {}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void conditionalAndRepeatedContent() {
        String t = templateOf(builder()
                .when("item.overdue", c -> c.badge(b -> b.text("Overdue")))
                .forEach("${item.tags}", c -> c.badge(b -> b.text("${each}")))
                .build());
        assertThat(t).contains("${item.overdue ? html`<vaadin-badge>Overdue</vaadin-badge>` : ''}")
                .contains("${(item.tags || []).map((each) => html`<vaadin-badge>${each}</vaadin-badge>`)}");
    }

    @Test
    void fieldsBindLivePropertiesAndStopClickPropagation() {
        String t = templateOf(builder()
                .textField(f -> f.value("${item.name}").onValueChange("rename"))
                .switchField(s -> s.checked("${item.active}").onValueChange("toggle"))
                .build());
        assertThat(t).contains(".value=\"${live(item.name)}\"").contains(".checked=\"${live(item.active)}\"")
                .contains("rename(el.value)").contains("toggle(el.checked)").contains("e.stopPropagation()");
    }

    @Test
    void unsafeStaticLinkIsNeutralised() {
        assertThat(templateOf(builder().link(a -> a.href("javascript:alert(1)")).build()))
                .contains("href=\"#\"");
        assertThat(templateOf(builder().link(a -> a.href("orders/1")).build()))
                .contains("href=\"orders/1\"");
    }

    @Test
    void containersNest() {
        String t = templateOf(builder()
                .div(d -> d.horizontalLayout(h -> h.verticalLayout(v -> v.className("custom").badge(b -> b.text("x"))))
                        .checkbox(c -> c.checked("${item.a}")))
                .build());
        assertThat(t).startsWith("<div><div class=\"flex flex-row\"><div class=\"flex flex-col custom\"><vaadin-badge>x")
                .contains("<vaadin-checkbox");
    }

    @Test
    void gridCellAcceptsAnyComponent() {
        String t = templateOf(LitRendererBuilder.<String>gridCell()
                .withProperty("status", s -> s)
                .addRow(r -> r.end(c -> c.badge(b -> b.text("${item.status}"))))
                .build());
        assertThat(t).contains("<div class=\"gcb-end\"><vaadin-badge>${item.status}</vaadin-badge></div>");
    }

    @Test
    void nestedLucideIconsUseSvgSources() {
        String t = templateOf(builder()
                .element("div", div -> div.icon(LucideIcon.USER).prefixIcon(LucideIcon.PENCIL))
                .build());
        assertThat(t).contains("<vaadin-icon src=\"assets/lucide/user.svg\"></vaadin-icon>")
                .contains("<vaadin-icon src=\"assets/lucide/pencil.svg\" slot=\"prefix\"></vaadin-icon>");
    }
}

package com.iyensoft.vaadin.flow.internal.components.builders;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.components.Input;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;

class DefaultEntityFormBuilderReadOnlyTest {

    @Test
    void readOnly_appendsPropertyToExplicitFields() {
        EntityFormBuilder.Form<FormBean> form = Components.entityForm(FormBean.class, FormBean::new)
                .formStep("Details", "", step -> step.fields("name").readOnly("operatingCountry"))
                .build();

        assertFalse(input(form, "name").isReadOnly());
        assertTrue(input(form, "operatingCountry").isReadOnly());
    }

    @Test
    void readOnly_keepsImplicitFieldsAndMarksRequestedProperty() {
        EntityFormBuilder.Form<FormBean> form = Components.entityForm(FormBean.class, FormBean::new)
                .formStep("Details", "", step -> step.readOnly("operatingCountry"))
                .build();

        assertFalse(input(form, "name").isReadOnly());
        assertTrue(input(form, "operatingCountry").isReadOnly());
    }

    @Test
    void readOnly_appendsPropertyWhenFieldsAreDeclaredAfterIt() {
        EntityFormBuilder.Form<FormBean> form = Components.entityForm(FormBean.class, FormBean::new)
                .formStep("Details", "", step -> step.readOnly("operatingCountry").fields("name"))
                .build();

        assertFalse(input(form, "name").isReadOnly());
        assertTrue(input(form, "operatingCountry").isReadOnly());
    }

    private static Input<?> input(EntityFormBuilder.Form<FormBean> form, String property) {
        return form.steps().get(0).findContentPanels().get(0).getForm().getBindings()
                .filter(binding -> property.equals(binding.getProperty().getName()))
                .findFirst()
                .orElseThrow()
                .getElement();
    }

    public static class FormBean {

        private String name;
        private String operatingCountry;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getOperatingCountry() {
            return operatingCountry;
        }

        public void setOperatingCountry(String operatingCountry) {
            this.operatingCountry = operatingCountry;
        }
    }
}

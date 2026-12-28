package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.ResetPasswordPage;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultResetPasswordPageBuilder;

/** Fluent builder for {@link ResetPasswordPage}. */
public interface ResetPasswordPageBuilder
        extends ResetPasswordPageConfigurator<ResetPasswordPageBuilder>,
        ComponentBuilder<ResetPasswordPage, ResetPasswordPageBuilder> {

    static ResetPasswordPageBuilder create() {
        return create(new ResetPasswordPage());
    }

    static ResetPasswordPageBuilder create(ResetPasswordPage page) {
        return new DefaultResetPasswordPageBuilder(page);
    }
}

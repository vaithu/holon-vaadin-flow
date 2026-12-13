package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.ForgotPasswordPage;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultForgotPasswordPageBuilder;

/**
 * Fluent builder for {@link ForgotPasswordPage} components.
 */
public interface ForgotPasswordPageBuilder
        extends ForgotPasswordPageConfigurator<ForgotPasswordPageBuilder>,
        ComponentBuilder<ForgotPasswordPage, ForgotPasswordPageBuilder> {

    /**
     * Create a new {@link ForgotPasswordPageBuilder} for a fresh {@link ForgotPasswordPage}.
     *
     * @return a new builder
     */
    static ForgotPasswordPageBuilder create() {
        return create(new ForgotPasswordPage());
    }

    /**
     * Create a new {@link ForgotPasswordPageBuilder} for the given {@link ForgotPasswordPage}.
     *
     * @param forgotPasswordPage the reset-password page to build (not null)
     * @return a new builder
     */
    static ForgotPasswordPageBuilder create(ForgotPasswordPage forgotPasswordPage) {
        return new DefaultForgotPasswordPageBuilder(forgotPasswordPage);
    }
}

package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.ForgotPasswordPage;
import com.iyensoft.vaadin.flow.components.builders.ForgotPasswordPageBuilder;

public class DefaultForgotPasswordPageBuilder extends AbstractForgotPasswordPageConfigurator<ForgotPasswordPageBuilder>
        implements ForgotPasswordPageBuilder {

    public DefaultForgotPasswordPageBuilder(ForgotPasswordPage component) {
        super(component);
    }

    @Override
    public ForgotPasswordPage build() {
        applyPostProcessors();
        return getComponent();
    }

    @Override
    protected ForgotPasswordPageBuilder getConfigurator() {
        return this;
    }
}

package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.ForgotPasswordPage;
import com.iyensoft.vaadin.flow.components.builders.ForgotPasswordPageConfigurator;

public class DefaultForgotPasswordPageConfigurator
        extends AbstractForgotPasswordPageConfigurator<ForgotPasswordPageConfigurator.BaseForgotPasswordPageConfigurator>
        implements ForgotPasswordPageConfigurator.BaseForgotPasswordPageConfigurator {

    public DefaultForgotPasswordPageConfigurator(ForgotPasswordPage component) {
        super(component);
    }

    @Override
    protected BaseForgotPasswordPageConfigurator getConfigurator() {
        return this;
    }
}

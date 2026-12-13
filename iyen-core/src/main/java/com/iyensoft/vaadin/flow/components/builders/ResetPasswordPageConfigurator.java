package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.iyensoft.vaadin.flow.components.ResetPasswordPage;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultResetPasswordPageConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;

/** Configurator for {@link ResetPasswordPage}. */
public interface ResetPasswordPageConfigurator<C extends ResetPasswordPageConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C> {

    C heading(String text);

    C subtitle(String text);

    C signIn(boolean visible);

    C branding(boolean visible);

    C brandingTitle(String text);

    C brandingText(String text);

    C brandingLogo(Component logo);

    C errorMessage(String message);

    C successMessage(String message);

    C withPasswordResetListener(ComponentEventListener<ResetPasswordPage.PasswordResetEvent> listener);

    C withBackToSignInListener(ComponentEventListener<ResetPasswordPage.BackToSignInEvent> listener);

    static BaseResetPasswordPageConfigurator configure(ResetPasswordPage page) {
        return new DefaultResetPasswordPageConfigurator(page);
    }

    interface BaseResetPasswordPageConfigurator
            extends ResetPasswordPageConfigurator<BaseResetPasswordPageConfigurator> {
    }
}

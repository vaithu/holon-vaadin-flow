package com.iyensoft.vaadin.flow.internal.components.builders;

import java.util.Optional;

import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.ExceptionDialog;
import com.iyensoft.vaadin.flow.components.builders.ExceptionDialogConfigurator;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;

/**
 * Base {@link ExceptionDialogConfigurator} implementation.
 *
 * @param <C> concrete configurator type
 */
public abstract class AbstractExceptionDialogConfigurator<C extends ExceptionDialogConfigurator<C>>
        extends AbstractComponentConfigurator<ExceptionDialog, C> implements ExceptionDialogConfigurator<C> {

    private boolean shouldAutoOpen;

    /**
     * Constructor.
     *
     * @param dialog dialog to configure
     */
    protected AbstractExceptionDialogConfigurator(ExceptionDialog dialog) {
        super(dialog);
    }

    @Override
    public C title(String title) {
        getComponent().setTitle(title);
        return getConfigurator();
    }

    @Override
    public C detailsPermitted(boolean permitted) {
        getComponent().setDetailsPermitted(permitted);
        return getConfigurator();
    }

    @Override
    public C autoOpen() {
        shouldAutoOpen = true;
        return getConfigurator();
    }

    protected boolean isShouldAutoOpen() {
        return shouldAutoOpen;
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }
}

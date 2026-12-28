package com.iyensoft.vaadin.flow.components;

import java.io.Serial;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.ErrorEvent;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;

/**
 * Session-wide error handler that logs every uncaught UI exception and shows it in an {@link ExceptionDialog}.
 *
 * <p>Registered automatically through {@code META-INF/services/com.vaadin.flow.server.VaadinServiceInitListener}
 * (Java {@code ServiceLoader}), so it needs no Spring or other container. Applications can replace the behaviour
 * with {@link #setDetailsPermitted(boolean)} or their own {@code session.setErrorHandler(...)}.</p>
 */
public class GlobalExceptionHandler implements VaadinServiceInitListener {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static volatile boolean detailsPermitted;

    /**
     * Permits the stack trace in the dialog. Defaults to {@code false}.
     *
     * @param permitted true to show details
     */
    public static void setDetailsPermitted(boolean permitted) {
        detailsPermitted = permitted;
    }

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addSessionInitListener(
                init -> init.getSession().setErrorHandler(GlobalExceptionHandler::handle));
    }

    private static void handle(ErrorEvent event) {
        Throwable error = event.getThrowable();
        LOG.error("Unhandled UI exception", error);
        UI ui = UI.getCurrent();
        if (ui != null && !ui.isClosing()) {
            ui.access(() -> ExceptionDialog.builder(error).detailsPermitted(detailsPermitted).build().open());
        }
    }
}

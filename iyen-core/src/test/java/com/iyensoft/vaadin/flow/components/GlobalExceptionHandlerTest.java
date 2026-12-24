package com.iyensoft.vaadin.flow.components;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ServiceLoader;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.Command;
import com.vaadin.flow.server.ErrorEvent;
import com.vaadin.flow.server.ErrorHandler;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.SessionInitEvent;
import com.vaadin.flow.server.SessionInitListener;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServiceInitListener;
import com.vaadin.flow.server.VaadinSession;

class GlobalExceptionHandlerTest {

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
        VaadinSession.setCurrent(null);
    }

    @Test
    void isRegisteredThroughServiceLoader() {
        assertThat(ServiceLoader.load(VaadinServiceInitListener.class))
                .anyMatch(GlobalExceptionHandler.class::isInstance);
    }

    @Test
    void uncaughtExceptionOpensExceptionDialog() throws Exception {
        VaadinService service = mock(VaadinService.class);
        new GlobalExceptionHandler().serviceInit(new ServiceInitEvent(service));
        ArgumentCaptor<SessionInitListener> initListener = ArgumentCaptor.forClass(SessionInitListener.class);
        verify(service).addSessionInitListener(initListener.capture());

        VaadinSession session = mock(VaadinSession.class);
        when(session.hasLock()).thenReturn(true);
        when(session.access(any(Command.class))).thenAnswer(invocation -> {
            invocation.<Command>getArgument(0).execute();
            return null;
        });
        initListener.getValue().sessionInit(new SessionInitEvent(service, session, null));
        ArgumentCaptor<ErrorHandler> errorHandler = ArgumentCaptor.forClass(ErrorHandler.class);
        verify(session).setErrorHandler(errorHandler.capture());

        VaadinSession.setCurrent(session);
        UI ui = new UI();
        ui.getInternals().setSession(session);
        UI.setCurrent(ui);

        errorHandler.getValue().error(new ErrorEvent(new IllegalStateException("boom")));

        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();

        assertThat(ui.getElement().getChildren().anyMatch(e -> e.getComponent()
                .filter(ExceptionDialog.class::isInstance).isPresent())
                || ui.getChildren().anyMatch(ExceptionDialog.class::isInstance)).isTrue();
    }
}

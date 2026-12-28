package com.holonplatform.vaadin.flow.components.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinResponse;

import jakarta.servlet.http.Cookie;

class CookieUtilTest {

    @AfterEach
    void clearCurrentInstances() {
        CurrentInstance.clearAll();
    }

    private static VaadinResponse currentResponse() {
        VaadinResponse response = mock(VaadinResponse.class);
        CurrentInstance.set(VaadinResponse.class, response);
        return response;
    }

    private static void currentRequest(Cookie... cookies) {
        VaadinRequest request = mock(VaadinRequest.class);
        when(request.getCookies()).thenReturn(cookies);
        CurrentInstance.set(VaadinRequest.class, request);
    }

    private static Cookie written(VaadinResponse response) {
        ArgumentCaptor<Cookie> captor = ArgumentCaptor.forClass(Cookie.class);
        verify(response).addCookie(captor.capture());
        return captor.getValue();
    }

    @Test
    void saveCookie_withoutATime_keepsTheCookieFor30Days() {
        VaadinResponse response = currentResponse();

        CookieUtil.saveCookie("language", "ta");

        Cookie cookie = written(response);
        assertThat(cookie.getName()).isEqualTo("language");
        assertThat(cookie.getValue()).isEqualTo("ta");
        assertThat(cookie.getMaxAge()).isEqualTo((int) Duration.ofDays(30).toSeconds());
    }

    @Test
    void saveCookie_withATime_keepsTheCookieForThatTime() {
        VaadinResponse response = currentResponse();

        CookieUtil.saveCookie("language", "ta", Duration.ofDays(365));

        assertThat(written(response).getMaxAge()).isEqualTo((int) Duration.ofDays(365).toSeconds());
    }

    @Test
    void saveCookie_isForTheWholeApplicationAndHiddenFromScripts() {
        VaadinResponse response = currentResponse();

        CookieUtil.saveCookie("language", "ta", Duration.ofDays(365));

        Cookie cookie = written(response);
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.isHttpOnly()).isTrue();
    }

    @Test
    void saveCookie_withAZeroTime_makesTheBrowserDeleteIt() {
        VaadinResponse response = currentResponse();

        CookieUtil.saveCookie("language", "ta", Duration.ZERO);

        assertThat(written(response).getMaxAge()).isZero();
    }

    @Test
    void saveCookie_withATimeTooLongForACookie_isCappedNotWrappedAround() {
        VaadinResponse response = currentResponse();

        CookieUtil.saveCookie("language", "ta", Duration.ofDays(365L * 100_000));

        assertThat(written(response).getMaxAge()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void saveCookie_rejectsANullOrNegativeTime() {
        currentResponse();

        assertThatThrownBy(() -> CookieUtil.saveCookie("language", "ta", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CookieUtil.saveCookie("language", "ta", Duration.ofDays(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void saveCookie_withoutAResponse_saysSo() {
        assertThatThrownBy(() -> CookieUtil.saveCookie("language", "ta")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> CookieUtil.deleteCookie("language")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void deleteCookie_makesTheBrowserDropIt() {
        VaadinResponse response = currentResponse();

        CookieUtil.deleteCookie("language");

        Cookie cookie = written(response);
        assertThat(cookie.getName()).isEqualTo("language");
        assertThat(cookie.getMaxAge()).isZero();
        assertThat(cookie.getPath()).isEqualTo("/");
    }

    @Test
    void getCookie_findsTheCookieByName() {
        currentRequest(new Cookie("theme", "dark"), new Cookie("language", "ta"));

        assertThat(CookieUtil.getCookie("language")).map(Cookie::getValue).contains("ta");
    }

    @Test
    void getCookie_whenThereIsNoCookieOfThatName_isEmpty() {
        currentRequest(new Cookie("theme", "dark"));

        assertThat(CookieUtil.getCookie("language")).isEmpty();
    }

    @Test
    void getCookie_whenTheBrowserSentNoCookiesAtAll_isEmptyNotAFailure() {
        currentRequest((Cookie[]) null);

        assertThat(CookieUtil.getCookie("language")).isEmpty();
    }

    @Test
    void getCookie_withoutARequest_isEmpty() {
        assertThat(CookieUtil.getCookie("language")).isEmpty();
    }

}

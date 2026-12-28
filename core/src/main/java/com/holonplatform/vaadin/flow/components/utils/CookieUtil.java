package com.holonplatform.vaadin.flow.components.utils;

import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinResponse;
import com.vaadin.flow.server.VaadinService;
import jakarta.servlet.http.Cookie;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * Reads, writes and deletes cookies of the request and the response being handled by the current thread.
 *
 * <p>
 * Cookies are written for the whole application ({@code /}) and are not readable by scripts in the browser
 * ({@code HttpOnly}), so a value kept here, such as a language choice, is for the server to read.
 * </p>
 */
public class CookieUtil {

    /** How long {@link #saveCookie(String, String)} keeps a cookie: 30 days. */
    public static final Duration DEFAULT_MAX_AGE = Duration.ofDays(30);

    /**
     * Writes a cookie that the browser keeps for {@link #DEFAULT_MAX_AGE}.
     *
     * @param cookieName the name of the cookie
     * @param value      the value of the cookie
     * @return the cookie that was added to the response
     * @throws IllegalStateException when there is no response being handled by the current thread
     */
    public static Cookie saveCookie(final String cookieName, final String value) {
        return saveCookie(cookieName, value, DEFAULT_MAX_AGE);
    }

    /**
     * Writes a cookie that the browser keeps for the given time. Writing the same name again replaces the cookie and
     * starts the time again, so a cookie written each time it is used is renewed.
     *
     * @param cookieName the name of the cookie
     * @param value      the value of the cookie
     * @param maxAge     how long the browser keeps the cookie; not negative. A zero time makes the browser delete it
     * @return the cookie that was added to the response
     * @throws IllegalArgumentException when {@code maxAge} is {@code null} or negative
     * @throws IllegalStateException    when there is no response being handled by the current thread
     */
    public static Cookie saveCookie(final String cookieName, final String value, final Duration maxAge) {
        if (maxAge == null || maxAge.isNegative()) {
            throw new IllegalArgumentException("The maximum age of a cookie must not be null or negative");
        }
        final Cookie cookie = new Cookie(cookieName, value);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge((int) Math.min(maxAge.toSeconds(), Integer.MAX_VALUE));
        currentResponse().addCookie(cookie);
        return cookie;
    }

    /**
     * Deletes a cookie by telling the browser to drop it.
     *
     * @param cookieName the name of the cookie
     * @throws IllegalStateException when there is no response being handled by the current thread
     */
    public static void deleteCookie(final String cookieName) {
        final Cookie cookie = new Cookie(cookieName, "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        currentResponse().addCookie(cookie);
    }

    /**
     * Gets a cookie the browser sent with the current request.
     *
     * @param cookieName the name of the cookie
     * @return the cookie, or an empty optional when the browser sent no cookie of that name, sent no cookies at all,
     *         or there is no request being handled by the current thread
     */
    public static Optional<Cookie> getCookie(final String cookieName) {
        final VaadinRequest request = VaadinService.getCurrentRequest();
        if (request == null) {
            return Optional.empty();
        }
        final Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies).filter(c -> c.getName().equals(cookieName)).findFirst();
    }

    private static VaadinResponse currentResponse() {
        final VaadinResponse response = VaadinService.getCurrentResponse();
        if (response == null) {
            throw new IllegalStateException("No response is being handled by the current thread");
        }
        return response;
    }

}

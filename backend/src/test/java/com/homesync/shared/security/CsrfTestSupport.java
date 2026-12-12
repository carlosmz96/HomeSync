package com.homesync.shared.security;

import java.util.Arrays;
import java.util.UUID;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

import jakarta.servlet.http.Cookie;

/**
 * Soporte CSRF para tests de integración.
 *
 * Simula el mecanismo double-submit cookie utilizado por la aplicación: cookie
 * XSRF-TOKEN y cabecera X-XSRF-TOKEN.
 */
public final class CsrfTestSupport {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    private CsrfTestSupport() {
    }

    public static RequestPostProcessor csrf() {
        return request -> {
            String token = UUID.randomUUID().toString();

            Cookie[] cookies = request.getCookies() == null
                    ? new Cookie[0]
                    : Arrays.stream(request.getCookies())
                            .filter(cookie -> !CSRF_COOKIE.equals(cookie.getName()))
                            .toArray(Cookie[]::new);

            Cookie[] updatedCookies = Arrays.copyOf(cookies, cookies.length + 1);
            updatedCookies[cookies.length] = new Cookie(CSRF_COOKIE, token);

            request.setCookies(updatedCookies);
            request.addHeader(CSRF_HEADER, token);

            return request;
        };
    }

}
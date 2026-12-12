package com.homesync.identity.controller;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;
import com.homesync.shared.security.JwtService;

import jakarta.servlet.http.Cookie;
import lombok.RequiredArgsConstructor;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class AuthControllerIntegrationTest {

    private final FilterChainProxy filterChainProxy;

    private final MockMvc mockMvc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Test
    void register_shouldReturnCreated() throws Exception {
        String email = UUID.randomUUID() + "@homesync.test";
        Cookie csrfCookie = obtainCsrfCookie();

        mockMvc.perform(withCsrf(
                post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "StrongPassword123!",
                                    "displayName": "Carlos"
                                }
                                """.formatted(email)),
                csrfCookie))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").value("Carlos"))
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"));
    }

    @Test
    void register_shouldReturnBadRequest_whenRequestIsInvalid() throws Exception {
        Cookie csrfCookie = obtainCsrfCookie();

        mockMvc.perform(withCsrf(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "invalid-email",
                            "password": "123",
                            "displayName": ""
                        }
                        """),
                csrfCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    void login_shouldReturnTokenAndRefreshCookie_whenCredentialsAreValid() throws Exception {
        String email = UUID.randomUUID() + "@homesync.test";
        String password = "StrongPassword123!";

        createUser(email, password, UserStatus.ACTIVE);

        Cookie csrfCookie = obtainCsrfCookie();

        mockMvc.perform(withCsrf(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "%s"
                        }
                        """.formatted(email, password)), csrfCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string(
                        "Set-Cookie",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("refreshToken="),
                                org.hamcrest.Matchers.containsString("HttpOnly"),
                                org.hamcrest.Matchers.containsString("Path=/api/v1/auth"))));
    }

    @Test
    void protectedEndpoint_shouldReturnUnauthorized_withoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/protected-test"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_shouldReturnUnauthorized_withInvalidToken() throws Exception {
        mockMvc.perform(get("/api/v1/protected-test")
                .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_shouldPassAuthentication_withValidToken() throws Exception {
        User user = createUser(
                UUID.randomUUID() + "@homesync.test",
                "StrongPassword123!",
                UserStatus.ACTIVE);

        String token = jwtService.generateToken(user);

        // El endpoint no existe: un 404 demuestra que se ha superado
        // el filtro de autenticación y se ha llegado al DispatcherServlet.
        mockMvc.perform(get("/api/v1/protected-test")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void refresh_shouldReturnNewAccessTokenAndRotateCookie_whenTokenIsValid() throws Exception {
        String email = UUID.randomUUID() + "@homesync.test";
        String password = "StrongPassword123!";

        createUser(email, password, UserStatus.ACTIVE);

        Cookie csrfCookie = obtainCsrfCookie();

        var loginResult = mockMvc.perform(withCsrf(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "%s"
                        }
                        """.formatted(email, password)), csrfCookie))
                .andExpect(status().isOk())
                .andReturn();

        Cookie originalCookie = loginResult.getResponse().getCookie("refreshToken");

        assertNotNull(originalCookie);

        Cookie newCsrfCookie = obtainCsrfCookie();

        mockMvc.perform(withCsrf(post("/api/v1/auth/refresh")
                .cookie(originalCookie), newCsrfCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(header().string(
                        "Set-Cookie",
                        org.hamcrest.Matchers.containsString("HttpOnly")));
    }

    @Test
    void refresh_shouldReturnUnauthorized_whenCookieIsMissing() throws Exception {
        Cookie csrfCookie = obtainCsrfCookie();

        mockMvc.perform(withCsrf(post("/api/v1/auth/refresh"), csrfCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        "Set-Cookie",
                        org.hamcrest.Matchers.containsString("Max-Age=0")));
    }

    @Test
    void logout_shouldRevokeRefreshTokenAndClearCookie() throws Exception {
        String email = UUID.randomUUID() + "@homesync.test";
        String password = "StrongPassword123!";

        createUser(email, password, UserStatus.ACTIVE);

        Cookie csrfCookie = obtainCsrfCookie();

        var loginResult = mockMvc.perform(withCsrf(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "%s"
                        }
                        """.formatted(email, password)), csrfCookie))
                .andExpect(status().isOk())
                .andReturn();

        Cookie refreshCookie = loginResult.getResponse().getCookie("refreshToken");

        assertNotNull(refreshCookie);

        Cookie newCsrfCookie = obtainCsrfCookie();

        mockMvc.perform(withCsrf(post("/api/v1/auth/logout")
                .cookie(refreshCookie), newCsrfCookie))
                .andExpect(status().isNoContent())
                .andExpect(header().string(
                        "Set-Cookie",
                        org.hamcrest.Matchers.containsString("Max-Age=0")));

        Cookie afterLogoutCsrf = obtainCsrfCookie();

        mockMvc.perform(withCsrf(
                post("/api/v1/auth/refresh").cookie(refreshCookie),
                afterLogoutCsrf))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_shouldReturnNoContent_whenCookieIsMissing() throws Exception {
        Cookie csrfCookie = obtainCsrfCookie();

        mockMvc.perform(withCsrf(post("/api/v1/auth/logout"), csrfCookie))
                .andExpect(status().isNoContent());
    }

    @Test
    void refresh_shouldRevokeTokenFamily_whenPreviousTokenIsReused() throws Exception {
        String email = UUID.randomUUID() + "@homesync.test";
        String password = "StrongPassword123!";

        createUser(email, password, UserStatus.ACTIVE);

        Cookie csrfCookie = obtainCsrfCookie();

        var loginResult = mockMvc.perform(withCsrf(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "%s",
                            "password": "%s"
                        }
                        """.formatted(email, password)), csrfCookie))
                .andExpect(status().isOk())
                .andReturn();

        Cookie originalCookie = loginResult.getResponse().getCookie("refreshToken");
        assertNotNull(originalCookie);

        Cookie newCsrfCookie = obtainCsrfCookie();

        var refreshResult = mockMvc.perform(withCsrf(
                post("/api/v1/auth/refresh").cookie(originalCookie),
                newCsrfCookie))
                .andExpect(status().isOk())
                .andReturn();

        Cookie replacementCookie = refreshResult.getResponse().getCookie("refreshToken");
        assertNotNull(replacementCookie);

        // Reutilizamos el token anterior.
        mockMvc.perform(withCsrf(
                post("/api/v1/auth/refresh").cookie(originalCookie),
                newCsrfCookie))
                .andExpect(status().isUnauthorized());

        // El token nuevo también debe haber quedado revocado.
        mockMvc.perform(withCsrf(
                post("/api/v1/auth/refresh").cookie(replacementCookie),
                newCsrfCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_shouldReturnForbidden_withoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "email": "test@homesync.test",
                            "password": "StrongPassword123!"
                        }
                        """))
                .andExpect(status().isForbidden());
    }

    @Test
    void refresh_shouldReturnForbidden_withoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(new Cookie("refreshToken", "fake-refresh-token")))
                .andExpect(status().isForbidden());
    }

    @Test
    void logout_shouldReturnForbidden_withoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                .cookie(new Cookie("refreshToken", "fake-refresh-token")))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldInspectSecurityConfiguration() throws Exception {
        var csrfFilter = filterChainProxy.getFilterChains().stream()
                .flatMap(chain -> chain.getFilters().stream())
                .filter(CsrfFilter.class::isInstance)
                .map(CsrfFilter.class::cast)
                .findFirst()
                .orElseThrow();

        Object repository = ReflectionTestUtils.getField(
                csrfFilter, "tokenRepository");

        System.out.println("Repository: " + repository.getClass().getName());

        var result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andReturn();

        System.out.println("=== CSRF ENDPOINT ===");
        System.out.println("Status: " + result.getResponse().getStatus());
        System.out.println("Headers: " + result.getResponse().getHeaderNames());
        System.out.println("Set-Cookie: " + result.getResponse().getHeaders("Set-Cookie"));
        System.out.println("Cookies: " + result.getResponse().getCookies().length);

        result.getResponse().getCookie("XSRF-TOKEN");
    }

    private User createUser(String email, String password, UserStatus status) {
        OffsetDateTime now = OffsetDateTime.now();

        User user = new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                passwordEncoder.encode(password),
                "Usuario de prueba",
                status,
                now,
                now);

        return userRepository.save(user);
    }

    private Cookie obtainCsrfCookie() throws Exception {
        var result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();

        Cookie csrfCookie = result.getResponse().getCookie("XSRF-TOKEN");

        if (csrfCookie == null) {
            System.err.println("=== DIAGNÓSTICO CSRF ===");
            System.err.println("Status: " + result.getResponse().getStatus());
            System.err.println("Headers: " + result.getResponse().getHeaderNames());

            System.err.println("Set-Cookie: "
                    + result.getResponse().getHeaders("Set-Cookie"));

            System.err.println("Cookies: "
                    + result.getResponse().getCookies().length);
        }

        assertNotNull(csrfCookie, "La cookie CSRF debería existir");

        return csrfCookie;
    }

    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request, Cookie csrfCookie) {
        return request
                .cookie(csrfCookie)
                .header("X-XSRF-TOKEN", csrfCookie.getValue());
    }

}

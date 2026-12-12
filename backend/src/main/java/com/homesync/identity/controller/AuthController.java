package com.homesync.identity.controller;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.homesync.identity.dto.LoginRequest;
import com.homesync.identity.dto.LoginResponse;
import com.homesync.identity.dto.RegisterRequest;
import com.homesync.identity.dto.UserResponse;
import com.homesync.identity.dto.VerifyEmailRequest;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;
import com.homesync.identity.service.AuthService;
import com.homesync.identity.service.EmailVerificationService;
import com.homesync.identity.service.RefreshTokenService;
import com.homesync.identity.service.UserService;
import com.homesync.shared.config.AuthCookieProperties;
import com.homesync.shared.security.JwtService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    /* Services */
    private final UserService userService;
    private final AuthService authService;
    private final JwtService jwtService;
    private final EmailVerificationService emailVerificationService;
    private final RefreshTokenService refreshTokenService;

    /* Repository */
    private final UserRepository userRepository;

    /* Properties */
    private final AuthCookieProperties authCookieProperties;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(
                request.email(),
                request.password(),
                request.displayName());

        UserResponse response = UserResponse.from(user);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = authService.authenticate(request.email(), request.password());

        String accessToken = jwtService.generateToken(user);
        String refreshToken = refreshTokenService.createToken(user.getId());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, createRefreshCookie(refreshToken).toString())
                .header(HttpHeaders.SET_COOKIE, clearCsrfCookie().toString())
                .body(LoginResponse.from(user, accessToken));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verifyEmail(request.token());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            @CookieValue(name = "refreshToken", required = false) String refreshToken) {

        if (refreshToken == null || refreshToken.isBlank()) {
            return unauthorizedResponse();
        }

        return refreshTokenService.rotateToken(refreshToken)
                .flatMap(rotatedToken -> userRepository.findById(rotatedToken.userId())
                        .map(user -> {
                            if (user.getStatus() != UserStatus.ACTIVE) {
                                return unauthorizedResponse();
                            }

                            String accessToken = jwtService.generateToken(user);
                            ResponseCookie cookie = createRefreshCookie(rotatedToken.rawToken());

                            return ResponseEntity.ok()
                                    .header(HttpHeaders.SET_COOKIE, cookie.toString())
                                    .body(LoginResponse.from(user, accessToken));
                        }))
                .orElseGet(this::unauthorizedResponse);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refreshToken", required = false) String refreshToken) {

        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenService.revokeToken(refreshToken);
        }

        ResponseCookie cookie = createRefreshCookie("")
                .mutate()
                .maxAge(Duration.ZERO)
                .build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .header(HttpHeaders.SET_COOKIE, clearCsrfCookie().toString())
                .build();
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken csrfToken) {
        csrfToken.getToken(); // Fuerza la generación del token diferido
        return ResponseEntity.noContent().build();
    }

    private ResponseCookie createRefreshCookie(String refreshToken) {
        return ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(authCookieProperties.secure())
                .path(authCookieProperties.path())
                .maxAge(authCookieProperties.refreshTokenValidity())
                .sameSite(authCookieProperties.sameSite())
                .build();
    }

    private ResponseEntity<LoginResponse> unauthorizedResponse() {
        ResponseCookie cookie = createRefreshCookie("")
                .mutate()
                .maxAge(Duration.ZERO)
                .build();

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }

    private ResponseCookie clearCsrfCookie() {
        return ResponseCookie.from("XSRF-TOKEN", "")
                .httpOnly(false)
                .secure(authCookieProperties.secure())
                .path("/")
                .maxAge(Duration.ZERO)
                .sameSite(authCookieProperties.sameSite())
                .build();
    }

}
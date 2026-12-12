package com.homesync.shared.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "homesync.auth.cookie")
public record AuthCookieProperties(
        boolean secure,
        String sameSite,
        String path,
        Duration refreshTokenValidity) {
}
package com.homesync.identity.event;

public record EmailVerificationRequestedEvent(
        String email,
        String displayName,
        String rawToken) {
}

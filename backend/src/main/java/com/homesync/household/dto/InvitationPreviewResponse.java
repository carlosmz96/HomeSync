package com.homesync.household.dto;

import java.time.OffsetDateTime;

public record InvitationPreviewResponse(
        String householdName,
        OffsetDateTime expiresAt) {
}
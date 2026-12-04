package com.oist.cardauth.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotifyRequest(@NotBlank String txnId,
                                @NotBlank @Size(max = 40) String type,
                                @NotBlank @Size(max = 500) String message) {
    }

    public record NotifyResponse(Long id, String txnId, String type, Instant createdAt) {
    }
}

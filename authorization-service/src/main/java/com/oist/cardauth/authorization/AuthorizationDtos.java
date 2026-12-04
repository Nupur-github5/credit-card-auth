package com.oist.cardauth.authorization;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public final class AuthorizationDtos {

    private AuthorizationDtos() {
    }

    public record AuthorizeRequest(@NotBlank @Pattern(regexp = "\\d{12,19}", message = "must be 12-19 digits") String cardNumber,
                                   @NotNull @DecimalMin("0.01") BigDecimal amount,
                                   @NotBlank @Size(min = 3, max = 3) String currency,
                                   @NotBlank @Size(max = 50) String merchantId,
                                   @NotBlank @Size(min = 2, max = 2) String country) {
    }

    public record AuthorizeResponse(String txnId, Decision decision, String reasonCode, long latencyMs) {
    }

    public record TransactionView(String txnId, String maskedCardNumber, BigDecimal amount, String currency,
                                  String merchantId, String country, Decision decision, String reasonCode,
                                  TransactionStatus status, Integer riskScore, String requestedBy, String requestId,
                                  long latencyMs, Instant createdAt) {

        static TransactionView from(Transaction t) {
            return new TransactionView(t.getTxnId(), t.getMaskedCardNumber(), t.getAmount(), t.getCurrency(),
                    t.getMerchantId(), t.getCountry(), t.getDecision(), t.getReasonCode(), t.getStatus(),
                    t.getRiskScore(), t.getRequestedBy(), t.getRequestId(), t.getLatencyMs(), t.getCreatedAt());
        }
    }
}

package com.oist.cardauth.fraud;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public final class FraudDtos {

    private FraudDtos() {
    }

    public record FraudCheckRequest(String txnId,
                                    @NotBlank String cardNumber,
                                    @NotNull @DecimalMin("0.01") BigDecimal amount,
                                    String country) {
    }

    public record FraudCheckResponse(int riskScore, boolean flagged, List<String> reasons) {
    }
}

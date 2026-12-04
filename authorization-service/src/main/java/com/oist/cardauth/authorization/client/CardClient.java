package com.oist.cardauth.authorization.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;

@FeignClient(name = "card-validation-service")
public interface CardClient {

    @PostMapping("/cards/validate")
    ValidateResponse validate(@RequestBody ValidateRequest request);

    @PostMapping("/cards/release")
    ReleaseResponse release(@RequestBody ReleaseRequest request);

    record ValidateRequest(String txnId, String cardNumber, BigDecimal amount) {
    }

    record ValidateResponse(boolean valid, String reasonCode, BigDecimal availableLimit) {
    }

    record ReleaseRequest(String txnId) {
    }

    record ReleaseResponse(String txnId, boolean released, String message, BigDecimal releasedAmount) {
    }
}

package com.oist.cardauth.authorization.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;
import java.util.List;

@FeignClient(name = "fraud-service")
public interface FraudClient {

    @PostMapping("/fraud/check")
    FraudCheckResponse check(@RequestBody FraudCheckRequest request);

    record FraudCheckRequest(String txnId, String cardNumber, BigDecimal amount, String country) {
    }

    record FraudCheckResponse(int riskScore, boolean flagged, List<String> reasons) {
    }
}

package com.oist.cardauth.authorization.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "notification-service")
public interface NotificationClient {

    @PostMapping("/notify")
    void notify(@RequestBody NotifyRequest request);

    record NotifyRequest(String txnId, String type, String message) {
    }
}

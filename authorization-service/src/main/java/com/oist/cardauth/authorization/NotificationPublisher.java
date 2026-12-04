package com.oist.cardauth.authorization;

import com.oist.cardauth.authorization.client.NotificationClient;
import com.oist.cardauth.common.StageTimer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private final NotificationClient notificationClient;

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    public void publish(String txnId, Decision decision, String reasonCode, String message) {
        try {
            StageTimer.run("notify", () -> notificationClient.notify(
                    new NotificationClient.NotifyRequest(txnId, "AUTH_" + decision.name(), message)));
        } catch (RuntimeException ex) {
            log.warn("Notification failed for txnId={} reason={}: {}", txnId, reasonCode, ex.getMessage());
        }
    }
}

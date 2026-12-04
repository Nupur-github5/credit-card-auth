package com.oist.cardauth.notification;

import com.oist.cardauth.common.RequestIds;
import com.oist.cardauth.common.StageTimer;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@Slf4j
@RestController
@RequestMapping("/notify")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationRepository repository;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationDtos.NotifyResponse notify(@Valid @RequestBody NotificationDtos.NotifyRequest request) {
        Notification saved = StageTimer.time("notification-save", () -> repository.save(Notification.builder()
                .txnId(request.txnId())
                .type(request.type())
                .message(request.message())
                .requestId(MDC.get(RequestIds.MDC_KEY))
                .createdAt(Instant.now())
                .build()));
        log.info("NOTIFICATION txnId={} type={} message=\"{}\"", saved.getTxnId(), saved.getType(), saved.getMessage());
        return new NotificationDtos.NotifyResponse(saved.getId(), saved.getTxnId(), saved.getType(), saved.getCreatedAt());
    }
}

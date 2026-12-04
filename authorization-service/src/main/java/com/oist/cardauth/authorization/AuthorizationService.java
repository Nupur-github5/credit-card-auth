package com.oist.cardauth.authorization;

import com.oist.cardauth.authorization.client.CardClient;
import com.oist.cardauth.authorization.client.FraudClient;
import com.oist.cardauth.common.ApiException;
import com.oist.cardauth.common.RequestIds;
import com.oist.cardauth.common.StageTimer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthorizationService {

    private final CardClient cardClient;
    private final FraudClient fraudClient;
    private final TransactionRepository repository;
    private final NotificationPublisher notificationPublisher;

    public AuthorizationDtos.AuthorizeResponse authorize(AuthorizationDtos.AuthorizeRequest request, String requestedBy) {
        long start = System.nanoTime();
        String txnId = "TXN-" + UUID.randomUUID();
        Transaction txn = Transaction.builder()
                .txnId(txnId)
                .maskedCardNumber(mask(request.cardNumber()))
                .amount(request.amount())
                .currency(request.currency().toUpperCase(Locale.ROOT))
                .merchantId(request.merchantId())
                .country(request.country().toUpperCase(Locale.ROOT))
                .requestedBy(requestedBy)
                .requestId(MDC.get(RequestIds.MDC_KEY))
                .createdAt(Instant.now())
                .build();
        log.info("Authorization started txnId={} card={} amount={} {} merchant={} country={}",
                txnId, txn.getMaskedCardNumber(), txn.getAmount(), txn.getCurrency(), txn.getMerchantId(), txn.getCountry());

        CardClient.ValidateResponse validation;
        try {
            validation = StageTimer.time("card-validate", () -> cardClient.validate(
                    new CardClient.ValidateRequest(txnId, request.cardNumber(), request.amount())));
        } catch (RuntimeException ex) {
            log.error("Card validation call failed txnId={}: {}", txnId, ex.getMessage());
            return finish(txn, Decision.DECLINED, "CARD_SERVICE_ERROR", compensate(txnId), start);
        }
        if (!validation.valid()) {
            return finish(txn, Decision.DECLINED, validation.reasonCode(), TransactionStatus.DECLINED, start);
        }

        FraudClient.FraudCheckResponse fraud;
        try {
            fraud = StageTimer.time("fraud-check", () -> fraudClient.check(
                    new FraudClient.FraudCheckRequest(txnId, request.cardNumber(), request.amount(), txn.getCountry())));
        } catch (RuntimeException ex) {
            log.error("Fraud check call failed txnId={}: {}", txnId, ex.getMessage());
            return finish(txn, Decision.DECLINED, "FRAUD_SERVICE_ERROR", compensate(txnId), start);
        }
        txn.setRiskScore(fraud.riskScore());
        if (fraud.flagged()) {
            log.warn("Transaction flagged txnId={} score={} reasons={}", txnId, fraud.riskScore(), fraud.reasons());
            return finish(txn, Decision.DECLINED, "FRAUD_SUSPECTED", compensate(txnId), start);
        }
        return finish(txn, Decision.APPROVED, "APPROVED", TransactionStatus.AUTHORIZED, start);
    }

    public AuthorizationDtos.TransactionView get(String txnId) {
        return repository.findByTxnId(txnId)
                .map(AuthorizationDtos.TransactionView::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TXN_NOT_FOUND", "Transaction not found"));
    }

    private TransactionStatus compensate(String txnId) {
        try {
            CardClient.ReleaseResponse released = StageTimer.time("saga-release",
                    () -> cardClient.release(new CardClient.ReleaseRequest(txnId)));
            log.info("Saga compensation done txnId={} released={} message={}", txnId, released.released(), released.message());
            return TransactionStatus.ROLLED_BACK;
        } catch (RuntimeException ex) {
            log.error("Saga compensation FAILED txnId={}: {}", txnId, ex.getMessage());
            return TransactionStatus.ROLLBACK_FAILED;
        }
    }

    private AuthorizationDtos.AuthorizeResponse finish(Transaction txn, Decision decision, String reasonCode,
                                                       TransactionStatus status, long start) {
        txn.setDecision(decision);
        txn.setReasonCode(reasonCode);
        txn.setStatus(status);
        txn.setLatencyMs((System.nanoTime() - start) / 1_000_000);
        try {
            StageTimer.run("txn-save", () -> repository.save(txn));
        } catch (RuntimeException ex) {
            log.error("Saving transaction failed txnId={}: {}", txn.getTxnId(), ex.getMessage());
            if (status == TransactionStatus.AUTHORIZED) {
                compensate(txn.getTxnId());
            }
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "PERSISTENCE_ERROR", "Could not save transaction");
        }
        long latencyMs = (System.nanoTime() - start) / 1_000_000;
        log.info("Authorization finished txnId={} decision={} reason={} status={} latency={}ms",
                txn.getTxnId(), decision, reasonCode, status, latencyMs);
        notificationPublisher.publish(txn.getTxnId(), decision, reasonCode,
                String.format("Transaction %s for %s %s at merchant %s was %s (%s)",
                        txn.getTxnId(), txn.getAmount().toPlainString(), txn.getCurrency(), txn.getMerchantId(),
                        decision, reasonCode));
        return new AuthorizationDtos.AuthorizeResponse(txn.getTxnId(), decision, reasonCode, latencyMs);
    }

    private static String mask(String cardNumber) {
        return "************" + cardNumber.substring(cardNumber.length() - 4);
    }
}

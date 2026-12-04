package com.oist.cardauth.fraud;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class FraudService {

    private static final long WINDOW_MS = 60_000;

    private final BigDecimal highAmountThreshold;
    private final int velocityMaxPerMinute;
    private final int flagThreshold;
    private final String homeCountry;
    private final ZoneId zone;
    private final Map<String, Deque<Long>> recentByCard = new ConcurrentHashMap<>();

    public FraudService(@Value("${fraud.high-amount-threshold}") BigDecimal highAmountThreshold,
                        @Value("${fraud.velocity-max-per-minute}") int velocityMaxPerMinute,
                        @Value("${fraud.flag-threshold}") int flagThreshold,
                        @Value("${fraud.home-country}") String homeCountry,
                        @Value("${fraud.timezone}") String timezone) {
        this.highAmountThreshold = highAmountThreshold;
        this.velocityMaxPerMinute = velocityMaxPerMinute;
        this.flagThreshold = flagThreshold;
        this.homeCountry = homeCountry;
        this.zone = ZoneId.of(timezone);
    }

    public FraudDtos.FraudCheckResponse check(FraudDtos.FraudCheckRequest request) {
        int score = 0;
        List<String> reasons = new ArrayList<>();

        if (request.amount().compareTo(highAmountThreshold) > 0) {
            score += 40;
            reasons.add("HIGH_AMOUNT");
        }
        int countInWindow = recordAndCount(request.cardNumber());
        if (countInWindow > velocityMaxPerMinute) {
            score += 40;
            reasons.add("HIGH_VELOCITY");
        }
        int hour = ZonedDateTime.now(zone).getHour();
        if (hour < 5) {
            score += 20;
            reasons.add("ODD_HOURS");
        }
        String country = request.country() == null ? "" : request.country().trim();
        if (!homeCountry.equalsIgnoreCase(country)) {
            score += 30;
            reasons.add("FOREIGN_COUNTRY");
        }
        score = Math.min(score, 100);
        boolean flagged = score >= flagThreshold;
        log.info("Fraud check txnId={} score={} flagged={} reasons={} txnsLastMinute={}",
                request.txnId(), score, flagged, reasons, countInWindow);
        return new FraudDtos.FraudCheckResponse(score, flagged, reasons);
    }

    private int recordAndCount(String cardNumber) {
        long now = System.currentTimeMillis();
        Deque<Long> deque = recentByCard.computeIfAbsent(cardNumber, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && now - deque.peekFirst() > WINDOW_MS) {
                deque.pollFirst();
            }
            deque.addLast(now);
            return deque.size();
        }
    }
}

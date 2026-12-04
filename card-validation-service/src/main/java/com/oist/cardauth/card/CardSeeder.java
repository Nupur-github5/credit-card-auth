package com.oist.cardauth.card;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CardSeeder implements CommandLineRunner {

    private final CardRepository cardRepository;

    @Override
    @Transactional
    public void run(String... args) {
        List<Card> toSave = new ArrayList<>();
        for (int i = 1; i <= 50; i++) {
            String number = String.format("4111%012d", i);
            if (cardRepository.findByCardNumber(number).isPresent()) {
                continue;
            }
            toSave.add(build(number, i));
        }
        if (!toSave.isEmpty()) {
            cardRepository.saveAll(toSave);
            log.info("Seeded {} test cards", toSave.size());
        }
    }

    private Card build(String number, int index) {
        int lastDigit = index % 10;
        CardStatus status = CardStatus.ACTIVE;
        LocalDate expiry = LocalDate.now().plusYears(3).withDayOfMonth(1);
        long limit;
        switch (lastDigit) {
            case 1, 2, 3, 4, 5 -> limit = 100_000;
            case 6 -> {
                limit = 100_000;
                status = CardStatus.BLOCKED;
            }
            case 7 -> {
                limit = 100_000;
                expiry = LocalDate.now().minusMonths(2).withDayOfMonth(1);
            }
            case 8 -> limit = 1_000;
            case 9 -> limit = 500_000;
            default -> limit = 200_000;
        }
        return Card.builder()
                .cardNumber(number)
                .holderName("Test Holder " + index)
                .status(status)
                .expiryDate(expiry)
                .creditLimit(BigDecimal.valueOf(limit))
                .heldAmount(BigDecimal.ZERO)
                .build();
    }
}

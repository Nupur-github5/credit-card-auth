package com.oist.cardauth.card;

import com.oist.cardauth.common.ApiException;
import com.oist.cardauth.common.StageTimer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CardService {

    private final CardRepository cardRepository;
    private final CardHoldRepository holdRepository;

    @Transactional
    public CardDtos.ValidateResponse validateAndHold(CardDtos.ValidateRequest request) {
        Optional<CardHold> existing = holdRepository.findByTxnId(request.txnId());
        if (existing.isPresent()) {
            Card card = cardRepository.findByCardNumber(existing.get().getCardNumber()).orElseThrow();
            log.info("Hold already exists for txnId={}, returning idempotent result", request.txnId());
            return new CardDtos.ValidateResponse(true, "APPROVED", card.availableLimit());
        }
        Optional<Card> found = StageTimer.time("card-lock", () -> cardRepository.findByCardNumberForUpdate(request.cardNumber()));
        if (found.isEmpty()) {
            return decline(request, "CARD_NOT_FOUND", BigDecimal.ZERO);
        }
        Card card = found.get();
        if (card.getStatus() == CardStatus.BLOCKED) {
            return decline(request, "CARD_BLOCKED", card.availableLimit());
        }
        if (card.getExpiryDate().isBefore(LocalDate.now())) {
            return decline(request, "CARD_EXPIRED", card.availableLimit());
        }
        if (card.availableLimit().compareTo(request.amount()) < 0) {
            return decline(request, "INSUFFICIENT_LIMIT", card.availableLimit());
        }
        StageTimer.run("hold-place", () -> {
            card.setHeldAmount(card.getHeldAmount().add(request.amount()));
            cardRepository.save(card);
            holdRepository.save(CardHold.builder()
                    .txnId(request.txnId())
                    .cardNumber(card.getCardNumber())
                    .amount(request.amount())
                    .createdAt(Instant.now())
                    .build());
        });
        log.info("Hold placed txnId={} card={} amount={} available={}",
                request.txnId(), mask(card.getCardNumber()), request.amount(), card.availableLimit());
        return new CardDtos.ValidateResponse(true, "APPROVED", card.availableLimit());
    }

    @Transactional
    public CardDtos.ReleaseResponse release(String txnId) {
        Optional<CardHold> found = holdRepository.findByTxnId(txnId);
        if (found.isEmpty()) {
            log.info("No hold to release for txnId={}", txnId);
            return new CardDtos.ReleaseResponse(txnId, false, "NO_HOLD_FOUND", BigDecimal.ZERO);
        }
        CardHold hold = found.get();
        StageTimer.run("hold-release", () -> {
            Card card = cardRepository.findByCardNumberForUpdate(hold.getCardNumber()).orElseThrow();
            BigDecimal newHeld = card.getHeldAmount().subtract(hold.getAmount());
            card.setHeldAmount(newHeld.signum() < 0 ? BigDecimal.ZERO : newHeld);
            cardRepository.save(card);
            holdRepository.delete(hold);
        });
        log.info("Hold released txnId={} amount={}", txnId, hold.getAmount());
        return new CardDtos.ReleaseResponse(txnId, true, "HOLD_RELEASED", hold.getAmount());
    }

    @Transactional(readOnly = true)
    public CardDtos.CardResponse get(String cardNumber) {
        return cardRepository.findByCardNumber(cardNumber)
                .map(CardDtos.CardResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CARD_NOT_FOUND", "Card not found"));
    }

    private CardDtos.ValidateResponse decline(CardDtos.ValidateRequest request, String reason, BigDecimal available) {
        log.info("Validation declined txnId={} card={} reason={}", request.txnId(), mask(request.cardNumber()), reason);
        return new CardDtos.ValidateResponse(false, reason, available);
    }

    static String mask(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 4) {
            return "****";
        }
        return "************" + cardNumber.substring(cardNumber.length() - 4);
    }
}

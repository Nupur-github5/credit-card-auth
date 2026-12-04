package com.oist.cardauth.card;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class CardDtos {

    private CardDtos() {
    }

    public record ValidateRequest(@NotBlank String txnId,
                                  @NotBlank String cardNumber,
                                  @NotNull @DecimalMin("0.01") BigDecimal amount) {
    }

    public record ValidateResponse(boolean valid, String reasonCode, BigDecimal availableLimit) {
    }

    public record ReleaseRequest(@NotBlank String txnId) {
    }

    public record ReleaseResponse(String txnId, boolean released, String message, BigDecimal releasedAmount) {
    }

    public record CardResponse(String cardNumber, String holderName, CardStatus status, LocalDate expiryDate,
                               BigDecimal creditLimit, BigDecimal heldAmount, BigDecimal availableLimit) {

        static CardResponse from(Card card) {
            return new CardResponse(card.getCardNumber(), card.getHolderName(), card.getStatus(), card.getExpiryDate(),
                    card.getCreditLimit(), card.getHeldAmount(), card.availableLimit());
        }
    }
}

package com.oist.cardauth.card;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @PostMapping("/validate")
    public CardDtos.ValidateResponse validate(@Valid @RequestBody CardDtos.ValidateRequest request) {
        return cardService.validateAndHold(request);
    }

    @PostMapping("/release")
    public CardDtos.ReleaseResponse release(@Valid @RequestBody CardDtos.ReleaseRequest request) {
        return cardService.release(request.txnId());
    }

    @GetMapping("/{cardNumber}")
    public CardDtos.CardResponse get(@PathVariable String cardNumber) {
        return cardService.get(cardNumber);
    }
}

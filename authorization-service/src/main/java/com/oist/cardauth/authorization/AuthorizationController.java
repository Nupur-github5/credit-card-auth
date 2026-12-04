package com.oist.cardauth.authorization;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/authorize")
@RequiredArgsConstructor
public class AuthorizationController {

    private final AuthorizationService authorizationService;

    @PostMapping
    public AuthorizationDtos.AuthorizeResponse authorize(@Valid @RequestBody AuthorizationDtos.AuthorizeRequest request,
                                                         @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return authorizationService.authorize(request, userId);
    }

    @GetMapping("/{txnId}")
    public AuthorizationDtos.TransactionView get(@PathVariable String txnId) {
        return authorizationService.get(txnId);
    }
}

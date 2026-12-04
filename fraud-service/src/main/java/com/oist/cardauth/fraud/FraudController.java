package com.oist.cardauth.fraud;

import com.oist.cardauth.common.StageTimer;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/fraud")
@RequiredArgsConstructor
public class FraudController {

    private final FraudService fraudService;

    @PostMapping("/check")
    public FraudDtos.FraudCheckResponse check(@Valid @RequestBody FraudDtos.FraudCheckRequest request) {
        return StageTimer.time("fraud-rules", () -> fraudService.check(request));
    }
}

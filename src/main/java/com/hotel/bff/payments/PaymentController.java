package com.hotel.bff.payments;

import com.hotel.bff.payments.dto.PaymentAcceptedDto;
import com.hotel.bff.payments.dto.PaymentRequestDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PaymentAcceptedDto> create(@AuthenticationPrincipal Jwt jwt,
                                                     @Valid @RequestBody PaymentRequestDto request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(paymentService.requestPayment(jwt, request));
    }
}

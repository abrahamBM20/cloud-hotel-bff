package com.hotel.bff.payments.dto;

import java.math.BigDecimal;

public record PaymentAcceptedDto(
        String paymentId,
        String reservationId,
        BigDecimal amount,
        String currency,
        String status,
        String message
) {
}

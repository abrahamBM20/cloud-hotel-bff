package com.hotel.bff.payments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PaymentRequestDto(
        @NotBlank String reservationId,
        @Pattern(regexp = "[A-Za-z]{3}") String currency
) {
}

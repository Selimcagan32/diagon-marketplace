package com.selimcagan.paymentsimulator;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChargeRequest(
        @NotBlank @Size(max = 100) String reference,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotNull @Pattern(regexp = "\\d{16}") String cardNumber) {

    public String cardLast4() {
        return cardNumber.substring(cardNumber.length() - 4);
    }
}

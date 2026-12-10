package com.selimcagan.diagon.payment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Ödeme isteği. Tutar istekten alınmaz, siparişin toplamından hesaplanır.
 *
 * @param cardNumber 16 haneli kart numarası; saklanmaz, sadece son 4 hanesi kaydedilir
 */
public record PaymentRequest(
        @NotNull @Pattern(regexp = "\\d{16}", message = "Kart numarası 16 haneli olmalı") String cardNumber) {

    public String cardLast4() {
        return cardNumber.substring(cardNumber.length() - 4);
    }

    @Override
    public String toString() {
        return "PaymentRequest[cardLast4=" + cardLast4() + "]";
    }
}

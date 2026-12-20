package ru.fastfood.purchasing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Строка поставки. Срок годности заполняется при проверке продукции.
 */
public record DeliveryLine(int lineNo, long productId, String productName,
                           BigDecimal quantity, String unit, LocalDate expiryDate) {

    public DeliveryLine withExpiryDate(LocalDate date) {
        return new DeliveryLine(lineNo, productId, productName, quantity, unit, date);
    }
}

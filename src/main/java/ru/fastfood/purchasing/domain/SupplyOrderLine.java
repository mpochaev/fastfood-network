package ru.fastfood.purchasing.domain;

import java.math.BigDecimal;

/**
 * Строка заказа поставщику. Название и единица копируются из справочника при добавлении.
 */
public record SupplyOrderLine(long productId, String productName, BigDecimal quantity, String unit) {
}

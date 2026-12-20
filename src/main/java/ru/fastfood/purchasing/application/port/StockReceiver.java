package ru.fastfood.purchasing.application.port;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Что Purchasing требует от склада при приёмке: оприходовать строку поставки.
 * Реализация обязана быть идемпотентной по sourceKey.
 */
public interface StockReceiver {

    void receive(String sourceKey, long productId, BigDecimal quantity, LocalDate expiryDate);
}

package ru.fastfood.analytics.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Строка модели чтения: выданный заказ. businessDate - дата выдачи в часовом поясе ресторана.
 */
public record CompletedOrderRow(long orderId, Instant completedAt, LocalDate businessDate, BigDecimal total) {
}

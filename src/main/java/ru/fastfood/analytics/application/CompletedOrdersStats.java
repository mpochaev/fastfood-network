package ru.fastfood.analytics.application;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Результат отчёта: количество и сумма выданных заказов за период (не выручка - оплата не моделируется).
 */
public record CompletedOrdersStats(LocalDate from, LocalDate to, long ordersCount, BigDecimal totalAmount) {
}

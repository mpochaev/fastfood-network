package ru.fastfood.analytics.application.port;

import ru.fastfood.analytics.application.CompletedOrderRow;
import ru.fastfood.analytics.application.CompletedOrdersStats;

import java.time.LocalDate;

/**
 * Модель чтения CompletedOrdersStats. Хранится в ClickHouse.
 * Сохранение идемпотентно: одна строка на заказ, повторная запись того же заказа не меняет итогов.
 */
public interface CompletedOrdersReadModel {

    void save(CompletedOrderRow row);

    CompletedOrdersStats stats(LocalDate from, LocalDate to);

    void clear();
}

package ru.fastfood.fakes;

import ru.fastfood.analytics.application.CompletedOrderRow;
import ru.fastfood.analytics.application.CompletedOrdersStats;
import ru.fastfood.analytics.application.port.CompletedOrdersReadModel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Модель чтения в памяти: как ReplacingMergeTree, хранит одну строку на заказ.
 * Флаг unavailable имитирует сбой ClickHouse.
 */
public class InMemoryCompletedOrdersReadModel implements CompletedOrdersReadModel {

    public final Map<Long, CompletedOrderRow> rows = new HashMap<>();
    public int writes;
    public boolean unavailable;

    @Override
    public void save(CompletedOrderRow row) {
        check();
        writes++;
        rows.put(row.orderId(), row);
    }

    @Override
    public CompletedOrdersStats stats(LocalDate from, LocalDate to) {
        check();
        long count = 0;
        BigDecimal sum = BigDecimal.ZERO;
        for (CompletedOrderRow row : rows.values()) {
            if (!row.businessDate().isBefore(from) && !row.businessDate().isAfter(to)) {
                count++;
                sum = sum.add(row.total());
            }
        }
        return new CompletedOrdersStats(from, to, count, sum);
    }

    @Override
    public void clear() {
        check();
        rows.clear();
    }

    private void check() {
        if (unavailable) {
            throw new IllegalStateException("ClickHouse недоступен");
        }
    }
}

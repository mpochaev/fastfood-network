package ru.fastfood.analytics.adapter.clickhouse;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;
import ru.fastfood.analytics.application.CompletedOrderRow;
import ru.fastfood.analytics.application.CompletedOrdersStats;
import ru.fastfood.analytics.application.port.CompletedOrdersReadModel;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Модель чтения в ClickHouse. Таблица ReplacingMergeTree с ключом order_id:
 * повторная вставка того же заказа даёт дубликат, который схлопывается, а запрос с FINAL
 * всегда видит одну строку на заказ. Так повторная обработка не приводит к повторному учёту.
 */
@Repository
public class ClickHouseCompletedOrdersReadModel implements CompletedOrdersReadModel {

    private static final String TABLE = "completed_orders";

    private final ClickHouseClient clickHouse;
    private volatile boolean schemaReady;

    public ClickHouseCompletedOrdersReadModel(ClickHouseClient clickHouse) {
        this.clickHouse = clickHouse;
    }

    @Override
    public void save(CompletedOrderRow row) {
        withSchema(() -> insert(row));
    }

    private Void insert(CompletedOrderRow row) {
        String json = "{\"order_id\":" + row.orderId()
                + ",\"completed_at\":\"" + row.completedAt() + "\""
                + ",\"business_date\":\"" + row.businessDate() + "\""
                + ",\"total\":" + row.total().toPlainString() + "}";
        clickHouse.insertJson(TABLE, json);
        return null;
    }

    @Override
    public CompletedOrdersStats stats(LocalDate from, LocalDate to) {
        String result = withSchema(() -> clickHouse.query(
                "SELECT count(), sum(total) FROM " + TABLE + " FINAL "
                        + "WHERE business_date BETWEEN {from:Date} AND {to:Date} "
                        + "FORMAT TabSeparated",
                Map.of("from", from.toString(), "to", to.toString())));
        String[] parts = result.trim().split("\t");
        return new CompletedOrdersStats(from, to,
                Long.parseLong(parts[0]), new BigDecimal(parts[1]));
    }

    @Override
    public void clear() {
        withSchema(() -> clickHouse.query("TRUNCATE TABLE " + TABLE, Map.of()));
    }

    /**
     * Структура таблицы создаётся при первом обращении (файл clickhouse/schema.sql).
     * После любой ошибки ClickHouse схема проверяется заново: так модель чтения
     * восстанавливается и после перезапуска ClickHouse с пустыми данными.
     */
    private <T> T withSchema(Supplier<T> action) {
        try {
            if (!schemaReady) {
                clickHouse.query(readSchema(), Map.of());
                schemaReady = true;
            }
            return action.get();
        } catch (AnalyticsUnavailableException e) {
            schemaReady = false;
            throw e;
        }
    }

    private static String readSchema() {
        try {
            return new ClassPathResource("clickhouse/schema.sql").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

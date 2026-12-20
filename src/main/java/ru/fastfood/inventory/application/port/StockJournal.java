package ru.fastfood.inventory.application.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Журнал складских операций (модель чтения "Остатки и журнал списаний").
 */
public interface StockJournal {

    void record(long productId, String operation, BigDecimal quantity, String details);

    List<Entry> findByProduct(long productId);

    List<Entry> findByOperation(String operation, int limit);

    record Entry(Instant createdAt, long productId, String productName, String operation,
                 BigDecimal quantity, String details) {
    }
}

package ru.fastfood.fakes;

import ru.fastfood.inventory.application.port.StockJournal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class InMemoryStockJournal implements StockJournal {

    public final List<Entry> entries = new ArrayList<>();

    @Override
    public void record(long productId, String operation, BigDecimal quantity, String details) {
        entries.add(new Entry(Instant.now(), productId, "", operation, quantity, details));
    }

    @Override
    public List<Entry> findByProduct(long productId) {
        return entries.stream().filter(e -> e.productId() == productId).toList();
    }

    @Override
    public List<Entry> findByOperation(String operation, int limit) {
        return entries.stream().filter(e -> e.operation().equals(operation)).limit(limit).toList();
    }
}

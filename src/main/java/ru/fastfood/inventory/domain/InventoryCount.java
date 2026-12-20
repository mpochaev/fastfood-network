package ru.fastfood.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

/**
 * Результат подсчёта (TakeInventory). Сам подсчёт запас не меняет.
 * Хранит версию запаса на момент подсчёта, чтобы не применить устаревшую корректировку.
 */
public class InventoryCount {

    private final long id;
    private final long productId;
    private final long stockVersion;
    private final Map<Integer, BigDecimal> counted;
    private final Instant createdAt;
    private boolean applied;

    public InventoryCount(long id, long productId, long stockVersion, Map<Integer, BigDecimal> counted,
                          Instant createdAt, boolean applied) {
        this.id = id;
        this.productId = productId;
        this.stockVersion = stockVersion;
        this.counted = new TreeMap<>(counted);
        this.createdAt = createdAt;
        this.applied = applied;
    }

    void markApplied() {
        applied = true;
    }

    public long getId() { return id; }
    public long getProductId() { return productId; }
    public long getStockVersion() { return stockVersion; }
    public Map<Integer, BigDecimal> getCounted() { return Map.copyOf(counted); }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isApplied() { return applied; }

    public BigDecimal totalCounted() {
        return counted.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

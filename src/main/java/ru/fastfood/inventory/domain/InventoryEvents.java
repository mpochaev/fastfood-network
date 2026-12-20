package ru.fastfood.inventory.domain;

import ru.fastfood.shared.DomainEvent;

import java.math.BigDecimal;

/**
 * События контекста Inventory (как на схеме Software Design).
 */
public final class InventoryEvents {

    private InventoryEvents() {
    }

    public record StockReceived(long productId, int batchNo, BigDecimal quantity, String sourceKey) implements DomainEvent {
    }

    public record StockConsumed(long productId, BigDecimal quantity, String batches) implements DomainEvent {
    }

    public record ProductsWrittenOff(long productId, BigDecimal quantity, String batches) implements DomainEvent {
    }

    public record InventoryTaken(long productId, long countId, long stockVersion) implements DomainEvent {
    }

    public record InventoryAdjusted(long productId, long countId, BigDecimal difference) implements DomainEvent {
    }

    public record CriticalStockLevelReached(long productId, BigDecimal available, BigDecimal criticalLevel) implements DomainEvent {
    }
}

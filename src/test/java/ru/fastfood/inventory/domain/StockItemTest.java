package ru.fastfood.inventory.domain;

import org.junit.jupiter.api.Test;
import ru.fastfood.inventory.domain.InventoryEvents.CriticalStockLevelReached;
import ru.fastfood.shared.DomainException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockItemTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private static BigDecimal kg(String value) {
        return new BigDecimal(value);
    }

    /** Фарш: партия 3 кг (срок раньше) и партия 4 кг (срок позже). */
    private StockItem mince() {
        StockItem item = new StockItem(1, "Говяжий фарш", "кг", kg("1"), 0, false, List.of());
        item.receive("A", kg("4"), TODAY.plusDays(5), TODAY);
        item.receive("B", kg("3"), TODAY.plusDays(2), TODAY);
        item.pullEvents();
        return item;
    }

    private BigDecimal batchQty(StockItem item, String sourceKey) {
        return item.getBatches().stream().filter(b -> b.getSourceKey().equals(sourceKey)).findFirst().orElseThrow().getQuantity();
    }

    @Test
    void consumeUsesFefo_example3and4kg() {
        StockItem item = mince();

        item.consume(kg("5"), TODAY);

        // партия с ближайшим сроком (3 кг) израсходована полностью, во второй осталось 2 кг
        assertThat(batchQty(item, "B")).isEqualByComparingTo("0");
        assertThat(batchQty(item, "A")).isEqualByComparingTo("2");
        assertThat(item.availableQuantity(TODAY)).isEqualByComparingTo("2");
    }

    @Test
    void consumeMoreThanAvailableIsRejectedWithoutPartialChange() {
        StockItem item = mince();
        long versionBefore = item.getVersion();

        assertThatThrownBy(() -> item.consume(kg("8"), TODAY))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Недостаточно");

        assertThat(batchQty(item, "A")).isEqualByComparingTo("4");
        assertThat(batchQty(item, "B")).isEqualByComparingTo("3");
        assertThat(item.getVersion()).isEqualTo(versionBefore);
    }

    @Test
    void consumeMustBePositive() {
        StockItem item = mince();
        assertThatThrownBy(() -> item.consume(kg("0"), TODAY)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> item.consume(kg("-1"), TODAY)).isInstanceOf(DomainException.class);
    }

    @Test
    void expiryDateIsInclusive() {
        StockItem item = new StockItem(1, "Сыр", "кг", kg("0"), 0, false, List.of());
        item.receive("A", kg("2"), TODAY, TODAY.minusDays(3));

        // в последний день срока партия ещё годна
        assertThat(item.availableQuantity(TODAY)).isEqualByComparingTo("2");
        // на следующий день - уже нет
        assertThat(item.availableQuantity(TODAY.plusDays(1))).isEqualByComparingTo("0");
    }

    @Test
    void expiredBatchesAreNotConsumed() {
        StockItem item = new StockItem(1, "Сыр", "кг", kg("0"), 0, false, List.of());
        item.receive("OLD", kg("5"), TODAY.minusDays(1), TODAY.minusDays(10));
        item.receive("NEW", kg("2"), TODAY.plusDays(10), TODAY);

        assertThatThrownBy(() -> item.consume(kg("3"), TODAY)).isInstanceOf(DomainException.class);
        item.consume(kg("2"), TODAY);
        assertThat(batchQty(item, "OLD")).isEqualByComparingTo("5");
    }

    @Test
    void writeOffRemovesOnlyExpired() {
        StockItem item = new StockItem(1, "Сыр", "кг", kg("0"), 0, false, List.of());
        item.receive("OLD", kg("1.5"), TODAY.minusDays(1), TODAY.minusDays(10));
        item.receive("NEW", kg("2"), TODAY, TODAY);

        BigDecimal written = item.writeOffExpired(TODAY);

        assertThat(written).isEqualByComparingTo("1.5");
        assertThat(batchQty(item, "OLD")).isEqualByComparingTo("0");
        assertThat(batchQty(item, "NEW")).isEqualByComparingTo("2");
        assertThat(item.writeOffExpired(TODAY)).isEqualByComparingTo("0");
    }

    @Test
    void repeatedReceiptOfSameDeliveryLineDoesNotDoubleStock() {
        StockItem item = new StockItem(1, "Фарш", "кг", kg("0"), 0, false, List.of());

        assertThat(item.receive("DLV-1-1", kg("10"), TODAY.plusDays(5), TODAY)).isTrue();
        assertThat(item.receive("DLV-1-1", kg("10"), TODAY.plusDays(5), TODAY)).isFalse();

        assertThat(item.totalQuantity()).isEqualByComparingTo("10");
        assertThat(item.getBatches()).hasSize(1);
    }

    @Test
    void criticalLevelEventOnlyWhenCrossingThreshold() {
        StockItem item = new StockItem(5, "Салат", "кг", kg("3"), 0, false, List.of());
        item.receive("A", kg("4"), TODAY.plusDays(4), TODAY);
        item.pullEvents();

        item.consume(kg("0.5"), TODAY); // 3.5 - ещё не ниже порога
        assertThat(item.pullEvents()).noneMatch(e -> e instanceof CriticalStockLevelReached);

        item.consume(kg("1"), TODAY); // 2.5 - перешли порог
        assertThat(item.pullEvents()).anyMatch(e -> e instanceof CriticalStockLevelReached);

        item.consume(kg("1"), TODAY); // 1.5 - уже ниже, повторного события нет
        assertThat(item.pullEvents()).noneMatch(e -> e instanceof CriticalStockLevelReached);
    }

    @Test
    void countDoesNotChangeStockAndAdjustmentApplies() {
        StockItem item = mince();
        InventoryCount count = item.takeInventory(1, Map.of(1, kg("3.5"), 2, kg("3")), Instant.now());

        assertThat(item.totalQuantity()).isEqualByComparingTo("7");
        assertThat(item.isActual(count)).isTrue();
        assertThat(item.differences(count).get(1)).isEqualByComparingTo("-0.5");
        assertThat(item.differences(count).get(2)).isEqualByComparingTo("0");

        item.adjust(count, TODAY);
        assertThat(item.totalQuantity()).isEqualByComparingTo("6.5");
        assertThat(count.isApplied()).isTrue();
    }

    @Test
    void staleAdjustmentAfterStockMovementIsRejected() {
        StockItem item = mince();
        InventoryCount count = item.takeInventory(1, Map.of(1, kg("4"), 2, kg("3")), Instant.now());

        item.consume(kg("1"), TODAY); // движение после подсчёта

        assertThat(item.isActual(count)).isFalse();
        assertThatThrownBy(() -> item.adjust(count, TODAY))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("нужен новый подсчёт");
        assertThat(item.totalQuantity()).isEqualByComparingTo("6");
    }

    @Test
    void countMustCoverAllNonEmptyBatches() {
        StockItem item = mince();
        assertThatThrownBy(() -> item.takeInventory(1, Map.of(1, kg("4")), Instant.now()))
                .isInstanceOf(DomainException.class);
    }
}

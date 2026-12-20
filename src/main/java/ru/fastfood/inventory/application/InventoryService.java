package ru.fastfood.inventory.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.fastfood.inventory.application.port.InventoryCountRepository;
import ru.fastfood.inventory.application.port.StockItemRepository;
import ru.fastfood.inventory.application.port.StockJournal;
import ru.fastfood.inventory.domain.InventoryCount;
import ru.fastfood.inventory.domain.InventoryEvents.CriticalStockLevelReached;
import ru.fastfood.inventory.domain.InventoryEvents.InventoryAdjusted;
import ru.fastfood.inventory.domain.InventoryEvents.InventoryTaken;
import ru.fastfood.inventory.domain.InventoryEvents.ProductsWrittenOff;
import ru.fastfood.inventory.domain.InventoryEvents.StockConsumed;
import ru.fastfood.inventory.domain.InventoryEvents.StockReceived;
import ru.fastfood.inventory.domain.StockItem;
import ru.fastfood.shared.DomainEvent;
import ru.fastfood.shared.DomainException;
import ru.fastfood.shared.RestaurantClock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Прикладной сервис контекста Inventory.
 */
@Service
@Transactional
public class InventoryService {

    public static final String OP_RECEIVED = "Оприходование";
    public static final String OP_CONSUMED = "Расход";
    public static final String OP_WRITTEN_OFF = "Списание просрочки";
    public static final String OP_COUNTED = "Подсчёт";
    public static final String OP_ADJUSTED = "Корректировка";
    public static final String OP_CRITICAL = "Критический запас";

    private final StockItemRepository items;
    private final InventoryCountRepository counts;
    private final StockJournal journal;
    private final RestaurantClock clock;

    public InventoryService(StockItemRepository items, InventoryCountRepository counts,
                            StockJournal journal, RestaurantClock clock) {
        this.items = items;
        this.counts = counts;
        this.journal = journal;
        this.clock = clock;
    }

    /**
     * ReceiveStock. Вызывается из Purchasing по правилу оприходования.
     *
     * @return false, если строка поставки уже оприходована
     */
    public boolean receiveStock(String sourceKey, long productId, BigDecimal quantity, LocalDate expiryDate) {
        StockItem item = load(productId);
        boolean received = item.receive(sourceKey, quantity, expiryDate, clock.today());
        if (received) {
            saveWithEvents(item);
        }
        return received;
    }

    public void consume(long productId, BigDecimal quantity) {
        StockItem item = load(productId);
        item.consume(quantity, clock.today());
        saveWithEvents(item);
    }

    /** Ежедневное списание просрочки по всем продуктам. */
    public int writeOffExpiredAll() {
        int changed = 0;
        LocalDate today = clock.today();
        for (StockItem snapshot : items.findAll()) {
            StockItem item = load(snapshot.getProductId());
            if (item.writeOffExpired(today).signum() > 0) {
                saveWithEvents(item);
                changed++;
            }
        }
        return changed;
    }

    public long takeInventory(long productId, Map<Integer, BigDecimal> counted) {
        StockItem item = load(productId);
        InventoryCount count = item.takeInventory(counts.nextId(), counted, clock.now());
        counts.save(count);
        // подсчёт не меняет запас, поэтому сохраняем только событие в журнал
        writeJournal(item);
        return count.getId();
    }

    public void adjustInventory(long countId) {
        InventoryCount count = counts.findById(countId)
                .orElseThrow(() -> new DomainException("Подсчёт не найден: " + countId));
        StockItem item = load(count.getProductId());
        item.adjust(count, clock.today());
        counts.save(count);
        saveWithEvents(item);
    }

    // ---------- чтение ----------

    @Transactional(readOnly = true)
    public List<StockItem> allItems() {
        return items.findAll();
    }

    @Transactional(readOnly = true)
    public StockItem item(long productId) {
        return load(productId);
    }

    /** Модель чтения "Продукты к пополнению". */
    @Transactional(readOnly = true)
    public List<StockItem> shortages() {
        LocalDate today = clock.today();
        return items.findAll().stream().filter(i -> i.isBelowCritical(today)).toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryCount> countsOf(long productId) {
        return counts.findByProduct(productId);
    }

    @Transactional(readOnly = true)
    public List<StockJournal.Entry> journalOf(long productId) {
        return journal.findByProduct(productId);
    }

    @Transactional(readOnly = true)
    public List<StockJournal.Entry> criticalEvents() {
        return journal.findByOperation(OP_CRITICAL, 20);
    }

    public LocalDate today() {
        return clock.today();
    }

    private StockItem load(long productId) {
        return items.findById(productId).orElseThrow(() -> new DomainException("Продукт на складе не найден: " + productId));
    }

    private void saveWithEvents(StockItem item) {
        items.save(item);
        writeJournal(item);
    }

    private void writeJournal(StockItem item) {
        for (DomainEvent event : item.pullEvents()) {
            switch (event) {
                case StockReceived e -> journal.record(e.productId(), OP_RECEIVED, e.quantity(),
                        "партия " + e.batchNo() + ", строка поставки " + e.sourceKey());
                case StockConsumed e -> journal.record(e.productId(), OP_CONSUMED, e.quantity(), e.batches());
                case ProductsWrittenOff e -> journal.record(e.productId(), OP_WRITTEN_OFF, e.quantity(), e.batches());
                case InventoryTaken e -> journal.record(e.productId(), OP_COUNTED, null,
                        "подсчёт №" + e.countId() + ", версия запаса " + e.stockVersion());
                case InventoryAdjusted e -> journal.record(e.productId(), OP_ADJUSTED, e.difference(),
                        "по подсчёту №" + e.countId());
                case CriticalStockLevelReached e -> journal.record(e.productId(), OP_CRITICAL, e.available(),
                        "порог " + e.criticalLevel().stripTrailingZeros().toPlainString() + " - нужно решение менеджера о закупке");
                default -> {
                }
            }
        }
    }
}

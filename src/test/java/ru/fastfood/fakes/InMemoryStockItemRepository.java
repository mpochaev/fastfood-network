package ru.fastfood.fakes;

import ru.fastfood.inventory.application.port.StockItemRepository;
import ru.fastfood.inventory.domain.StockBatch;
import ru.fastfood.inventory.domain.StockItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class InMemoryStockItemRepository implements StockItemRepository {

    private final Map<Long, StockItem> data = new TreeMap<>();

    public void add(long productId, String name, BigDecimal criticalLevel) {
        data.put(productId, new StockItem(productId, name, "кг", criticalLevel, 0, false, List.of()));
    }

    @Override
    public Optional<StockItem> findById(long productId) {
        return Optional.ofNullable(data.get(productId)).map(InMemoryStockItemRepository::copy);
    }

    @Override
    public List<StockItem> findAll() {
        return data.values().stream().map(InMemoryStockItemRepository::copy).toList();
    }

    @Override
    public void save(StockItem item) {
        data.put(item.getProductId(), copy(item));
    }

    private static StockItem copy(StockItem s) {
        List<StockBatch> batches = s.getBatches().stream()
                .map(b -> new StockBatch(b.getBatchNo(), b.getSourceKey(), b.getInitialQuantity(), b.getQuantity(),
                        b.getExpiryDate(), b.getReceivedDate()))
                .toList();
        return new StockItem(s.getProductId(), s.getProductName(), s.getUnit(), s.getCriticalLevel(), s.getVersion(),
                s.isBelowCriticalFlag(), batches);
    }
}

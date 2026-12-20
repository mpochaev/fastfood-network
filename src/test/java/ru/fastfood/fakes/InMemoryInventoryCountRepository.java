package ru.fastfood.fakes;

import ru.fastfood.inventory.application.port.InventoryCountRepository;
import ru.fastfood.inventory.domain.InventoryCount;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class InMemoryInventoryCountRepository implements InventoryCountRepository {

    private final Map<Long, InventoryCount> data = new TreeMap<>();
    private long seq;

    @Override
    public long nextId() {
        return ++seq;
    }

    @Override
    public Optional<InventoryCount> findById(long id) {
        return Optional.ofNullable(data.get(id)).map(InMemoryInventoryCountRepository::copy);
    }

    @Override
    public List<InventoryCount> findByProduct(long productId) {
        return data.values().stream().filter(c -> c.getProductId() == productId).map(InMemoryInventoryCountRepository::copy).toList();
    }

    @Override
    public void save(InventoryCount count) {
        data.put(count.getId(), copy(count));
    }

    private static InventoryCount copy(InventoryCount c) {
        return new InventoryCount(c.getId(), c.getProductId(), c.getStockVersion(), c.getCounted(), c.getCreatedAt(), c.isApplied());
    }
}

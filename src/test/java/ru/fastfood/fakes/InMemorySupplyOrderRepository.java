package ru.fastfood.fakes;

import ru.fastfood.purchasing.application.port.SupplyOrderRepository;
import ru.fastfood.purchasing.domain.SupplyOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Хранилище в памяти. Хранит копии, чтобы несохранённые изменения не "протекали" (как откат транзакции).
 */
public class InMemorySupplyOrderRepository implements SupplyOrderRepository {

    private final Map<Long, SupplyOrder> data = new TreeMap<>();
    private long seq;

    @Override
    public long nextId() {
        return ++seq;
    }

    @Override
    public Optional<SupplyOrder> findById(long id) {
        return Optional.ofNullable(data.get(id)).map(InMemorySupplyOrderRepository::copy);
    }

    @Override
    public List<SupplyOrder> findAll() {
        return new ArrayList<>(data.values().stream().map(InMemorySupplyOrderRepository::copy).toList());
    }

    @Override
    public void save(SupplyOrder order) {
        data.put(order.getId(), copy(order));
    }

    private static SupplyOrder copy(SupplyOrder o) {
        return SupplyOrder.restore(o.getId(), o.getSupplierId(), o.getSupplierName(), o.getCreatedAt(), o.getStatus(), o.getLines());
    }
}

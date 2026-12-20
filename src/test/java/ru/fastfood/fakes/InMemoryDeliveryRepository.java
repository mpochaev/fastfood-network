package ru.fastfood.fakes;

import ru.fastfood.purchasing.application.port.DeliveryRepository;
import ru.fastfood.purchasing.domain.Delivery;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class InMemoryDeliveryRepository implements DeliveryRepository {

    private final Map<Long, Delivery> data = new TreeMap<>();
    private long seq;

    @Override
    public long nextId() {
        return ++seq;
    }

    @Override
    public Optional<Delivery> findById(long id) {
        return Optional.ofNullable(data.get(id)).map(InMemoryDeliveryRepository::copy);
    }

    @Override
    public Optional<Delivery> findBySupplyOrderId(long supplyOrderId) {
        return data.values().stream().filter(d -> d.getSupplyOrderId() == supplyOrderId).findFirst().map(InMemoryDeliveryRepository::copy);
    }

    @Override
    public List<Delivery> findAll() {
        return data.values().stream().map(InMemoryDeliveryRepository::copy).toList();
    }

    @Override
    public void save(Delivery delivery) {
        data.put(delivery.getId(), copy(delivery));
    }

    private static Delivery copy(Delivery d) {
        return Delivery.restore(d.getId(), d.getSupplyOrderId(), d.getStatus(), d.getLines(), d.getCheckPassed(), d.getCheckComment());
    }
}

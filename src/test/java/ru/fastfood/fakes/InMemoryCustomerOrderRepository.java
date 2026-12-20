package ru.fastfood.fakes;

import ru.fastfood.orders.application.port.CustomerOrderRepository;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.OrderItem;
import ru.fastfood.orders.domain.OrderStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class InMemoryCustomerOrderRepository implements CustomerOrderRepository {

    private final Map<Long, CustomerOrder> data = new TreeMap<>();
    private long seq;

    @Override
    public long nextId() {
        return ++seq;
    }

    @Override
    public Optional<CustomerOrder> findById(long id) {
        return Optional.ofNullable(data.get(id)).map(InMemoryCustomerOrderRepository::copy);
    }

    @Override
    public List<CustomerOrder> findByStatuses(List<OrderStatus> statuses) {
        return data.values().stream().filter(o -> statuses.contains(o.getStatus())).map(InMemoryCustomerOrderRepository::copy).toList();
    }

    @Override
    public List<CustomerOrder> findLast(int limit) {
        return data.values().stream().map(InMemoryCustomerOrderRepository::copy).limit(limit).toList();
    }

    @Override
    public void save(CustomerOrder order) {
        data.put(order.getId(), copy(order));
    }

    private static CustomerOrder copy(CustomerOrder o) {
        List<OrderItem> items = o.getItems().stream()
                .map(i -> new OrderItem(i.getLineNo(), i.getDishId(), i.getDishName(), i.getPrice(), i.getQuantity(), i.isPrepared()))
                .toList();
        return CustomerOrder.restore(o.getId(), o.getCreatedAt(), o.getStatus(), items, o.getCompletedAt());
    }
}

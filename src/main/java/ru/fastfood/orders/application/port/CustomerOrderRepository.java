package ru.fastfood.orders.application.port;

import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.OrderStatus;

import java.util.List;
import java.util.Optional;

public interface CustomerOrderRepository {

    long nextId();

    /** Загрузка для изменения (строка блокируется до конца транзакции). */
    Optional<CustomerOrder> findById(long id);

    List<CustomerOrder> findByStatuses(List<OrderStatus> statuses);

    List<CustomerOrder> findLast(int limit);

    void save(CustomerOrder order);
}

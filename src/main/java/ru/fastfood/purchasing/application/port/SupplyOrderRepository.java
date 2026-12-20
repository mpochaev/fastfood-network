package ru.fastfood.purchasing.application.port;

import ru.fastfood.purchasing.domain.SupplyOrder;

import java.util.List;
import java.util.Optional;

public interface SupplyOrderRepository {

    long nextId();

    /** Загрузка для изменения (строка блокируется до конца транзакции). */
    Optional<SupplyOrder> findById(long id);

    List<SupplyOrder> findAll();

    void save(SupplyOrder order);
}

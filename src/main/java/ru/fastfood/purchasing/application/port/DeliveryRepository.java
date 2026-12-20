package ru.fastfood.purchasing.application.port;

import ru.fastfood.purchasing.domain.Delivery;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository {

    long nextId();

    /** Загрузка для изменения (строка блокируется до конца транзакции). */
    Optional<Delivery> findById(long id);

    Optional<Delivery> findBySupplyOrderId(long supplyOrderId);

    List<Delivery> findAll();

    void save(Delivery delivery);
}

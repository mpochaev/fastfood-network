package ru.fastfood.inventory.application.port;

import ru.fastfood.inventory.domain.StockItem;

import java.util.List;
import java.util.Optional;

public interface StockItemRepository {

    /** Загрузка для изменения (строка блокируется до конца транзакции). */
    Optional<StockItem> findById(long productId);

    List<StockItem> findAll();

    void save(StockItem item);
}

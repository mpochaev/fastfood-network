package ru.fastfood.inventory.application.port;

import ru.fastfood.inventory.domain.InventoryCount;

import java.util.List;
import java.util.Optional;

public interface InventoryCountRepository {

    long nextId();

    Optional<InventoryCount> findById(long id);

    List<InventoryCount> findByProduct(long productId);

    void save(InventoryCount count);
}

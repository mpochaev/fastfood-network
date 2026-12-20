package ru.fastfood.purchasing.adapter.integration;

import org.springframework.stereotype.Component;
import ru.fastfood.inventory.application.InventoryService;
import ru.fastfood.purchasing.application.port.StockReceiver;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Связь Purchasing -> Inventory: ProductsAccepted -> правило оприходования -> ReceiveStock.
 * Обычный вызов прикладного сервиса Inventory внутри той же транзакции (оба контекста в одном приложении и одной БД).
 */
@Component
public class InventoryStockReceiver implements StockReceiver {

    private final InventoryService inventory;

    public InventoryStockReceiver(InventoryService inventory) {
        this.inventory = inventory;
    }

    @Override
    public void receive(String sourceKey, long productId, BigDecimal quantity,
                        LocalDate expiryDate) {
        inventory.receiveStock(sourceKey, productId, quantity, expiryDate);
    }
}

package ru.fastfood.orders.application.port;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Данные контекста Menu, нужные заказу. Сам контекст Menu не реализуется - используется демонстрационное меню.
 */
public interface MenuCatalog {

    List<MenuDish> availableDishes();

    Optional<MenuDish> findDish(long dishId);

    record MenuDish(long id, String name, BigDecimal price, boolean available) {
    }
}

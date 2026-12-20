package ru.fastfood.fakes;

import ru.fastfood.orders.application.port.MenuCatalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public class FakeMenuCatalog implements MenuCatalog {

    private final List<MenuDish> dishes = List.of(
            new MenuDish(1, "Бургер", new BigDecimal("290.00"), true),
            new MenuDish(2, "Картофель фри", new BigDecimal("140.00"), true),
            new MenuDish(3, "Пирожок", new BigDecimal("90.00"), false));

    @Override
    public List<MenuDish> availableDishes() {
        return dishes.stream().filter(MenuDish::available).toList();
    }

    @Override
    public Optional<MenuDish> findDish(long dishId) {
        return dishes.stream().filter(d -> d.id() == dishId).findFirst();
    }
}

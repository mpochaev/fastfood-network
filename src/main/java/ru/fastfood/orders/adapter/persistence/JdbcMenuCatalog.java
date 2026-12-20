package ru.fastfood.orders.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.fastfood.orders.application.port.MenuCatalog;

import java.util.List;
import java.util.Optional;

/**
 * Имитатор контекста Menu: демонстрационное меню из таблицы menu_dishes.
 */
@Repository
public class JdbcMenuCatalog implements MenuCatalog {

    private static final RowMapper<MenuDish> MAPPER = (rs, i) -> new MenuDish(rs.getLong("id"), rs.getString("name"),
            rs.getBigDecimal("price"), rs.getBoolean("available"));

    private final JdbcTemplate jdbc;

    public JdbcMenuCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<MenuDish> availableDishes() {
        return jdbc.query("select * from menu_dishes where available order by id", MAPPER);
    }

    @Override
    public Optional<MenuDish> findDish(long dishId) {
        return jdbc.query("select * from menu_dishes where id = ?", MAPPER, dishId).stream().findFirst();
    }
}

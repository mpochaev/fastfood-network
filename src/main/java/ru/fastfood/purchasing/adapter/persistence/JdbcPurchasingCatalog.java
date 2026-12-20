package ru.fastfood.purchasing.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.fastfood.purchasing.application.port.PurchasingCatalog;

import java.util.List;
import java.util.Optional;

/**
 * Справочник поставщиков и продуктов из демонстрационных таблиц.
 */
@Repository
public class JdbcPurchasingCatalog implements PurchasingCatalog {

    private final JdbcTemplate jdbc;

    public JdbcPurchasingCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SupplierInfo> suppliers() {
        return jdbc.query("select * from suppliers order by id", (rs, i) -> new SupplierInfo(rs.getLong("id"), rs.getString("name")));
    }

    @Override
    public List<ProductInfo> products() {
        return jdbc.query("select * from products order by id",
                (rs, i) -> new ProductInfo(rs.getLong("id"), rs.getString("name"), rs.getString("unit")));
    }

    @Override
    public Optional<SupplierInfo> supplier(long id) {
        return suppliers().stream().filter(s -> s.id() == id).findFirst();
    }

    @Override
    public Optional<ProductInfo> product(long id) {
        return products().stream().filter(p -> p.id() == id).findFirst();
    }
}

package ru.fastfood.inventory.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.fastfood.inventory.application.port.InventoryCountRepository;
import ru.fastfood.inventory.domain.InventoryCount;
import ru.fastfood.shared.jdbc.Locks;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JdbcInventoryCountRepository implements InventoryCountRepository {

    private final JdbcTemplate jdbc;

    public JdbcInventoryCountRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long nextId() {
        return jdbc.queryForObject("select nextval('inventory_count_seq')", Long.class);
    }

    @Override
    public Optional<InventoryCount> findById(long id) {
        return jdbc.query("select * from inventory_counts where id = ?" + Locks.forUpdate(), (rs, i) -> map(rs), id)
                .stream().findFirst();
    }

    @Override
    public List<InventoryCount> findByProduct(long productId) {
        return jdbc.query("select * from inventory_counts where product_id = ? order by id desc", (rs, i) -> map(rs), productId);
    }

    @Override
    public void save(InventoryCount count) {
        int updated = jdbc.update("update inventory_counts set applied = ? where id = ?", count.isApplied(), count.getId());
        if (updated == 0) {
            jdbc.update("insert into inventory_counts (id, product_id, stock_version, applied, created_at) values (?, ?, ?, ?, ?)",
                    count.getId(), count.getProductId(), count.getStockVersion(), count.isApplied(), Locks.ts(count.getCreatedAt()));
            count.getCounted().forEach((batchNo, value) ->
                    jdbc.update("insert into inventory_count_lines (count_id, batch_no, counted) values (?, ?, ?)",
                            count.getId(), batchNo, value));
        }
    }

    private InventoryCount map(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        Map<Integer, BigDecimal> counted = new HashMap<>();
        jdbc.query("select * from inventory_count_lines where count_id = ?",
                r -> {
                    counted.put(r.getInt("batch_no"), r.getBigDecimal("counted"));
                }, id);
        return new InventoryCount(id, rs.getLong("product_id"), rs.getLong("stock_version"), counted,
                rs.getTimestamp("created_at").toInstant(), rs.getBoolean("applied"));
    }
}

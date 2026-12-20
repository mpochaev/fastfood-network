package ru.fastfood.inventory.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.fastfood.inventory.application.port.StockItemRepository;
import ru.fastfood.inventory.domain.StockBatch;
import ru.fastfood.inventory.domain.StockItem;
import ru.fastfood.shared.jdbc.Locks;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcStockItemRepository implements StockItemRepository {

    private static final String SELECT = "select s.*, p.name, p.unit from stock_items s join products p on p.id = s.product_id ";

    private final JdbcTemplate jdbc;

    public JdbcStockItemRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<StockItem> findById(long productId) {
        String lock = Locks.forUpdate().isEmpty() ? "" : " for update of s";
        return jdbc.query(SELECT + "where s.product_id = ?" + lock, (rs, i) -> map(rs), productId).stream().findFirst();
    }

    @Override
    public List<StockItem> findAll() {
        return jdbc.query(SELECT + "order by s.product_id", (rs, i) -> map(rs));
    }

    @Override
    public void save(StockItem item) {
        jdbc.update("update stock_items set version = ?, below_critical = ? where product_id = ?",
                item.getVersion(), item.isBelowCriticalFlag(), item.getProductId());
        for (StockBatch b : item.getBatches()) {
            jdbc.update("""
                    insert into stock_batches (product_id, batch_no, source_key, initial_quantity, quantity, expiry_date, received_date)
                    values (?, ?, ?, ?, ?, ?, ?)
                    on conflict (product_id, batch_no) do update set quantity = excluded.quantity
                    """, item.getProductId(), b.getBatchNo(), b.getSourceKey(), b.getInitialQuantity(), b.getQuantity(),
                    Date.valueOf(b.getExpiryDate()), Date.valueOf(b.getReceivedDate()));
        }
    }

    private StockItem map(ResultSet rs) throws SQLException {
        long productId = rs.getLong("product_id");
        List<StockBatch> batches = jdbc.query("select * from stock_batches where product_id = ? order by batch_no",
                (r, i) -> new StockBatch(r.getInt("batch_no"), r.getString("source_key"), r.getBigDecimal("initial_quantity"),
                        r.getBigDecimal("quantity"), r.getDate("expiry_date").toLocalDate(), r.getDate("received_date").toLocalDate()),
                productId);
        return new StockItem(productId, rs.getString("name"), rs.getString("unit"), rs.getBigDecimal("critical_level"),
                rs.getLong("version"), rs.getBoolean("below_critical"), batches);
    }
}

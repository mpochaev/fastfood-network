package ru.fastfood.inventory.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.fastfood.inventory.application.port.StockJournal;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class JdbcStockJournal implements StockJournal {

    private static final String SELECT = "select j.*, p.name from stock_journal j join products p on p.id = j.product_id ";
    private static final RowMapper<Entry> MAPPER = (rs, i) -> new Entry(rs.getTimestamp("created_at").toInstant(),
            rs.getLong("product_id"), rs.getString("name"), rs.getString("operation"),
            rs.getBigDecimal("quantity"), rs.getString("details"));

    private final JdbcTemplate jdbc;

    public JdbcStockJournal(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(long productId, String operation, BigDecimal quantity, String details) {
        jdbc.update("insert into stock_journal (product_id, operation, quantity, details) values (?, ?, ?, ?)",
                productId, operation, quantity, details);
    }

    @Override
    public List<Entry> findByProduct(long productId) {
        return jdbc.query(SELECT + "where j.product_id = ? order by j.id desc", MAPPER, productId);
    }

    @Override
    public List<Entry> findByOperation(String operation, int limit) {
        return jdbc.query(SELECT + "where j.operation = ? order by j.id desc limit ?", MAPPER, operation, limit);
    }
}

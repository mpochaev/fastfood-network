package ru.fastfood.orders.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.fastfood.orders.application.port.OrderHistory;

import java.util.List;

@Repository
public class JdbcOrderHistory implements OrderHistory {

    private final JdbcTemplate jdbc;

    public JdbcOrderHistory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(long orderId, String status, String description) {
        jdbc.update("insert into order_history (order_id, status, description) values (?, ?, ?)", orderId, status, description);
    }

    @Override
    public List<Entry> findByOrder(long orderId) {
        return jdbc.query("select * from order_history where order_id = ? order by id",
                (rs, i) -> new Entry(rs.getTimestamp("created_at").toInstant(), rs.getString("status"), rs.getString("description")),
                orderId);
    }
}

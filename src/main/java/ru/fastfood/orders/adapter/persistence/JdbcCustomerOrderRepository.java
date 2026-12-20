package ru.fastfood.orders.adapter.persistence;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.fastfood.orders.application.port.CustomerOrderRepository;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.OrderItem;
import ru.fastfood.orders.domain.OrderStatus;
import ru.fastfood.shared.jdbc.Locks;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcCustomerOrderRepository implements CustomerOrderRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCustomerOrderRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long nextId() {
        return jdbc.getJdbcTemplate().queryForObject("select nextval('customer_order_seq')", Long.class);
    }

    @Override
    public Optional<CustomerOrder> findById(long id) {
        return jdbc.query("select * from customer_orders where id = :id" + Locks.forUpdate(),
                new MapSqlParameterSource("id", id), (rs, i) -> map(rs)).stream().findFirst();
    }

    @Override
    public List<CustomerOrder> findByStatuses(List<OrderStatus> statuses) {
        List<String> names = statuses.stream().map(Enum::name).toList();
        return jdbc.query("select * from customer_orders where status in (:statuses) order by id",
                new MapSqlParameterSource("statuses", names), (rs, i) -> map(rs));
    }

    @Override
    public List<CustomerOrder> findLast(int limit) {
        return jdbc.query("select * from customer_orders order by id desc limit :limit",
                new MapSqlParameterSource("limit", limit), (rs, i) -> map(rs));
    }

    @Override
    public void save(CustomerOrder order) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("id", order.getId())
                .addValue("status", order.getStatus().name())
                .addValue("createdAt", Locks.ts(order.getCreatedAt()))
                .addValue("completedAt", Locks.ts(order.getCompletedAt()));
        jdbc.update("""
                insert into customer_orders (id, status, created_at, completed_at) values (:id, :status, :createdAt, :completedAt)
                on conflict (id) do update set status = excluded.status, completed_at = excluded.completed_at
                """, p);
        jdbc.update("delete from customer_order_items where order_id = :id", p);
        for (OrderItem item : order.getItems()) {
            jdbc.update("""
                    insert into customer_order_items (order_id, line_no, dish_id, dish_name, price, quantity, prepared)
                    values (:orderId, :lineNo, :dishId, :dishName, :price, :quantity, :prepared)
                    """, new MapSqlParameterSource()
                    .addValue("orderId", order.getId())
                    .addValue("lineNo", item.getLineNo())
                    .addValue("dishId", item.getDishId())
                    .addValue("dishName", item.getDishName())
                    .addValue("price", item.getPrice())
                    .addValue("quantity", item.getQuantity())
                    .addValue("prepared", item.isPrepared()));
        }
    }

    private CustomerOrder map(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        List<OrderItem> items = jdbc.query("select * from customer_order_items where order_id = :id order by line_no",
                new MapSqlParameterSource("id", id),
                (r, i) -> new OrderItem(r.getInt("line_no"), r.getLong("dish_id"), r.getString("dish_name"),
                        r.getBigDecimal("price"), r.getInt("quantity"), r.getBoolean("prepared")));
        return CustomerOrder.restore(id, rs.getTimestamp("created_at").toInstant(), OrderStatus.valueOf(rs.getString("status")),
                items, rs.getTimestamp("completed_at") == null ? null : rs.getTimestamp("completed_at").toInstant());
    }
}

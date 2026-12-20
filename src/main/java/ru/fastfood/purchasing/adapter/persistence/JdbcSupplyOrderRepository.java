package ru.fastfood.purchasing.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.fastfood.purchasing.application.port.SupplyOrderRepository;
import ru.fastfood.purchasing.domain.SupplyOrder;
import ru.fastfood.purchasing.domain.SupplyOrderLine;
import ru.fastfood.purchasing.domain.SupplyOrderStatus;
import ru.fastfood.shared.jdbc.Locks;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcSupplyOrderRepository implements SupplyOrderRepository {

    private static final String SELECT = "select o.*, s.name as supplier_name from supply_orders o join suppliers s on s.id = o.supplier_id ";

    private final JdbcTemplate jdbc;

    public JdbcSupplyOrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long nextId() {
        return jdbc.queryForObject("select nextval('supply_order_seq')", Long.class);
    }

    @Override
    public Optional<SupplyOrder> findById(long id) {
        // блокируем только строку заказа (of o), справочник поставщиков не трогаем
        String lock = Locks.forUpdate().isEmpty() ? "" : " for update of o";
        return jdbc.query(SELECT + "where o.id = ?" + lock, (rs, i) -> map(rs), id).stream().findFirst();
    }

    @Override
    public List<SupplyOrder> findAll() {
        return jdbc.query(SELECT + "order by o.id desc", (rs, i) -> map(rs));
    }

    @Override
    public void save(SupplyOrder order) {
        jdbc.update("""
                insert into supply_orders (id, supplier_id, status, created_at) values (?, ?, ?, ?)
                on conflict (id) do update set status = excluded.status
                """, order.getId(), order.getSupplierId(), order.getStatus().name(), Locks.ts(order.getCreatedAt()));
        jdbc.update("delete from supply_order_lines where supply_order_id = ?", order.getId());
        for (SupplyOrderLine line : order.getLines()) {
            jdbc.update("insert into supply_order_lines (supply_order_id, product_id, product_name, quantity, unit) values (?, ?, ?, ?, ?)",
                    order.getId(), line.productId(), line.productName(), line.quantity(), line.unit());
        }
    }

    private SupplyOrder map(java.sql.ResultSet rs) throws java.sql.SQLException {
        long id = rs.getLong("id");
        List<SupplyOrderLine> lines = jdbc.query(
                "select * from supply_order_lines where supply_order_id = ? order by product_id",
                (r, i) -> new SupplyOrderLine(r.getLong("product_id"), r.getString("product_name"),
                        r.getBigDecimal("quantity"), r.getString("unit")), id);
        return SupplyOrder.restore(id, rs.getLong("supplier_id"), rs.getString("supplier_name"),
                rs.getTimestamp("created_at").toInstant(), SupplyOrderStatus.valueOf(rs.getString("status")), lines);
    }
}

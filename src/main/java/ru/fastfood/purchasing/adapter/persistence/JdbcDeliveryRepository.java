package ru.fastfood.purchasing.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.fastfood.purchasing.application.port.DeliveryRepository;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.DeliveryLine;
import ru.fastfood.purchasing.domain.DeliveryStatus;
import ru.fastfood.shared.jdbc.Locks;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcDeliveryRepository implements DeliveryRepository {

    private final JdbcTemplate jdbc;

    public JdbcDeliveryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long nextId() {
        return jdbc.queryForObject("select nextval('delivery_seq')", Long.class);
    }

    @Override
    public Optional<Delivery> findById(long id) {
        return jdbc.query("select * from deliveries where id = ?" + Locks.forUpdate(), (rs, i) -> map(rs), id)
                .stream().findFirst();
    }

    @Override
    public Optional<Delivery> findBySupplyOrderId(long supplyOrderId) {
        return jdbc.query("select * from deliveries where supply_order_id = ?", (rs, i) -> map(rs), supplyOrderId)
                .stream().findFirst();
    }

    @Override
    public List<Delivery> findAll() {
        return jdbc.query("select * from deliveries order by id desc", (rs, i) -> map(rs));
    }

    @Override
    public void save(Delivery delivery) {
        jdbc.update("""
                insert into deliveries (id, supply_order_id, status, check_passed, check_comment) values (?, ?, ?, ?, ?)
                on conflict (id) do update set status = excluded.status,
                    check_passed = excluded.check_passed, check_comment = excluded.check_comment
                """, delivery.getId(), delivery.getSupplyOrderId(), delivery.getStatus().name(),
                delivery.getCheckPassed(), delivery.getCheckComment());
        jdbc.update("delete from delivery_lines where delivery_id = ?", delivery.getId());
        for (DeliveryLine line : delivery.getLines()) {
            jdbc.update("""
                    insert into delivery_lines (delivery_id, line_no, product_id, product_name, quantity, unit, expiry_date)
                    values (?, ?, ?, ?, ?, ?, ?)
                    """, delivery.getId(), line.lineNo(), line.productId(), line.productName(), line.quantity(),
                    line.unit(), line.expiryDate() == null ? null : Date.valueOf(line.expiryDate()));
        }
    }

    private Delivery map(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        List<DeliveryLine> lines = jdbc.query("select * from delivery_lines where delivery_id = ? order by line_no",
                (r, i) -> new DeliveryLine(r.getInt("line_no"), r.getLong("product_id"), r.getString("product_name"),
                        r.getBigDecimal("quantity"), r.getString("unit"),
                        r.getDate("expiry_date") == null ? null : r.getDate("expiry_date").toLocalDate()), id);
        Boolean passed = (Boolean) rs.getObject("check_passed");
        return Delivery.restore(id, rs.getLong("supply_order_id"), DeliveryStatus.valueOf(rs.getString("status")),
                lines, passed, rs.getString("check_comment"));
    }
}

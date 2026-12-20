package ru.fastfood.purchasing.domain;

import ru.fastfood.shared.AggregateRoot;
import ru.fastfood.shared.DomainException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Агрегат "Заказ поставщику" (SupplyOrder).
 * Инварианты: состав меняется только в DRAFT, количества положительные, отправляется только непустой заказ.
 */
public class SupplyOrder extends AggregateRoot {

    private final long id;
    private final long supplierId;
    private final String supplierName;
    private final Instant createdAt;
    private SupplyOrderStatus status;
    private final List<SupplyOrderLine> lines;

    private SupplyOrder(long id, long supplierId, String supplierName, Instant createdAt,
                        SupplyOrderStatus status, List<SupplyOrderLine> lines) {
        this.id = id;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.createdAt = createdAt;
        this.status = status;
        this.lines = new ArrayList<>(lines);
    }

    /** CreateSupplyOrder -> SupplyOrderCreated */
    public static SupplyOrder create(long id, long supplierId, String supplierName, Instant now) {
        return new SupplyOrder(id, supplierId, supplierName, now, SupplyOrderStatus.DRAFT, List.of());
    }

    /** Восстановление из БД. */
    public static SupplyOrder restore(long id, long supplierId, String supplierName, Instant createdAt,
                                      SupplyOrderStatus status, List<SupplyOrderLine> lines) {
        return new SupplyOrder(id, supplierId, supplierName, createdAt, status, lines);
    }

    public void addLine(long productId, String productName, BigDecimal quantity, String unit) {
        requireDraft();
        if (quantity == null || quantity.signum() <= 0) {
            throw new DomainException("Количество должно быть больше нуля");
        }
        for (int i = 0; i < lines.size(); i++) {
            SupplyOrderLine line = lines.get(i);
            if (line.productId() == productId) {
                lines.set(i, new SupplyOrderLine(productId, productName, line.quantity().add(quantity), unit));
                return;
            }
        }
        lines.add(new SupplyOrderLine(productId, productName, quantity, unit));
    }

    public void removeLine(long productId) {
        requireDraft();
        lines.removeIf(line -> line.productId() == productId);
    }

    /** SendSupplyOrder -> SupplyOrderSent */
    public void send() {
        requireDraft();
        if (lines.isEmpty()) {
            throw new DomainException("Нельзя отправить пустой заказ поставщику");
        }
        status = SupplyOrderStatus.SENT;
    }

    /** RegisterSupplierResponse -> SupplyOrderConfirmed */
    public void confirm() {
        requireSent();
        status = SupplyOrderStatus.CONFIRMED;
    }

    /** RegisterSupplierResponse -> SupplyOrderRejected */
    public void reject() {
        requireSent();
        status = SupplyOrderStatus.REJECTED;
    }

    private void requireDraft() {
        if (status != SupplyOrderStatus.DRAFT) {
            throw new DomainException("Заказ поставщику можно менять только в статусе DRAFT, сейчас " + status);
        }
    }

    private void requireSent() {
        if (status != SupplyOrderStatus.SENT) {
            throw new DomainException("Ответ поставщика записывается только для отправленного заказа, сейчас " + status);
        }
    }

    public long getId() { return id; }
    public long getSupplierId() { return supplierId; }
    public String getSupplierName() { return supplierName; }
    public Instant getCreatedAt() { return createdAt; }
    public SupplyOrderStatus getStatus() { return status; }
    public List<SupplyOrderLine> getLines() { return List.copyOf(lines); }
    public boolean isConfirmed() { return status == SupplyOrderStatus.CONFIRMED; }
}

package ru.fastfood.inventory.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Партия запаса внутри агрегата StockItem.
 * Пустые партии не удаляются: по sourceKey проверяется повторное поступление.
 */
public class StockBatch {

    private final int batchNo;
    private final String sourceKey;
    private final BigDecimal initialQuantity;
    private BigDecimal quantity;
    private final LocalDate expiryDate;
    private final LocalDate receivedDate;

    public StockBatch(int batchNo, String sourceKey, BigDecimal initialQuantity, BigDecimal quantity,
                      LocalDate expiryDate, LocalDate receivedDate) {
        this.batchNo = batchNo;
        this.sourceKey = sourceKey;
        this.initialQuantity = initialQuantity;
        this.quantity = quantity;
        this.expiryDate = expiryDate;
        this.receivedDate = receivedDate;
    }

    /** Срок годности включительно: в последний день партия ещё годна. */
    public boolean isExpired(LocalDate today) {
        return expiryDate.isBefore(today);
    }

    public boolean isUsable(LocalDate today) {
        return quantity.signum() > 0 && !isExpired(today);
    }

    void take(BigDecimal amount) {
        quantity = quantity.subtract(amount);
    }

    void setQuantity(BigDecimal newQuantity) {
        quantity = newQuantity;
    }

    public int getBatchNo() { return batchNo; }
    public String getSourceKey() { return sourceKey; }
    public BigDecimal getInitialQuantity() { return initialQuantity; }
    public BigDecimal getQuantity() { return quantity; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public LocalDate getReceivedDate() { return receivedDate; }
}

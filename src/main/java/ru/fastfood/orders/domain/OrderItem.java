package ru.fastfood.orders.domain;

import java.math.BigDecimal;

/**
 * Позиция заказа. Название и цена блюда - снимок из меню на момент добавления.
 */
public class OrderItem {

    private final int lineNo;
    private final long dishId;
    private final String dishName;
    private final BigDecimal price;
    private int quantity;
    private boolean prepared;

    public OrderItem(int lineNo, long dishId, String dishName, BigDecimal price, int quantity, boolean prepared) {
        this.lineNo = lineNo;
        this.dishId = dishId;
        this.dishName = dishName;
        this.price = price;
        this.quantity = quantity;
        this.prepared = prepared;
    }

    public BigDecimal amount() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }

    void changeQuantity(int newQuantity) {
        quantity = newQuantity;
    }

    void markPrepared() {
        prepared = true;
    }

    public int getLineNo() { return lineNo; }
    public long getDishId() { return dishId; }
    public String getDishName() { return dishName; }
    public BigDecimal getPrice() { return price; }
    public int getQuantity() { return quantity; }
    public boolean isPrepared() { return prepared; }
}

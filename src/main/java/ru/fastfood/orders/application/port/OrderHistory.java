package ru.fastfood.orders.application.port;

import java.time.Instant;
import java.util.List;

/**
 * История заказа (OrderHistoryView): каждое событие заказа записывается строкой.
 */
public interface OrderHistory {

    void record(long orderId, String status, String description);

    List<Entry> findByOrder(long orderId);

    record Entry(Instant createdAt, String status, String description) {
    }
}

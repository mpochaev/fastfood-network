package ru.fastfood.orders.domain;

import ru.fastfood.shared.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * События заказа посетителя. Текст description попадает в историю заказа.
 */
public final class OrderEvents {

    private OrderEvents() {
    }

    public interface OrderEvent extends DomainEvent {
        long orderId();

        String description();
    }

    public record OrderDraftCreated(long orderId) implements OrderEvent {
        public String description() { return "Черновик создан"; }
    }

    public record OrderItemAdded(long orderId, String dishName, int quantity) implements OrderEvent {
        public String description() { return "Добавлена позиция: " + dishName + " x " + quantity; }
    }

    public record OrderItemChanged(long orderId, String dishName, int quantity) implements OrderEvent {
        public String description() { return "Изменена позиция: " + dishName + " x " + quantity; }
    }

    public record OrderItemRemoved(long orderId, String dishName) implements OrderEvent {
        public String description() { return "Удалена позиция: " + dishName; }
    }

    public record CustomerOrderPlaced(long orderId, BigDecimal total) implements OrderEvent {
        public String description() { return "Заказ передан на кухню, сумма " + total; }
    }

    public record CookingStarted(long orderId) implements OrderEvent {
        public String description() { return "Приготовление начато"; }
    }

    public record DishPrepared(long orderId, String dishName) implements OrderEvent {
        public String description() { return "Позиция готова: " + dishName; }
    }

    public record CustomerOrderReady(long orderId) implements OrderEvent {
        public String description() { return "Заказ полностью готов"; }
    }

    /** Факт выдачи - источник аналитики CompletedOrdersStats. */
    public record CustomerOrderCompleted(long orderId, Instant completedAt, BigDecimal total) implements OrderEvent {
        public String description() { return "Заказ выдан посетителю"; }
    }

    public record CustomerOrderCancelled(long orderId) implements OrderEvent {
        public String description() { return "Заказ отменён"; }
    }
}

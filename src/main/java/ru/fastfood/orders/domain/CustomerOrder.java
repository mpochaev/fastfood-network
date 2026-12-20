package ru.fastfood.orders.domain;

import ru.fastfood.orders.domain.OrderEvents.CookingStarted;
import ru.fastfood.orders.domain.OrderEvents.CustomerOrderCancelled;
import ru.fastfood.orders.domain.OrderEvents.CustomerOrderCompleted;
import ru.fastfood.orders.domain.OrderEvents.CustomerOrderPlaced;
import ru.fastfood.orders.domain.OrderEvents.CustomerOrderReady;
import ru.fastfood.orders.domain.OrderEvents.DishPrepared;
import ru.fastfood.orders.domain.OrderEvents.OrderDraftCreated;
import ru.fastfood.orders.domain.OrderEvents.OrderItemAdded;
import ru.fastfood.orders.domain.OrderEvents.OrderItemChanged;
import ru.fastfood.orders.domain.OrderEvents.OrderItemRemoved;
import ru.fastfood.shared.AggregateRoot;
import ru.fastfood.shared.DomainException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Агрегат "Заказ посетителя" (CustomerOrder).
 * Жизненный цикл: DRAFT -> PLACED -> COOKING -> READY -> COMPLETED, отмена только из DRAFT и PLACED.
 * Инварианты: позиции меняются только в DRAFT, количества положительные,
 * READY - когда готовы все позиции, выдача только из READY.
 */
public class CustomerOrder extends AggregateRoot {

    private final long id;
    private final Instant createdAt;
    private OrderStatus status;
    private final List<OrderItem> items;
    private Instant completedAt;

    private CustomerOrder(long id, Instant createdAt, OrderStatus status, List<OrderItem> items, Instant completedAt) {
        this.id = id;
        this.createdAt = createdAt;
        this.status = status;
        this.items = new ArrayList<>(items);
        this.completedAt = completedAt;
    }

    /** CreateOrderDraft -> OrderDraftCreated */
    public static CustomerOrder createDraft(long id, Instant now) {
        CustomerOrder order = new CustomerOrder(id, now, OrderStatus.DRAFT, List.of(), null);
        order.registerEvent(new OrderDraftCreated(id));
        return order;
    }

    public static CustomerOrder restore(long id, Instant createdAt, OrderStatus status, List<OrderItem> items, Instant completedAt) {
        return new CustomerOrder(id, createdAt, status, items, completedAt);
    }

    /** AddOrderItem -> OrderItemAdded. Название и цена берутся из меню и дальше не меняются. */
    public void addItem(long dishId, String dishName, BigDecimal price, int quantity) {
        requireDraft();
        requirePositive(quantity);
        int lineNo = items.stream().mapToInt(OrderItem::getLineNo).max().orElse(0) + 1;
        items.add(new OrderItem(lineNo, dishId, dishName, price, quantity, false));
        registerEvent(new OrderItemAdded(id, dishName, quantity));
    }

    /** ChangeOrderItem -> OrderItemChanged */
    public void changeItem(int lineNo, int quantity) {
        requireDraft();
        requirePositive(quantity);
        OrderItem item = item(lineNo);
        item.changeQuantity(quantity);
        registerEvent(new OrderItemChanged(id, item.getDishName(), quantity));
    }

    /** RemoveOrderItem -> OrderItemRemoved */
    public void removeItem(int lineNo) {
        requireDraft();
        OrderItem item = item(lineNo);
        items.remove(item);
        registerEvent(new OrderItemRemoved(id, item.getDishName()));
    }

    /** PlaceCustomerOrder -> CustomerOrderPlaced */
    public void place() {
        requireDraft();
        if (items.isEmpty()) {
            throw new DomainException("На кухню передаётся только непустой заказ");
        }
        status = OrderStatus.PLACED;
        registerEvent(new CustomerOrderPlaced(id, total()));
    }

    /** StartCooking -> CookingStarted */
    public void startCooking() {
        requireStatus(OrderStatus.PLACED, "Начать приготовление можно только для заказа, переданного на кухню");
        status = OrderStatus.COOKING;
        registerEvent(new CookingStarted(id));
    }

    /** MarkDishPrepared -> DishPrepared, и CustomerOrderReady когда готовы все позиции. */
    public void markDishPrepared(int lineNo) {
        requireStatus(OrderStatus.COOKING, "Отмечать готовность можно только во время приготовления");
        OrderItem item = item(lineNo);
        if (item.isPrepared()) {
            throw new DomainException("Позиция " + item.getDishName() + " уже отмечена готовой");
        }
        item.markPrepared();
        registerEvent(new DishPrepared(id, item.getDishName()));
        if (items.stream().allMatch(OrderItem::isPrepared)) {
            status = OrderStatus.READY;
            registerEvent(new CustomerOrderReady(id));
        }
    }

    /** CompleteCustomerOrder -> CustomerOrderCompleted */
    public void complete(Instant now) {
        requireStatus(OrderStatus.READY, "Выдать можно только готовый заказ");
        status = OrderStatus.COMPLETED;
        completedAt = now;
        registerEvent(new CustomerOrderCompleted(id, now, total()));
    }

    /** CancelCustomerOrder -> CustomerOrderCancelled. Разрешено только до начала приготовления. */
    public void cancel() {
        if (status != OrderStatus.DRAFT && status != OrderStatus.PLACED) {
            throw new DomainException("Отмена невозможна: заказ в статусе \"" + status.title()
                    + "\", отменить можно только до начала приготовления");
        }
        status = OrderStatus.CANCELLED;
        registerEvent(new CustomerOrderCancelled(id));
    }

    public BigDecimal total() {
        return items.stream().map(OrderItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private OrderItem item(int lineNo) {
        return items.stream().filter(i -> i.getLineNo() == lineNo).findFirst()
                .orElseThrow(() -> new DomainException("Позиция " + lineNo + " не найдена в заказе " + id));
    }

    private void requireDraft() {
        requireStatus(OrderStatus.DRAFT, "Состав заказа можно менять только в черновике");
    }

    private void requireStatus(OrderStatus expected, String message) {
        if (status != expected) {
            throw new DomainException(message + " (сейчас: " + status.title() + ")");
        }
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new DomainException("Количество должно быть больше нуля");
        }
    }

    public long getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
    public OrderStatus getStatus() { return status; }
    public List<OrderItem> getItems() { return List.copyOf(items); }
    public Instant getCompletedAt() { return completedAt; }
}

package ru.fastfood.orders.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.fastfood.orders.application.port.CustomerOrderRepository;
import ru.fastfood.orders.application.port.MenuCatalog;
import ru.fastfood.orders.application.port.MenuCatalog.MenuDish;
import ru.fastfood.orders.application.port.OrderHistory;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.OrderEvents.CustomerOrderCompleted;
import ru.fastfood.orders.domain.OrderEvents.OrderEvent;
import ru.fastfood.shared.DomainEvent;
import ru.fastfood.shared.DomainException;
import ru.fastfood.shared.RestaurantClock;
import ru.fastfood.shared.outbox.Outbox;

/**
 * Командная сторона CQRS для заказа посетителя. Работает только с моделью записи в PostgreSQL.
 * Факт выдачи заказа записывается в outbox в той же транзакции, что и сам заказ.
 */
@Service
@Transactional
public class OrderCommandService {

    public static final String COMPLETED_EVENT_TYPE = "CustomerOrderCompleted";

    private final CustomerOrderRepository orders;
    private final MenuCatalog menu;
    private final OrderHistory history;
    private final Outbox outbox;
    private final RestaurantClock clock;

    public OrderCommandService(CustomerOrderRepository orders, MenuCatalog menu, OrderHistory history,
                               Outbox outbox, RestaurantClock clock) {
        this.orders = orders;
        this.menu = menu;
        this.history = history;
        this.outbox = outbox;
        this.clock = clock;
    }

    public long createDraft() {
        CustomerOrder order = CustomerOrder.createDraft(orders.nextId(), clock.now());
        saveWithEvents(order);
        return order.getId();
    }

    public void addItem(long orderId, long dishId, int quantity) {
        CustomerOrder order = load(orderId);
        MenuDish dish = menu.findDish(dishId).orElseThrow(() -> new DomainException("Блюдо не найдено в меню"));
        if (!dish.available()) {
            throw new DomainException("Блюдо " + dish.name() + " сейчас недоступно");
        }
        order.addItem(dish.id(), dish.name(), dish.price(), quantity);
        saveWithEvents(order);
    }

    public void changeItem(long orderId, int lineNo, int quantity) {
        CustomerOrder order = load(orderId);
        order.changeItem(lineNo, quantity);
        saveWithEvents(order);
    }

    public void removeItem(long orderId, int lineNo) {
        CustomerOrder order = load(orderId);
        order.removeItem(lineNo);
        saveWithEvents(order);
    }

    public void place(long orderId) {
        CustomerOrder order = load(orderId);
        order.place();
        saveWithEvents(order);
    }

    public void startCooking(long orderId) {
        CustomerOrder order = load(orderId);
        order.startCooking();
        saveWithEvents(order);
    }

    public void markDishPrepared(long orderId, int lineNo) {
        CustomerOrder order = load(orderId);
        order.markDishPrepared(lineNo);
        saveWithEvents(order);
    }

    public void complete(long orderId) {
        CustomerOrder order = load(orderId);
        order.complete(clock.now());
        saveWithEvents(order);
    }

    public void cancel(long orderId) {
        CustomerOrder order = load(orderId);
        order.cancel();
        saveWithEvents(order);
    }

    private CustomerOrder load(long id) {
        return orders.findById(id).orElseThrow(() -> new DomainException("Заказ не найден: " + id));
    }

    private void saveWithEvents(CustomerOrder order) {
        orders.save(order);
        for (DomainEvent event : order.pullEvents()) {
            if (event instanceof OrderEvent e) {
                history.record(e.orderId(), order.getStatus().name(), e.description());
            }
            if (event instanceof CustomerOrderCompleted completed) {
                outbox.add(COMPLETED_EVENT_TYPE, String.valueOf(completed.orderId()),
                        toJson(completed));
            }
        }
    }

    /** Состав передаваемых данных: идентификатор заказа, время выдачи, зафиксированная сумма. */
    static String toJson(CustomerOrderCompleted e) {
        return "{\"orderId\":" + e.orderId()
                + ",\"completedAt\":\"" + e.completedAt() + "\""
                + ",\"total\":\"" + e.total().toPlainString() + "\"}";
    }
}

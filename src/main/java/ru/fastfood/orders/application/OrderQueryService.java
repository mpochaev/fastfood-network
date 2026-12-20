package ru.fastfood.orders.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.fastfood.orders.application.port.CustomerOrderRepository;
import ru.fastfood.orders.application.port.MenuCatalog;
import ru.fastfood.orders.application.port.MenuCatalog.MenuDish;
import ru.fastfood.orders.application.port.OrderHistory;
import ru.fastfood.orders.domain.CustomerOrder;
import ru.fastfood.orders.domain.OrderStatus;
import ru.fastfood.shared.DomainException;

import java.util.List;

/**
 * Операционные запросы по заказам (кухонная доска, заказы к выдаче, история).
 * Читают PostgreSQL - по заданию это допустимо; аналитика читается отдельно из ClickHouse.
 */
@Service
@Transactional(readOnly = true)
public class OrderQueryService {

    private final CustomerOrderRepository orders;
    private final MenuCatalog menu;
    private final OrderHistory history;

    public OrderQueryService(CustomerOrderRepository orders, MenuCatalog menu, OrderHistory history) {
        this.orders = orders;
        this.menu = menu;
        this.history = history;
    }

    public CustomerOrder order(long id) {
        return orders.findById(id).orElseThrow(() -> new DomainException("Заказ не найден: " + id));
    }

    public List<CustomerOrder> lastOrders() {
        return orders.findLast(50);
    }

    public List<CustomerOrder> kitchenBoard() {
        return orders.findByStatuses(List.of(OrderStatus.PLACED, OrderStatus.COOKING));
    }

    public List<CustomerOrder> readyForPickup() {
        return orders.findByStatuses(List.of(OrderStatus.READY));
    }

    public List<OrderHistory.Entry> historyOf(long orderId) {
        return history.findByOrder(orderId);
    }

    public List<MenuDish> menu() {
        return menu.availableDishes();
    }
}

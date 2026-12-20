package ru.fastfood.orders.application;

import org.junit.jupiter.api.Test;
import ru.fastfood.fakes.FakeMenuCatalog;
import ru.fastfood.fakes.InMemoryCustomerOrderRepository;
import ru.fastfood.fakes.InMemoryOrderHistory;
import ru.fastfood.fakes.InMemoryOutbox;
import ru.fastfood.fakes.TestClock;
import ru.fastfood.orders.domain.OrderStatus;
import ru.fastfood.shared.DomainException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderCommandServiceTest {

    private final InMemoryCustomerOrderRepository orders = new InMemoryCustomerOrderRepository();
    private final InMemoryOrderHistory history = new InMemoryOrderHistory();
    private final InMemoryOutbox outbox = new InMemoryOutbox();
    private final OrderCommandService service = new OrderCommandService(orders, new FakeMenuCatalog(), history, outbox, TestClock.fixed());
    private final OrderQueryService queries = new OrderQueryService(orders, new FakeMenuCatalog(), history);

    @Test
    void fullLifecycleWritesHistoryAndOneOutboxMessage() {
        long id = service.createDraft();
        service.addItem(id, 1, 2);
        service.addItem(id, 2, 1);
        service.place(id);
        assertThat(queries.kitchenBoard()).extracting(o -> o.getId()).containsExactly(id);

        service.startCooking(id);
        service.markDishPrepared(id, 1);
        assertThat(queries.readyForPickup()).isEmpty();
        service.markDishPrepared(id, 2);
        assertThat(queries.readyForPickup()).extracting(o -> o.getId()).containsExactly(id);

        service.complete(id);

        assertThat(queries.order(id).getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(outbox.messages).singleElement().satisfies(m -> {
            assertThat(m.eventType()).isEqualTo("CustomerOrderCompleted");
            assertThat(m.payload()).contains("\"orderId\":" + id).contains("\"total\":\"720.00\"").contains("2026-12-11T09:00:00Z");
        });
        assertThat(history.findByOrder(id)).extracting(h -> h.description())
                .contains("Черновик создан", "Приготовление начато", "Заказ полностью готов", "Заказ выдан посетителю");
    }

    @Test
    void cancelledOrderDoesNotGoToAnalytics() {
        long id = service.createDraft();
        service.addItem(id, 1, 1);
        service.place(id);
        service.cancel(id);

        assertThat(queries.order(id).getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(outbox.messages).isEmpty();
    }

    @Test
    void cancelAfterCookingStartedIsRejected() {
        long id = service.createDraft();
        service.addItem(id, 1, 1);
        service.place(id);
        service.startCooking(id);

        assertThatThrownBy(() -> service.cancel(id)).isInstanceOf(DomainException.class);
        assertThat(queries.order(id).getStatus()).isEqualTo(OrderStatus.COOKING);
    }

    @Test
    void unavailableDishCannotBeAdded() {
        long id = service.createDraft();
        assertThatThrownBy(() -> service.addItem(id, 3, 1)).isInstanceOf(DomainException.class).hasMessageContaining("недоступно");
    }

    @Test
    void placedOrderCannotBeChanged() {
        long id = service.createDraft();
        service.addItem(id, 1, 1);
        service.place(id);
        assertThatThrownBy(() -> service.addItem(id, 2, 1)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.changeItem(id, 1, 5)).isInstanceOf(DomainException.class);
    }
}

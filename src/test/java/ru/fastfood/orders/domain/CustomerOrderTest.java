package ru.fastfood.orders.domain;

import org.junit.jupiter.api.Test;
import ru.fastfood.orders.domain.OrderEvents.CustomerOrderCompleted;
import ru.fastfood.shared.DomainException;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerOrderTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private CustomerOrder orderWithTwoItems() {
        CustomerOrder order = CustomerOrder.createDraft(1, NOW);
        order.addItem(1, "Бургер", new BigDecimal("290.00"), 2);
        order.addItem(2, "Картофель фри", new BigDecimal("140.00"), 1);
        return order;
    }

    @Test
    void totalIsCalculatedFromPriceSnapshot() {
        CustomerOrder order = orderWithTwoItems();
        assertThat(order.total()).isEqualByComparingTo("720.00");
    }

    @Test
    void itemsCanBeChangedOnlyInDraft() {
        CustomerOrder order = orderWithTwoItems();
        order.changeItem(1, 3);
        order.removeItem(2);
        assertThat(order.total()).isEqualByComparingTo("870.00");

        order.place();

        assertThatThrownBy(() -> order.addItem(2, "Картофель фри", new BigDecimal("140"), 1)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> order.changeItem(1, 1)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> order.removeItem(1)).isInstanceOf(DomainException.class);
    }

    @Test
    void quantityMustBePositive() {
        CustomerOrder order = CustomerOrder.createDraft(1, NOW);
        assertThatThrownBy(() -> order.addItem(1, "Бургер", new BigDecimal("290"), 0)).isInstanceOf(DomainException.class);
    }

    @Test
    void emptyOrderCannotBePlaced() {
        CustomerOrder order = CustomerOrder.createDraft(1, NOW);
        assertThatThrownBy(order::place).isInstanceOf(DomainException.class).hasMessageContaining("непустой");
    }

    @Test
    void orderIsReadyOnlyWhenAllItemsPrepared() {
        CustomerOrder order = orderWithTwoItems();
        order.place();
        order.startCooking();

        order.markDishPrepared(1);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COOKING);
        assertThatThrownBy(() -> order.complete(NOW)).isInstanceOf(DomainException.class);

        order.markDishPrepared(2);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.READY);

        order.complete(NOW);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(order.pullEvents()).anyMatch(e -> e instanceof CustomerOrderCompleted c
                && c.total().compareTo(new BigDecimal("720.00")) == 0 && c.completedAt().equals(NOW));
    }

    @Test
    void sameItemCannotBePreparedTwice() {
        CustomerOrder order = orderWithTwoItems();
        order.place();
        order.startCooking();
        order.markDishPrepared(1);
        assertThatThrownBy(() -> order.markDishPrepared(1)).isInstanceOf(DomainException.class);
    }

    @Test
    void cancelAllowedBeforeCooking() {
        CustomerOrder draft = orderWithTwoItems();
        draft.cancel();
        assertThat(draft.getStatus()).isEqualTo(OrderStatus.CANCELLED);

        CustomerOrder placed = orderWithTwoItems();
        placed.place();
        placed.cancel();
        assertThat(placed.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancelAfterCookingStartedIsRejected() {
        CustomerOrder order = orderWithTwoItems();
        order.place();
        order.startCooking();

        assertThatThrownBy(order::cancel)
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("до начала приготовления");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COOKING);
    }

    @Test
    void cookingCannotStartForDraft() {
        CustomerOrder order = orderWithTwoItems();
        assertThatThrownBy(order::startCooking).isInstanceOf(DomainException.class);
    }
}

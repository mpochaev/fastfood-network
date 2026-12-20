package ru.fastfood.purchasing.domain;

import org.junit.jupiter.api.Test;
import ru.fastfood.shared.DomainException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchasingDomainTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private SupplyOrder sentOrder() {
        SupplyOrder order = SupplyOrder.create(1, 1, "Поставщик", Instant.now());
        order.addLine(1, "Фарш", new BigDecimal("10"), "кг");
        order.send();
        return order;
    }

    private Delivery arrivedDelivery(SupplyOrder order) {
        Delivery delivery = Delivery.expect(1, order);
        order.confirm();
        delivery.registerDispatch(order.isConfirmed());
        delivery.registerArrival();
        return delivery;
    }

    @Test
    void emptyOrderCannotBeSent() {
        SupplyOrder order = SupplyOrder.create(1, 1, "Поставщик", Instant.now());
        assertThatThrownBy(order::send).isInstanceOf(DomainException.class).hasMessageContaining("пустой");
    }

    @Test
    void linesChangeOnlyInDraftAndQuantityPositive() {
        SupplyOrder order = SupplyOrder.create(1, 1, "Поставщик", Instant.now());
        assertThatThrownBy(() -> order.addLine(1, "Фарш", BigDecimal.ZERO, "кг")).isInstanceOf(DomainException.class);
        order.addLine(1, "Фарш", new BigDecimal("5"), "кг");
        order.send();
        assertThatThrownBy(() -> order.addLine(2, "Сыр", BigDecimal.ONE, "кг")).isInstanceOf(DomainException.class);
    }

    @Test
    void supplierRejectionCancelsExpectedDelivery() {
        SupplyOrder order = sentOrder();
        Delivery delivery = Delivery.expect(1, order);

        order.reject();
        delivery.cancel();

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
    }

    @Test
    void dispatchedDeliveryCannotBeCancelled() {
        SupplyOrder order = sentOrder();
        Delivery delivery = Delivery.expect(1, order);
        order.confirm();
        delivery.registerDispatch(true);

        assertThatThrownBy(delivery::cancel).isInstanceOf(DomainException.class);
    }

    @Test
    void dispatchOnlyForConfirmedOrder() {
        SupplyOrder order = sentOrder();
        Delivery delivery = Delivery.expect(1, order);
        assertThatThrownBy(() -> delivery.registerDispatch(order.isConfirmed()))
                .isInstanceOf(DomainException.class).hasMessageContaining("подтверждённой");
    }

    @Test
    void acceptanceRequiresCheck() {
        Delivery delivery = arrivedDelivery(sentOrder());
        assertThatThrownBy(delivery::accept).isInstanceOf(DomainException.class).hasMessageContaining("после проверки");
    }

    @Test
    void positiveCheckThenAcceptPublishesProductsAccepted() {
        Delivery delivery = arrivedDelivery(sentOrder());
        delivery.checkProducts(true, "", Map.of(1, TODAY.plusDays(5)), TODAY);
        delivery.accept();

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ACCEPTED);
        assertThat(delivery.pullEvents()).singleElement().isInstanceOf(ProductsAccepted.class);
        assertThatThrownBy(delivery::accept).isInstanceOf(DomainException.class).hasMessageContaining("уже принята");
    }

    @Test
    void negativeCheckAllowsOnlyRejectAndReturn() {
        Delivery delivery = arrivedDelivery(sentOrder());
        delivery.checkProducts(false, "Нарушена упаковка", Map.of(), TODAY);

        assertThatThrownBy(delivery::accept).isInstanceOf(DomainException.class).hasMessageContaining("отрицательная");

        delivery.reject();
        delivery.requestReturn();
        delivery.confirmReturn();
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.RETURNED);
        assertThat(delivery.pullEvents()).isEmpty();
    }

    @Test
    void positiveCheckNeedsValidExpiryDates() {
        Delivery delivery = arrivedDelivery(sentOrder());
        assertThatThrownBy(() -> delivery.checkProducts(true, "", Map.of(), TODAY)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> delivery.checkProducts(true, "", Map.of(1, TODAY.minusDays(1)), TODAY))
                .isInstanceOf(DomainException.class);
    }
}

package ru.fastfood.analytics;

import org.junit.jupiter.api.Test;
import ru.fastfood.analytics.adapter.CompletedOrderOutboxHandler;
import ru.fastfood.analytics.application.CompletedOrdersProjection;
import ru.fastfood.analytics.application.CompletedOrdersStats;
import ru.fastfood.analytics.application.CompletedOrdersStatsQuery;
import ru.fastfood.fakes.FakeMenuCatalog;
import ru.fastfood.fakes.InMemoryCompletedOrdersReadModel;
import ru.fastfood.fakes.InMemoryCustomerOrderRepository;
import ru.fastfood.fakes.InMemoryOrderHistory;
import ru.fastfood.fakes.InMemoryOutbox;
import ru.fastfood.fakes.TestClock;
import ru.fastfood.orders.application.OrderCommandService;
import ru.fastfood.shared.outbox.OutboxRelay;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.fastfood.fakes.TestClock.TODAY;

/**
 * CQRS + outbox: команда выдачи пишет факт в outbox, ретранслятор переносит его в модель чтения,
 * запрос отчёта читает только модель чтения.
 */
class CompletedOrdersSyncTest {

    private final InMemoryOutbox outbox = new InMemoryOutbox();
    private final InMemoryCompletedOrdersReadModel readModel = new InMemoryCompletedOrdersReadModel();
    private final CompletedOrdersProjection projection = new CompletedOrdersProjection(readModel, outbox, TestClock.fixed());
    private final OutboxRelay relay = new OutboxRelay(outbox, List.of(new CompletedOrderOutboxHandler(projection)));
    private final CompletedOrdersStatsQuery query = new CompletedOrdersStatsQuery(readModel);
    private final OrderCommandService commands = new OrderCommandService(new InMemoryCustomerOrderRepository(),
            new FakeMenuCatalog(), new InMemoryOrderHistory(), outbox, TestClock.fixed());

    private long completeOrder(long dishId, int quantity) {
        long id = commands.createDraft();
        commands.addItem(id, dishId, quantity);
        commands.place(id);
        commands.startCooking(id);
        commands.markDishPrepared(id, 1);
        commands.complete(id);
        return id;
    }

    private CompletedOrdersStats today() {
        return query.handle(TODAY, TODAY);
    }

    @Test
    void statsChangeAfterNewCompletedOrder() {
        completeOrder(1, 2); // 580
        relay.processPending();
        assertThat(today().ordersCount()).isEqualTo(1);

        completeOrder(2, 1); // 140
        // до обработки outbox отчёт ещё старый (согласованность в конечном счёте)
        assertThat(today().ordersCount()).isEqualTo(1);

        relay.processPending();
        assertThat(today().ordersCount()).isEqualTo(2);
        assertThat(today().totalAmount()).isEqualByComparingTo("720.00");
    }

    @Test
    void reprocessingDoesNotCountOrderTwice() {
        completeOrder(1, 2);
        relay.processPending();

        projection.reprocessAll();
        relay.processPending();
        projection.reprocessAll();
        relay.processPending();

        assertThat(readModel.writes).isEqualTo(3);
        assertThat(today().ordersCount()).isEqualTo(1);
        assertThat(today().totalAmount()).isEqualByComparingTo("580.00");
    }

    @Test
    void analyticsRecoversAfterFailure() {
        readModel.unavailable = true;
        long id = completeOrder(1, 1);

        relay.processPending();

        // заказ выдан и сохранён, факт выдачи ждёт в outbox
        assertThat(outbox.countPending()).isEqualTo(1);
        assertThat(outbox.lastFailed()).hasValueSatisfying(m -> assertThat(m.lastError()).contains("недоступен"));

        readModel.unavailable = false;
        relay.processPending();

        assertThat(outbox.countPending()).isZero();
        assertThat(readModel.rows).containsKey(id);
        assertThat(today().ordersCount()).isEqualTo(1);
    }

    @Test
    void rebuildRestoresReadModelFromOutbox() {
        completeOrder(1, 1);
        completeOrder(2, 1);
        relay.processPending();

        projection.rebuild();
        assertThat(readModel.rows).isEmpty();
        relay.processPending();

        assertThat(today().ordersCount()).isEqualTo(2);
    }

    @Test
    void periodUsesRestaurantTimeZone() {
        // 22:30 UTC 11.12 - это уже 12.12 по Москве
        projection.onOrderCompleted(100, Instant.parse("2026-12-11T22:30:00Z"), new BigDecimal("100"));

        assertThat(query.handle(TODAY, TODAY).ordersCount()).isZero();
        assertThat(query.handle(TODAY.plusDays(1), TODAY.plusDays(1)).ordersCount()).isEqualTo(1);
    }
}

package ru.fastfood.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.fastfood.analytics.application.CompletedOrdersProjection;
import ru.fastfood.analytics.application.CompletedOrdersStats;
import ru.fastfood.analytics.application.CompletedOrdersStatsQuery;
import ru.fastfood.inventory.application.InventoryService;
import ru.fastfood.orders.application.OrderCommandService;
import ru.fastfood.purchasing.adapter.integration.SupplierGatewaySimulator;
import ru.fastfood.purchasing.application.PurchasingService;
import ru.fastfood.purchasing.domain.SupplyOrderStatus;
import ru.fastfood.shared.DomainException;
import ru.fastfood.shared.RestaurantClock;
import ru.fastfood.shared.outbox.OutboxRelay;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Сквозная проверка на настоящих PostgreSQL и ClickHouse (поднимаются Testcontainers).
 * Если Docker недоступен, тест пропускается.
 */
@SpringBootTest(properties = "fastfood.outbox.poll-ms=3600000")
@Testcontainers(disabledWithoutDocker = true)
class FullFlowIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    @Container
    static final GenericContainer<?> CLICKHOUSE = new GenericContainer<>("clickhouse/clickhouse-server:24.8")
            .withEnv("CLICKHOUSE_DB", "fastfood")
            .withEnv("CLICKHOUSE_USER", "fastfood")
            .withEnv("CLICKHOUSE_PASSWORD", "fastfood")
            .withExposedPorts(8123)
            .waitingFor(Wait.forHttp("/ping").forPort(8123));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("fastfood.clickhouse.url", () -> "http://" + CLICKHOUSE.getHost() + ":" + CLICKHOUSE.getMappedPort(8123));
    }

    @Autowired PurchasingService purchasing;
    @Autowired InventoryService inventory;
    @Autowired OrderCommandService orders;
    @Autowired OutboxRelay relay;
    @Autowired CompletedOrdersStatsQuery statsQuery;
    @Autowired CompletedOrdersProjection projection;
    @Autowired SupplierGatewaySimulator supplierSimulator;
    @Autowired RestaurantClock clock;
    @Autowired JdbcTemplate jdbc;

    @Test
    void acceptanceReceivesStockInPostgres() {
        LocalDate today = clock.today();
        BigDecimal before = inventory.item(1).availableQuantity(today);

        // поставка №1 из демо-данных уже отгружена
        purchasing.registerArrival(1);
        purchasing.checkProducts(1, true, "", Map.of(1, today.plusDays(6), 2, today.plusDays(30)));
        purchasing.acceptProducts(1);

        assertThat(inventory.item(1).availableQuantity(today)).isEqualByComparingTo(before.add(new BigDecimal("10")));
        assertThatThrownBy(() -> purchasing.acceptProducts(1)).isInstanceOf(DomainException.class);
        assertThat(inventory.receiveStock("DLV-1-1", 1, new BigDecimal("10"), today.plusDays(6))).isFalse();
        assertThat(inventory.item(1).availableQuantity(today)).isEqualByComparingTo(before.add(new BigDecimal("10")));
    }

    @Test
    void consumptionOverStockIsRolledBack() {
        LocalDate today = clock.today();
        BigDecimal available = inventory.item(3).availableQuantity(today);

        assertThatThrownBy(() -> inventory.consume(3, available.add(BigDecimal.ONE))).isInstanceOf(DomainException.class);
        assertThat(inventory.item(3).availableQuantity(today)).isEqualByComparingTo(available);
    }

    @Test
    void supplierFailureRollsBackSending() {
        long orderId = purchasing.createSupplyOrder(2);
        purchasing.addLine(orderId, 3, new BigDecimal("5"));
        supplierSimulator.failNextSend();

        assertThatThrownBy(() -> purchasing.sendSupplyOrder(orderId)).isInstanceOf(DomainException.class);
        assertThat(purchasing.order(orderId).getStatus()).isEqualTo(SupplyOrderStatus.DRAFT);
        assertThat(purchasing.deliveryOfOrder(orderId)).isEmpty();

        purchasing.sendSupplyOrder(orderId);
        assertThat(purchasing.order(orderId).getStatus()).isEqualTo(SupplyOrderStatus.SENT);
    }

    @Test
    void completedOrderReachesClickHouseOnce() {
        relay.processPending(); // демо-данные
        LocalDate today = clock.today();
        CompletedOrdersStats before = statsQuery.handle(today.minusDays(30), today);

        long id = orders.createDraft();
        orders.addItem(id, 1, 2);
        orders.place(id);
        orders.startCooking(id);
        orders.markDishPrepared(id, 1);
        orders.complete(id);

        Long pending = jdbc.queryForObject("select count(*) from outbox_events where processed_at is null", Long.class);
        assertThat(pending).isEqualTo(1);

        relay.processPending();
        CompletedOrdersStats after = statsQuery.handle(today.minusDays(30), today);
        assertThat(after.ordersCount()).isEqualTo(before.ordersCount() + 1);
        assertThat(after.totalAmount()).isEqualByComparingTo(before.totalAmount().add(new BigDecimal("580.00")));

        // повторная обработка всех сообщений не меняет итоги
        projection.reprocessAll();
        relay.processPending();
        CompletedOrdersStats again = statsQuery.handle(today.minusDays(30), today);
        assertThat(again.ordersCount()).isEqualTo(after.ordersCount());
        assertThat(again.totalAmount()).isEqualByComparingTo(after.totalAmount());

        // полная пересборка модели чтения даёт тот же результат
        projection.rebuild();
        relay.processPending();
        assertThat(statsQuery.handle(today.minusDays(30), today).ordersCount()).isEqualTo(after.ordersCount());
    }
}

package ru.fastfood.purchasing.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.fastfood.fakes.FakePurchasingCatalog;
import ru.fastfood.fakes.FakeSupplierGateway;
import ru.fastfood.fakes.InMemoryDeliveryRepository;
import ru.fastfood.fakes.InMemoryInventoryCountRepository;
import ru.fastfood.fakes.InMemoryStockItemRepository;
import ru.fastfood.fakes.InMemoryStockJournal;
import ru.fastfood.fakes.InMemorySupplyOrderRepository;
import ru.fastfood.fakes.TestClock;
import ru.fastfood.inventory.application.InventoryService;
import ru.fastfood.purchasing.domain.DeliveryStatus;
import ru.fastfood.purchasing.domain.SupplyOrderStatus;
import ru.fastfood.shared.DomainException;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static ru.fastfood.fakes.TestClock.TODAY;

/**
 * Взаимодействие Purchasing и Inventory без базы данных и Spring:
 * прикладные сервисы работают через порты, вместо адаптеров - реализации в памяти.
 * Это и проверка изоляции бизнес-логики, и заменяемости внешней системы поставщика.
 */
class PurchasingInventoryFlowTest {

    private final InMemoryStockItemRepository stock = new InMemoryStockItemRepository();
    private final InMemoryStockJournal journal = new InMemoryStockJournal();
    private final FakeSupplierGateway supplier = new FakeSupplierGateway();
    private final InMemoryDeliveryRepository deliveries = new InMemoryDeliveryRepository();
    private final InMemorySupplyOrderRepository orders = new InMemorySupplyOrderRepository();

    private InventoryService inventory;
    private PurchasingService purchasing;

    @BeforeEach
    void setUp() {
        stock.add(1, "Говяжий фарш", new BigDecimal("3"));
        stock.add(2, "Сыр", new BigDecimal("1"));
        inventory = new InventoryService(stock, new InMemoryInventoryCountRepository(), journal, TestClock.fixed());
        // вместо адаптера InventoryStockReceiver - прямой вызов сервиса склада
        purchasing = new PurchasingService(orders, deliveries, supplier, inventory::receiveStock,
                new FakePurchasingCatalog(), TestClock.fixed());
    }

    private long arrivedDelivery() {
        long orderId = purchasing.createSupplyOrder(1);
        purchasing.addLine(orderId, 1, new BigDecimal("10"));
        purchasing.addLine(orderId, 2, new BigDecimal("2"));
        long deliveryId = purchasing.sendSupplyOrder(orderId);
        purchasing.registerSupplierResponse(orderId, true);
        purchasing.registerDispatch(deliveryId);
        purchasing.registerArrival(deliveryId);
        return deliveryId;
    }

    @Test
    void acceptedDeliveryIsReceivedIntoStock() {
        long deliveryId = arrivedDelivery();
        purchasing.checkProducts(deliveryId, true, "", Map.of(1, TODAY.plusDays(5), 2, TODAY.plusDays(20)));

        purchasing.acceptProducts(deliveryId);

        assertThat(purchasing.delivery(deliveryId).getStatus()).isEqualTo(DeliveryStatus.ACCEPTED);
        assertThat(inventory.item(1).availableQuantity(TODAY)).isEqualByComparingTo("10");
        assertThat(inventory.item(2).availableQuantity(TODAY)).isEqualByComparingTo("2");
        assertThat(inventory.item(1).getBatches().getFirst().getSourceKey()).isEqualTo("DLV-" + deliveryId + "-1");
    }

    @Test
    void repeatedAcceptanceDoesNotDoubleStock() {
        long deliveryId = arrivedDelivery();
        purchasing.checkProducts(deliveryId, true, "", Map.of(1, TODAY.plusDays(5), 2, TODAY.plusDays(20)));
        purchasing.acceptProducts(deliveryId);

        assertThatThrownBy(() -> purchasing.acceptProducts(deliveryId)).isInstanceOf(DomainException.class);
        // повторная доставка той же строки на склад (например, повтор сообщения) тоже игнорируется
        boolean again = inventory.receiveStock("DLV-" + deliveryId + "-1", 1, new BigDecimal("10"), TODAY.plusDays(5));

        assertThat(again).isFalse();
        assertThat(inventory.item(1).availableQuantity(TODAY)).isEqualByComparingTo("10");
    }

    @Test
    void negativeCheckLeadsToReturnAndStockUnchanged() {
        long deliveryId = arrivedDelivery();
        purchasing.checkProducts(deliveryId, false, "Нарушен температурный режим", Map.of());

        assertThatThrownBy(() -> purchasing.acceptProducts(deliveryId)).isInstanceOf(DomainException.class);
        purchasing.rejectProducts(deliveryId);
        purchasing.requestReturn(deliveryId);
        purchasing.confirmReturn(deliveryId);

        assertThat(purchasing.delivery(deliveryId).getStatus()).isEqualTo(DeliveryStatus.RETURNED);
        assertThat(supplier.returnRequests).containsExactly(deliveryId);
        assertThat(inventory.item(1).totalQuantity()).isEqualByComparingTo("0");
    }

    @Test
    void supplierRejectionCancelsExpectedDelivery() {
        long orderId = purchasing.createSupplyOrder(1);
        purchasing.addLine(orderId, 1, new BigDecimal("10"));
        long deliveryId = purchasing.sendSupplyOrder(orderId);

        purchasing.registerSupplierResponse(orderId, false);

        assertThat(purchasing.order(orderId).getStatus()).isEqualTo(SupplyOrderStatus.REJECTED);
        assertThat(purchasing.delivery(deliveryId).getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
    }

    @Test
    void failedSendKeepsDraftAndCanBeRetried() {
        long orderId = purchasing.createSupplyOrder(1);
        purchasing.addLine(orderId, 1, new BigDecimal("10"));
        supplier.unavailable = true;

        assertThatThrownBy(() -> purchasing.sendSupplyOrder(orderId)).isInstanceOf(DomainException.class);
        assertThat(purchasing.order(orderId).getStatus()).isEqualTo(SupplyOrderStatus.DRAFT);
        assertThat(purchasing.deliveryOfOrder(orderId)).isEmpty();

        supplier.unavailable = false;
        purchasing.sendSupplyOrder(orderId);
        assertThat(purchasing.order(orderId).getStatus()).isEqualTo(SupplyOrderStatus.SENT);
        assertThat(supplier.sentOrders).containsExactly(orderId);
    }

    @Test
    void shortageLeadsToManagerDecisionDraft() {
        long deliveryId = arrivedDelivery();
        purchasing.checkProducts(deliveryId, true, "", Map.of(1, TODAY.plusDays(5), 2, TODAY.plusDays(20)));
        purchasing.acceptProducts(deliveryId);

        inventory.consume(1, new BigDecimal("8")); // 2 кг < порога 3 кг

        assertThat(inventory.shortages()).extracting(s -> s.getProductId()).containsExactly(1L);
        assertThat(inventory.criticalEvents()).hasSize(1);

        long draftId = purchasing.createSupplyOrderForShortage(1, 1, new BigDecimal("15"));
        assertThat(purchasing.order(draftId).getStatus()).isEqualTo(SupplyOrderStatus.DRAFT);
        assertThat(purchasing.order(draftId).getLines()).hasSize(1);
    }
}

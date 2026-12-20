package ru.fastfood.purchasing.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.fastfood.purchasing.application.port.DeliveryRepository;
import ru.fastfood.purchasing.application.port.PurchasingCatalog;
import ru.fastfood.purchasing.application.port.PurchasingCatalog.ProductInfo;
import ru.fastfood.purchasing.application.port.PurchasingCatalog.SupplierInfo;
import ru.fastfood.purchasing.application.port.StockReceiver;
import ru.fastfood.purchasing.application.port.SupplierGateway;
import ru.fastfood.purchasing.application.port.SupplyOrderRepository;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.DeliveryLine;
import ru.fastfood.purchasing.domain.ProductsAccepted;
import ru.fastfood.purchasing.domain.SupplyOrder;
import ru.fastfood.shared.DomainEvent;
import ru.fastfood.shared.DomainException;
import ru.fastfood.shared.RestaurantClock;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Прикладной сервис контекста Purchasing: по одному методу на команду модели.
 * Каждый метод - одна транзакция PostgreSQL.
 */
@Service
@Transactional
public class PurchasingService {

    private final SupplyOrderRepository orders;
    private final DeliveryRepository deliveries;
    private final SupplierGateway supplierGateway;
    private final StockReceiver stockReceiver;
    private final PurchasingCatalog catalog;
    private final RestaurantClock clock;

    public PurchasingService(SupplyOrderRepository orders, DeliveryRepository deliveries,
                             SupplierGateway supplierGateway, StockReceiver stockReceiver,
                             PurchasingCatalog catalog, RestaurantClock clock) {
        this.orders = orders;
        this.deliveries = deliveries;
        this.supplierGateway = supplierGateway;
        this.stockReceiver = stockReceiver;
        this.catalog = catalog;
        this.clock = clock;
    }

    // ---------- заказ поставщику ----------

    public long createSupplyOrder(long supplierId) {
        SupplierInfo supplier = catalog.supplier(supplierId)
                .orElseThrow(() -> new DomainException("Поставщик не найден: " + supplierId));
        SupplyOrder order = SupplyOrder.create(orders.nextId(), supplier.id(), supplier.name(), clock.now());
        orders.save(order);
        return order.getId();
    }

    public void addLine(long orderId, long productId, BigDecimal quantity) {
        SupplyOrder order = loadOrder(orderId);
        ProductInfo product = catalog.product(productId)
                .orElseThrow(() -> new DomainException("Продукт не найден: " + productId));
        order.addLine(product.id(), product.name(), quantity, product.unit());
        orders.save(order);
    }

    public void removeLine(long orderId, long productId) {
        SupplyOrder order = loadOrder(orderId);
        order.removeLine(productId);
        orders.save(order);
    }

    /**
     * Решение менеджера о закупке при дефиците: черновик с одной строкой.
     */
    public long createSupplyOrderForShortage(long supplierId, long productId, BigDecimal quantity) {
        long id = createSupplyOrder(supplierId);
        addLine(id, productId, quantity);
        return id;
    }

    /**
     * SendSupplyOrder. Если система поставщика недоступна, исключение откатывает транзакцию
     * и заказ остаётся в DRAFT - его можно отправить повторно с тем же номером.
     */
    public long sendSupplyOrder(long orderId) {
        SupplyOrder order = loadOrder(orderId);
        order.send();
        supplierGateway.sendOrder(order);
        orders.save(order);

        // правило "после отправки создать ожидание поставки"
        Delivery delivery = Delivery.expect(deliveries.nextId(), order);
        deliveries.save(delivery);
        return delivery.getId();
    }

    /** RegisterSupplierResponse: подтверждение или отказ. */
    public void registerSupplierResponse(long orderId, boolean confirmed) {
        SupplyOrder order = loadOrder(orderId);
        if (confirmed) {
            order.confirm();
            orders.save(order);
            return;
        }
        order.reject();
        orders.save(order);
        // правило "при отказе отменить ожидание"
        deliveries.findBySupplyOrderId(orderId).ifPresent(delivery -> {
            Delivery locked = loadDelivery(delivery.getId());
            locked.cancel();
            deliveries.save(locked);
        });
    }

    // ---------- поставка ----------

    public void registerDispatch(long deliveryId) {
        Delivery delivery = loadDelivery(deliveryId);
        SupplyOrder order = loadOrder(delivery.getSupplyOrderId());
        delivery.registerDispatch(order.isConfirmed());
        deliveries.save(delivery);
    }

    public void registerArrival(long deliveryId) {
        Delivery delivery = loadDelivery(deliveryId);
        delivery.registerArrival();
        deliveries.save(delivery);
    }

    public void checkProducts(long deliveryId, boolean passed, String comment, Map<Integer, LocalDate> expiryDates) {
        Delivery delivery = loadDelivery(deliveryId);
        delivery.checkProducts(passed, comment, expiryDates, clock.today());
        deliveries.save(delivery);
    }

    /**
     * AcceptProducts + правило оприходования -> ReceiveStock в Inventory.
     * Приёмка и оприходование выполняются в одной транзакции: либо оба результата, либо ни одного.
     */
    public void acceptProducts(long deliveryId) {
        Delivery delivery = loadDelivery(deliveryId);
        delivery.accept();
        deliveries.save(delivery);

        for (DomainEvent event : delivery.pullEvents()) {
            if (event instanceof ProductsAccepted accepted) {
                for (DeliveryLine line : accepted.lines()) {
                    stockReceiver.receive(
                            ProductsAccepted.sourceKey(accepted.deliveryId(), line.lineNo()),
                            line.productId(), line.quantity(), line.expiryDate());
                }
            }
        }
    }

    public void rejectProducts(long deliveryId) {
        Delivery delivery = loadDelivery(deliveryId);
        delivery.reject();
        deliveries.save(delivery);
    }

    public void requestReturn(long deliveryId) {
        Delivery delivery = loadDelivery(deliveryId);
        delivery.requestReturn();
        supplierGateway.requestReturn(delivery);
        deliveries.save(delivery);
    }

    public void confirmReturn(long deliveryId) {
        Delivery delivery = loadDelivery(deliveryId);
        delivery.confirmReturn();
        deliveries.save(delivery);
    }

    // ---------- чтение для интерфейса ----------

    @Transactional(readOnly = true)
    public List<SupplyOrder> allOrders() {
        return orders.findAll();
    }

    @Transactional(readOnly = true)
    public List<Delivery> allDeliveries() {
        return deliveries.findAll();
    }

    @Transactional(readOnly = true)
    public SupplyOrder order(long id) {
        return loadOrder(id);
    }

    @Transactional(readOnly = true)
    public Delivery delivery(long id) {
        return loadDelivery(id);
    }

    @Transactional(readOnly = true)
    public Optional<Delivery> deliveryOfOrder(long orderId) {
        return deliveries.findBySupplyOrderId(orderId);
    }

    @Transactional(readOnly = true)
    public List<SupplierInfo> suppliers() {
        return catalog.suppliers();
    }

    @Transactional(readOnly = true)
    public List<ProductInfo> products() {
        return catalog.products();
    }

    private SupplyOrder loadOrder(long id) {
        return orders.findById(id).orElseThrow(() -> new DomainException("Заказ поставщику не найден: " + id));
    }

    private Delivery loadDelivery(long id) {
        return deliveries.findById(id).orElseThrow(() -> new DomainException("Поставка не найдена: " + id));
    }
}

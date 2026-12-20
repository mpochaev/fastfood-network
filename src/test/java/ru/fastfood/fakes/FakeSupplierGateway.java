package ru.fastfood.fakes;

import ru.fastfood.purchasing.application.port.SupplierGateway;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.SupplyOrder;
import ru.fastfood.shared.DomainException;

import java.util.ArrayList;
import java.util.List;

/**
 * Подменная реализация внешней системы поставщика для тестов.
 */
public class FakeSupplierGateway implements SupplierGateway {

    public final List<Long> sentOrders = new ArrayList<>();
    public final List<Long> returnRequests = new ArrayList<>();
    public boolean unavailable;

    @Override
    public void sendOrder(SupplyOrder order) {
        if (unavailable) {
            throw new DomainException("Система поставщика недоступна");
        }
        sentOrders.add(order.getId());
    }

    @Override
    public void requestReturn(Delivery delivery) {
        returnRequests.add(delivery.getId());
    }
}

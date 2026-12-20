package ru.fastfood.purchasing.application.port;

import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.SupplyOrder;

/**
 * Внешняя система поставщика. В курсовом проекте реализована имитатором.
 * Ключ идемпотентности отправки - номер заказа: повторная отправка того же заказа не создаёт второй заказ у поставщика.
 */
public interface SupplierGateway {

    void sendOrder(SupplyOrder order);

    void requestReturn(Delivery delivery);
}

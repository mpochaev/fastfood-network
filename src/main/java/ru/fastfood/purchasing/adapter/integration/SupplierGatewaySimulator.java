package ru.fastfood.purchasing.adapter.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.fastfood.purchasing.application.port.SupplierGateway;
import ru.fastfood.purchasing.domain.Delivery;
import ru.fastfood.purchasing.domain.SupplyOrder;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Имитатор системы поставщика. Запоминает отправленные заказы по ключу идемпотентности
 * и при повторной отправке не создаёт второй заказ. Ответ поставщика вводит менеджер в интерфейсе.
 * Флаг failNext позволяет показать сбой отправки на защите.
 */
@Component
public class SupplierGatewaySimulator implements SupplierGateway {

    private static final Logger log = LoggerFactory.getLogger(SupplierGatewaySimulator.class);

    private final Set<String> receivedOrders = ConcurrentHashMap.newKeySet();
    private volatile boolean failNext;

    @Override
    public void sendOrder(SupplyOrder order) {
        if (failNext) {
            failNext = false;
            throw new SupplierUnavailableException("Система поставщика не ответила, заказ не отправлен - повторите отправку");
        }
        String key = "SO-" + order.getId();
        if (receivedOrders.add(key)) {
            log.info("Поставщик {} получил заказ {} ({} строк)", order.getSupplierName(), key, order.getLines().size());
        } else {
            log.info("Повторная отправка заказа {} - поставщик уже его получил", key);
        }
    }

    @Override
    public void requestReturn(Delivery delivery) {
        log.info("Поставщику отправлена заявка на забор отклонённой поставки {}", delivery.getId());
    }

    public void failNextSend() {
        failNext = true;
    }

    public boolean isFailNext() {
        return failNext;
    }
}

package ru.fastfood.purchasing.domain;

import ru.fastfood.shared.DomainEvent;

import java.util.List;

/**
 * Поставка принята целиком. По правилу оприходования каждая строка становится ReceiveStock в Inventory.
 */
public record ProductsAccepted(long deliveryId, List<DeliveryLine> lines) implements DomainEvent {

    /** Ключ строки поставки: повторная обработка строки не должна создавать повторное поступление. */
    public static String sourceKey(long deliveryId, int lineNo) {
        return "DLV-" + deliveryId + "-" + lineNo;
    }
}

package ru.fastfood.shared.outbox;

/**
 * Запись события в таблицу outbox в той же транзакции, что и изменение агрегата.
 */
public interface Outbox {

    void add(String eventType, String aggregateId, String payloadJson);
}

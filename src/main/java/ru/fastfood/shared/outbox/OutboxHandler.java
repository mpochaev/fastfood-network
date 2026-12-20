package ru.fastfood.shared.outbox;

/**
 * Обработчик сообщений outbox одного типа.
 */
public interface OutboxHandler {

    String eventType();

    void handle(String payloadJson);
}

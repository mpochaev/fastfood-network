package ru.fastfood.shared.outbox;

import java.util.List;
import java.util.Optional;

/**
 * Чтение и отметки outbox для ретранслятора.
 */
public interface OutboxStore extends Outbox {

    List<OutboxMessage> findPending(int limit);

    void markProcessed(long id);

    void markFailed(long id, String error);

    /** Снять отметки обработки со всех сообщений (повторная обработка). */
    int resetAll();

    long countPending();

    Optional<OutboxMessage> lastFailed();

    List<OutboxMessage> findLast(int limit);
}

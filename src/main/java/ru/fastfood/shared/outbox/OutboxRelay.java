package ru.fastfood.shared.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ретранслятор outbox: периодически забирает необработанные сообщения и передаёт их обработчикам.
 * Доставка "хотя бы один раз": если сообщение обработано, но отметка не сохранилась,
 * оно придёт ещё раз, поэтому обработчики обязаны быть идемпотентными.
 * При ошибке сообщение остаётся необработанным и повторяется на следующем цикле.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH_SIZE = 100;

    private final OutboxStore store;
    private final Map<String, OutboxHandler> handlers = new HashMap<>();

    public OutboxRelay(OutboxStore store, List<OutboxHandler> handlers) {
        this.store = store;
        for (OutboxHandler handler : handlers) {
            this.handlers.put(handler.eventType(), handler);
        }
    }

    @Scheduled(fixedDelayString = "${fastfood.outbox.poll-ms:5000}")
    public void scheduledRun() {
        processPending();
    }

    /**
     * @return сколько сообщений обработано за проход
     */
    public synchronized int processPending() {
        int processed = 0;
        for (OutboxMessage message : store.findPending(BATCH_SIZE)) {
            OutboxHandler handler = handlers.get(message.eventType());
            if (handler == null) {
                store.markFailed(message.id(), "Нет обработчика для " + message.eventType());
                continue;
            }
            try {
                handler.handle(message.payload());
                store.markProcessed(message.id());
                processed++;
            } catch (RuntimeException e) {
                // Аналитика недоступна: оставляем сообщение и остальные до следующего цикла
                store.markFailed(message.id(), e.getMessage());
                log.warn("Сообщение outbox {} не обработано: {}", message.id(), e.getMessage());
                break;
            }
        }
        return processed;
    }
}

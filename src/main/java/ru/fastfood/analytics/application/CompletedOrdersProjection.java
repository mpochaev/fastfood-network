package ru.fastfood.analytics.application;

import org.springframework.stereotype.Service;
import ru.fastfood.analytics.application.port.CompletedOrdersReadModel;
import ru.fastfood.shared.RestaurantClock;
import ru.fastfood.shared.outbox.OutboxStore;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Обработчик обновления модели чтения (сторона чтения CQRS).
 * Получает факт CustomerOrderCompleted и записывает строку в ClickHouse.
 */
@Service
public class CompletedOrdersProjection {

    private final CompletedOrdersReadModel readModel;
    private final OutboxStore outbox;
    private final RestaurantClock clock;

    public CompletedOrdersProjection(CompletedOrdersReadModel readModel, OutboxStore outbox, RestaurantClock clock) {
        this.readModel = readModel;
        this.outbox = outbox;
        this.clock = clock;
    }

    public void onOrderCompleted(long orderId, Instant completedAt, BigDecimal total) {
        readModel.save(new CompletedOrderRow(orderId, completedAt, clock.dateOf(completedAt), total));
    }

    /** Повторная обработка всех фактов выдачи. Итоги не должны измениться. */
    public int reprocessAll() {
        return outbox.resetAll();
    }

    /** Полное восстановление модели чтения: очистить ClickHouse и заново применить все факты из outbox. */
    public int rebuild() {
        readModel.clear();
        return outbox.resetAll();
    }
}

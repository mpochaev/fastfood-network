package ru.fastfood.shared.outbox;

import java.time.Instant;

public record OutboxMessage(long id,
                            String eventType,
                            String aggregateId,
                            String payload,
                            Instant createdAt,
                            Instant processedAt,
                            int attempts,
                            String lastError) {
}

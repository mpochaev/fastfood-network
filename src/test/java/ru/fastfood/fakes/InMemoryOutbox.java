package ru.fastfood.fakes;

import ru.fastfood.shared.outbox.OutboxMessage;
import ru.fastfood.shared.outbox.OutboxStore;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InMemoryOutbox implements OutboxStore {

    public final List<OutboxMessage> messages = new ArrayList<>();

    @Override
    public void add(String eventType, String aggregateId, String payloadJson) {
        messages.add(new OutboxMessage(messages.size() + 1, eventType, aggregateId, payloadJson, Instant.now(), null, 0, null));
    }

    @Override
    public List<OutboxMessage> findPending(int limit) {
        return messages.stream().filter(m -> m.processedAt() == null).limit(limit).toList();
    }

    @Override
    public void markProcessed(long id) {
        replace(id, m -> new OutboxMessage(m.id(), m.eventType(), m.aggregateId(), m.payload(), m.createdAt(), Instant.now(), m.attempts() + 1, null));
    }

    @Override
    public void markFailed(long id, String error) {
        replace(id, m -> new OutboxMessage(m.id(), m.eventType(), m.aggregateId(), m.payload(), m.createdAt(), null, m.attempts() + 1, error));
    }

    @Override
    public int resetAll() {
        int count = 0;
        for (OutboxMessage m : List.copyOf(messages)) {
            if (m.processedAt() != null) {
                replace(m.id(), x -> new OutboxMessage(x.id(), x.eventType(), x.aggregateId(), x.payload(), x.createdAt(), null, x.attempts(), null));
                count++;
            }
        }
        return count;
    }

    @Override
    public long countPending() {
        return messages.stream().filter(m -> m.processedAt() == null).count();
    }

    @Override
    public Optional<OutboxMessage> lastFailed() {
        return messages.stream().filter(m -> m.processedAt() == null && m.lastError() != null).findFirst();
    }

    @Override
    public List<OutboxMessage> findLast(int limit) {
        return messages.stream().limit(limit).toList();
    }

    private void replace(long id, java.util.function.UnaryOperator<OutboxMessage> change) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).id() == id) {
                messages.set(i, change.apply(messages.get(i)));
            }
        }
    }
}

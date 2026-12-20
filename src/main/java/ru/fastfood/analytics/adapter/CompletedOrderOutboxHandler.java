package ru.fastfood.analytics.adapter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import ru.fastfood.analytics.application.CompletedOrdersProjection;
import ru.fastfood.shared.outbox.OutboxHandler;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Связывает outbox и проекцию: разбирает сообщение CustomerOrderCompleted.
 */
@Component
public class CompletedOrderOutboxHandler implements OutboxHandler {

    private final CompletedOrdersProjection projection;
    private final ObjectMapper json = new ObjectMapper();

    public CompletedOrderOutboxHandler(CompletedOrdersProjection projection) {
        this.projection = projection;
    }

    @Override
    public String eventType() {
        return "CustomerOrderCompleted";
    }

    @Override
    public void handle(String payloadJson) {
        try {
            JsonNode node = json.readTree(payloadJson);
            projection.onOrderCompleted(
                    node.get("orderId").asLong(),
                    Instant.parse(node.get("completedAt").asText()),
                    new BigDecimal(node.get("total").asText()));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Некорректное сообщение outbox: " + payloadJson, e);
        }
    }
}

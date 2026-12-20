package ru.fastfood.fakes;

import ru.fastfood.orders.application.port.OrderHistory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class InMemoryOrderHistory implements OrderHistory {

    private record Row(long orderId, Entry entry) {
    }

    private final List<Row> rows = new ArrayList<>();

    @Override
    public void record(long orderId, String status, String description) {
        rows.add(new Row(orderId, new Entry(Instant.now(), status, description)));
    }

    @Override
    public List<Entry> findByOrder(long orderId) {
        return rows.stream().filter(r -> r.orderId() == orderId).map(Row::entry).toList();
    }
}

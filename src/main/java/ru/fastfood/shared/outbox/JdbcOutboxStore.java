package ru.fastfood.shared.outbox;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcOutboxStore implements OutboxStore {

    private static final RowMapper<OutboxMessage> MAPPER = (rs, i) -> new OutboxMessage(
            rs.getLong("id"),
            rs.getString("event_type"),
            rs.getString("aggregate_id"),
            rs.getString("payload"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("processed_at") == null ? null : rs.getTimestamp("processed_at").toInstant(),
            rs.getInt("attempts"),
            rs.getString("last_error"));

    private final JdbcTemplate jdbc;

    public JdbcOutboxStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(String eventType, String aggregateId, String payloadJson) {
        jdbc.update("insert into outbox_events(event_type, aggregate_id, payload) values (?, ?, ?)",
                eventType, aggregateId, payloadJson);
    }

    @Override
    public List<OutboxMessage> findPending(int limit) {
        return jdbc.query("select * from outbox_events where processed_at is null order by id limit ?", MAPPER, limit);
    }

    @Override
    public void markProcessed(long id) {
        jdbc.update("update outbox_events set processed_at = now(), attempts = attempts + 1, last_error = null where id = ?", id);
    }

    @Override
    public void markFailed(long id, String error) {
        jdbc.update("update outbox_events set attempts = attempts + 1, last_error = ? where id = ?", error, id);
    }

    @Override
    public int resetAll() {
        return jdbc.update("update outbox_events set processed_at = null where processed_at is not null");
    }

    @Override
    public long countPending() {
        Long count = jdbc.queryForObject("select count(*) from outbox_events where processed_at is null", Long.class);
        return count == null ? 0 : count;
    }

    @Override
    public Optional<OutboxMessage> lastFailed() {
        return jdbc.query("select * from outbox_events where processed_at is null and last_error is not null order by id limit 1", MAPPER)
                .stream().findFirst();
    }

    @Override
    public List<OutboxMessage> findLast(int limit) {
        return jdbc.query("select * from outbox_events order by id desc limit ?", MAPPER, limit);
    }
}

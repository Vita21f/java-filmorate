package ru.yandex.practicum.filmorate.storage.feed;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.FeedEvent;
import ru.yandex.practicum.filmorate.model.FeedEvent.EventType;
import ru.yandex.practicum.filmorate.model.FeedEvent.Operation;

import java.util.List;

@Repository
public class FeedDbStorage {

    private final JdbcTemplate jdbc;

    public FeedDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(long userId, EventType eventType, Operation operation, long entityId) {
        String sql = """
                INSERT INTO feed_events (user_id, occurred_at, event_type, operation, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """;

        jdbc.update(sql, userId, System.currentTimeMillis(),
                eventType.name(), operation.name(), entityId);
    }

    public List<FeedEvent> findByUserId(long userId) {
        String sql = """
                SELECT event_id, occurred_at, user_id, event_type, operation, entity_id
                FROM feed_events
                WHERE user_id = ?
                ORDER BY occurred_at ASC, event_id ASC
                """;

        return jdbc.query(sql, (rs, rowNum) -> new FeedEvent(
                rs.getLong("event_id"),
                rs.getLong("occurred_at"),
                rs.getLong("user_id"),
                EventType.valueOf(rs.getString("event_type")),
                Operation.valueOf(rs.getString("operation")),
                rs.getLong("entity_id")
        ), userId);
    }
}
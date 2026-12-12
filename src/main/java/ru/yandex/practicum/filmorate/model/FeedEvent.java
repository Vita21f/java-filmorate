package ru.yandex.practicum.filmorate.model;

public record FeedEvent(
        long eventId,
        long timestamp,
        long userId,
        EventType eventType,
        Operation operation,
        long entityId
) {
    public enum EventType {
        FRIEND, REVIEW, LIKE
    }

    public enum Operation {
        ADD, UPDATE, REMOVE
    }
}
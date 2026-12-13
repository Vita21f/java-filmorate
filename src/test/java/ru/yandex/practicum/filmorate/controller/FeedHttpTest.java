package ru.yandex.practicum.filmorate.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FeedHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldReturnEightUserActionsInOrder() throws Exception {
        long userId = createUser("feed-author");
        long friendId = createUser("feed-friend");
        long filmId = createFilm();

        assertEquals(0, getFeed(userId).size());

        // Дружба: повторные запросы не должны добавлять события
        String friendshipUrl = "/users/" + userId + "/friends/" + friendId;

        mockMvc.perform(put(friendshipUrl)).andExpect(status().isOk());
        mockMvc.perform(put(friendshipUrl)).andExpect(status().isOk());
        mockMvc.perform(delete(friendshipUrl)).andExpect(status().isOk());
        mockMvc.perform(delete(friendshipUrl)).andExpect(status().isOk());

        // Отзыв: при обновлении намеренно не передаём userId
        long reviewId = create("/reviews", Map.of(
                "userId", userId,
                "filmId", filmId,
                "content", "Первый текст отзыва",
                "isPositive", false
        ), "reviewId");

        mockMvc.perform(put("/reviews")
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(Map.of(
                                "reviewId", reviewId,
                                "content", "Обновлённый текст",
                                "isPositive", true
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/reviews/{id}", reviewId))
                .andExpect(status().isOk());

        // Каждый PUT создаёт событие, DELETE - только при удалении лайка
        String likeUrl = "/films/" + filmId + "/like/" + userId;

        mockMvc.perform(put(likeUrl)).andExpect(status().isOk());
        mockMvc.perform(put(likeUrl)).andExpect(status().isOk());
        mockMvc.perform(delete(likeUrl)).andExpect(status().isOk());
        mockMvc.perform(delete(likeUrl)).andExpect(status().isOk());

        JsonNode events = getFeed(userId);
        assertTrue(events.isArray());
        assertEquals(8, events.size());

        assertEvent(events.get(0), userId, "FRIEND", "ADD", friendId);
        assertEvent(events.get(1), userId, "FRIEND", "REMOVE", friendId);
        assertEvent(events.get(2), userId, "REVIEW", "ADD", reviewId);
        assertEvent(events.get(3), userId, "REVIEW", "UPDATE", reviewId);
        assertEvent(events.get(4), userId, "REVIEW", "REMOVE", reviewId);
        assertEvent(events.get(5), userId, "LIKE", "ADD", filmId);
        assertEvent(events.get(6), userId, "LIKE", "ADD", filmId);
        assertEvent(events.get(7), userId, "LIKE", "REMOVE", filmId);
        Set<Long> eventIds = new HashSet<>();
        long previousTime = 0;

        for (JsonNode event : events) {
            long timestamp = event.get("timestamp").asLong();
            assertTrue(timestamp > 1670590017281L);
            assertTrue(timestamp >= previousTime);
            assertTrue(eventIds.add(event.get("eventId").asLong()));
            previousTime = timestamp;
        }

        // Друг сам ничего не делал - его лента остаётся пустой
        assertEquals(0, getFeed(friendId).size());
    }

    @Test
    void shouldReturn404ForUnknownUser() throws Exception {
        mockMvc.perform(get("/users/999999/feed"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn400ForZeroUserId() throws Exception {
        mockMvc.perform(get("/users/0/feed"))
                .andExpect(status().isBadRequest());
    }

    private void assertEvent(JsonNode event, long userId, String eventType,
                             String operation, long entityId) {
        assertEquals(userId, event.get("userId").asLong());
        assertEquals(eventType, event.get("eventType").asText());
        assertEquals(operation, event.get("operation").asText());
        assertEquals(entityId, event.get("entityId").asLong());
    }

    private long createUser(String login) throws Exception {
        return create("/users", Map.of(
                "login", login,
                "email", login + "@example.org",
                "birthday", "1990-01-01"
        ), "id");
    }

    private long createFilm() throws Exception {
        return create("/films", Map.of(
                "name", "Фильм для проверки ленты",
                "description", "Тестовый фильм",
                "releaseDate", "2000-01-01",
                "duration", 90,
                "mpa", Map.of("id", 1)
        ), "id");
    }

    private long create(String url, Map<String, ?> body, String idField) throws Exception {
        byte[] response = mockMvc.perform(post(url)
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(body)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        return objectMapper.readTree(response).get(idField).asLong();
    }

    private JsonNode getFeed(long userId) throws Exception {
        byte[] response = mockMvc.perform(get("/users/{id}/feed", userId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        return objectMapper.readTree(response);
    }
}
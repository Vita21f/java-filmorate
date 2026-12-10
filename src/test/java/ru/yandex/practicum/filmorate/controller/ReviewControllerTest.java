package ru.yandex.practicum.filmorate.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.sql.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    private Long userId;
    private Long voterId;
    private Long filmId;

    @BeforeEach
    void setUp() {
        userId = createUser("author");
        voterId = createUser("voter");
        filmId = createFilm("Тестовый фильм");
    }

    @Test
    void shouldCreateReviewWithZeroUseful() throws Exception {
        long reviewId = createReview("Хороший фильм", true);

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewId").value(reviewId))
                .andExpect(jsonPath("$.content").value("Хороший фильм"))
                .andExpect(jsonPath("$.isPositive").value(true))
                .andExpect(jsonPath("$.useful").value(0));
    }

    @Test
    void shouldNotCountDuplicateLikes() throws Exception {
        long reviewId = createReview("Отличный фильм", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.useful").value(1));
    }

    @Test
    void shouldChangeLikeToDislikeAndRemoveIt() throws Exception {
        long reviewId = createReview("Неплохой фильм", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(put("/reviews/{id}/dislike/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(jsonPath("$.useful").value(-1));

        mockMvc.perform(delete("/reviews/{id}/dislike/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(jsonPath("$.useful").value(0));
    }

    @Test
    void shouldReturnReviewsOrderedByUseful() throws Exception {
        long first = createReview("Первый отзыв", true);
        long second = createReview("Второй отзыв", false);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        second, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews")
                        .param("filmId", filmId.toString())
                        .param("count", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reviewId").value(second))
                .andExpect(jsonPath("$[1].reviewId").value(first));
    }

    @Test
    void shouldDeleteReviewAndItsRatings() throws Exception {
        long reviewId = createReview("Удаляемый отзыв", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/reviews/{id}", reviewId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(status().isNotFound());

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM review_ratings WHERE review_id = ?",
                Integer.class,
                reviewId
        );

        org.junit.jupiter.api.Assertions.assertEquals(0, count);
    }

    @Test
    void shouldRejectEmptyContent() throws Exception {
        String json = """
                \s{
                    "content": "",
                    "isPositive": true,
                    "userId": %d,
                    "filmId": %d
                }
                """.formatted(userId, filmId);

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ invalid json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldDeleteReviewsWhenAuthorIsDeleted() throws Exception {
        long reviewId = createReview("Отзыв пользователя", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/users/{id}", userId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(status().isNotFound());

        Integer ratingsCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM review_ratings WHERE review_id = ?",
                Integer.class,
                reviewId
        );

        org.junit.jupiter.api.Assertions.assertEquals(0, ratingsCount);
    }

    @Test
    void shouldDeleteReviewsWhenFilmIsDeleted() throws Exception {
        long reviewId = createReview("Отзыв на фильм", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/films/{id}", filmId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(status().isNotFound());

        Integer ratingsCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM review_ratings WHERE review_id = ?",
                Integer.class,
                reviewId
        );

        org.junit.jupiter.api.Assertions.assertEquals(0, ratingsCount);
    }

    @Test
    void shouldRejectNonNumericCount() throws Exception {
        mockMvc.perform(get("/reviews")
                        .param("count", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNonNumericFilmId() throws Exception {
        mockMvc.perform(get("/reviews")
                        .param("filmId", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn404ForNegativeUserId() throws Exception {
        String json = objectMapper.writeValueAsString(Map.of(
                "content", "Тестовый отзыв",
                "isPositive", false,
                "userId", -1,
                "filmId", filmId
        ));

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn404ForNegativeFilmId() throws Exception {
        String json = objectMapper.writeValueAsString(Map.of(
                "content", "Тестовый отзыв",
                "isPositive", false,
                "userId", userId,
                "filmId", -1
        ));

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldUpdateReviewAndPreserveUseful() throws Exception {
        long reviewId = createReview("Старый текст", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        String json = """
            \s{
                "reviewId": %d,
                "content": "Новый текст",
                "isPositive": false
            }
            """.formatted(reviewId);

        mockMvc.perform(put("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Новый текст"))
                .andExpect(jsonPath("$.isPositive").value(false))
                .andExpect(jsonPath("$.useful").value(1));
    }

    @Test
    void shouldAcceptNegativeReview() throws Exception {
        long reviewId = createReview("Плохой фильм", false);

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isPositive").value(false))
                .andExpect(jsonPath("$.useful").value(0));
    }

    @Test
    void shouldRejectReviewWithoutIsPositive() throws Exception {
        String json = """
            \s{
                "content": "Отзыв без типа",
                "userId": %d,
                "filmId": %d
            }
            """.formatted(userId, filmId);

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectReviewWithNonexistentUser() throws Exception {
        String json = """
            \s{
                "content": "Тестовый отзыв",
                "isPositive": true,
                "userId": 999999,
                "filmId": %d
            }
            """.formatted(filmId);

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectReviewWithNonexistentFilm() throws Exception {
        String json = """
            \s{
                "content": "Тестовый отзыв",
                "isPositive": true,
                "userId": %d,
                "filmId": 999999
            }
            """.formatted(userId);

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectInvalidCount() throws Exception {
        mockMvc.perform(get("/reviews")
                        .param("count", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundForMissingReview() throws Exception {
        mockMvc.perform(get("/reviews/{id}", 999999))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnEmptyListForFilmWithoutReviews() throws Exception {
        Long anotherFilmId = createFilm("Фильм без отзывов");

        createReview("Отзыв первого фильма", true);

        mockMvc.perform(get("/reviews")
                        .param("filmId", anotherFilmId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shouldRejectNegativeReviewId() throws Exception {
        mockMvc.perform(get("/reviews/{id}", -1))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNegativeVoterId() throws Exception {
        long reviewId = createReview("Хороший фильм", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, -1))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectZeroReviewIdOnDelete() throws Exception {
        mockMvc.perform(delete("/reviews/{id}", 0))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldKeepReviewWhenVoterIsDeleted() throws Exception {
        long reviewId = createReview("Хороший фильм", true);

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(jsonPath("$.useful").value(1));

        mockMvc.perform(delete("/users/{id}", voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.useful").value(0))
                .andExpect(jsonPath("$.userId").value(userId));
    }

    @Test
    void shouldPreserveDislikeWhenRemovingLike() throws Exception {
        long reviewId = createReview("Плохой фильм", false);

        mockMvc.perform(put("/reviews/{id}/dislike/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(jsonPath("$.useful").value(-1));

        mockMvc.perform(delete("/reviews/{id}/dislike/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/reviews/{id}/dislike/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reviews/{id}", reviewId))
                .andExpect(jsonPath("$.useful").value(0));
    }

    @Test
    void shouldRespectDefaultCountAndLimit() throws Exception {
        for (int i = 0; i < 12; i++) {
            createReview("Отзыв " + i, true);
        }

        mockMvc.perform(get("/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10));

        mockMvc.perform(get("/reviews")
                        .param("count", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));

        mockMvc.perform(get("/reviews")
                        .param("count", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12));
    }

    @Test
    void shouldNotChangeAuthorFilmOrUsefulOnUpdate() throws Exception {
        long reviewId = createReview("Исходный отзыв", true);
        Long anotherFilmId = createFilm("Другой фильм");

        mockMvc.perform(put("/reviews/{id}/like/{userId}",
                        reviewId, voterId))
                .andExpect(status().isOk());

        String json = objectMapper.writeValueAsString(Map.of(
                "reviewId", reviewId,
                "content", "Изменённый отзыв",
                "isPositive", false,
                "userId", voterId,
                "filmId", anotherFilmId,
                "useful", 999
        ));

        mockMvc.perform(put("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content")
                        .value("Изменённый отзыв"))
                .andExpect(jsonPath("$.isPositive").value(false))
                .andExpect(jsonPath("$.userId").value(userId))
                .andExpect(jsonPath("$.filmId").value(filmId))
                .andExpect(jsonPath("$.useful").value(1));
    }

    private long createReview(String content, boolean positive)
            throws Exception {

        String json = """
                \s{
                    "content": "%s",
                    "isPositive": %s,
                    "userId": %d,
                    "filmId": %d
                }
                """.formatted(content, positive, userId, filmId);

        String response = mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response)
                .get("reviewId")
                .asLong();
    }

    private Long createUser(String login) {
        jdbc.update(
                "INSERT INTO users (email, login, name, birthday) VALUES (?, ?, ?, ?)",
                login + "@example.com",
                login,
                login,
                Date.valueOf("2000-01-01")
        );

        return jdbc.queryForObject(
                "SELECT id FROM users WHERE login = ?",
                Long.class,
                login
        );
    }

    private Long createFilm(String name) {
        jdbc.update(
                """
                INSERT INTO films (name, description, release_date, duration, mpa_id)
                VALUES (?, ?, ?, ?, ?)
                """,
                name,
                "Описание фильма",
                Date.valueOf("2020-01-01"),
                120,
                1L
        );

        return jdbc.queryForObject(
                "SELECT id FROM films WHERE name = ?",
                Long.class,
                name
        );
    }
}
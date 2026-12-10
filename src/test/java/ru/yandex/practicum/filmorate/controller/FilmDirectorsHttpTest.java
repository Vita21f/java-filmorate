package ru.yandex.practicum.filmorate.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@Transactional
@SpringBootTest
@AutoConfigureMockMvc
class FilmDirectorsHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private final AtomicLong userCounter = new AtomicLong();

    @Test
    void createFilm_withTwoDirectors_filmReturnsBoth() throws Exception {
        long d1 = createDirector("Первый режиссёр");
        long d2 = createDirector("Второй режиссёр");

        long filmId = createFilm("Два режиссёра", 2005, d1, d2);

        JsonNode film = getJson("/films/" + filmId);
        assertEquals(2, film.get("directors").size());
        assertTrue(listContainsId(film.get("directors"), d1));
        assertTrue(listContainsId(film.get("directors"), d2));
    }

    @Test
    void updateFilm_replacesDirectorsList() throws Exception {
        long oldDirector = createDirector("Старый режиссёр");
        long newDirector = createDirector("Новый режиссёр");
        long filmId = createFilm("Замена списка", 2001, oldDirector);

        putFilm(filmId, "Замена списка", 2001, newDirector);

        JsonNode film = getJson("/films/" + filmId);
        assertEquals(1, film.get("directors").size());
        assertFalse(listContainsId(film.get("directors"), oldDirector));
        assertTrue(listContainsId(film.get("directors"), newDirector));
    }

    @Test
    void updateFilm_withEmptyDirectorsList_clearsDirectors() throws Exception {
        long director = createDirector("Временный режиссёр");
        long filmId = createFilm("Очистка списка", 2002, director);

        putFilm(filmId, "Очистка списка", 2002); // без режиссёров

        JsonNode film = getJson("/films/" + filmId);
        JsonNode directors = film.get("directors");
        assertTrue(directors == null || directors.size() == 0);
    }

    @Test
    void createFilm_withDuplicateDirectorId_savedOnce() throws Exception {
        long director = createDirector("Дубль");
        long filmId = createFilm("Дубль-режиссёр", 2003, director, director);

        JsonNode film = getJson("/films/" + filmId);
        assertEquals(1, film.get("directors").size());
    }

    @Test
    void createFilm_withSameIdDifferentNames_savedOnce() throws Exception {
        long director = createDirector("Настоящее имя");

        String body = String.format(
                "{\"name\": \"Дубль по id\", \"description\": \"описание\", \"releaseDate\": \"2004-01-01\", " +
                        "\"duration\": 90, \"mpa\": {\"id\": 1}, " +
                        "\"directors\": [{\"id\": %d, \"name\": \"Первое имя\"}, {\"id\": %d, \"name\": \"Другое имя\"}]}",
                director, director);

        mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        JsonNode film = getJson("/films/director/" + director + "?sortBy=year");
        assertEquals(1, film.size());
    }

    @Test
    void createFilm_withNullDirectors_returns400() throws Exception {
        mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Null directors\", \"description\": \"описание\", " +
                                "\"releaseDate\": \"2005-01-01\", \"duration\": 90, " +
                                "\"mpa\": {\"id\": 1}, \"directors\": null}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createFilm_withNullElementInDirectors_returns400() throws Exception {
        mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Null элемент\", \"description\": \"описание\", " +
                                "\"releaseDate\": \"2005-01-01\", \"duration\": 90, " +
                                "\"mpa\": {\"id\": 1}, \"directors\": [null]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getByDirector_sortByYear_ascending() throws Exception {
        long director = createDirector("Сортировка по году");
        long older = createFilm("Старый фильм", 1994, director);
        long newer = createFilm("Новый фильм", 2010, director);

        JsonNode films = getJson("/films/director/" + director + "?sortBy=year");

        assertEquals(older, films.get(0).get("id").asLong());
        assertEquals(newer, films.get(1).get("id").asLong());
    }

    @Test
    void getByDirector_sortByLikes_descending() throws Exception {
        long director = createDirector("Сортировка по лайкам");
        long popular = createFilm("Популярный", 2000, director);
        long lessPopular = createFilm("Менее популярный", 2005, director);

        long u1 = createUser();
        long u2 = createUser();
        like(popular, u1);
        like(popular, u2);
        like(lessPopular, u1);

        JsonNode films = getJson("/films/director/" + director + "?sortBy=likes");

        assertEquals(popular, films.get(0).get("id").asLong());
        assertEquals(lessPopular, films.get(1).get("id").asLong());
    }

    @Test
    void getByDirector_filmsWithoutLikes_notLost() throws Exception {
        long director = createDirector("Фильмы без лайков");
        long filmId = createFilm("Никто не лайкнул", 1999, director);

        JsonNode films = getJson("/films/director/" + director + "?sortBy=likes");

        assertTrue(listContainsId(films, filmId));
    }

    @Test
    void findAll_containsFilmWithDirectors() throws Exception {
        long director = createDirector("Полный список");
        long filmId = createFilm("Фильм в общем списке", 2006, director);

        JsonNode allFilms = getJson("/films");
        JsonNode ours = findById(allFilms, filmId);

        assertNotNull(ours, "Созданный фильм должен быть в общем списке");
        assertTrue(listContainsId(ours.get("directors"), director));
    }

    @Test
    void popular_containsFilmWithDirectors() throws Exception {
        long director = createDirector("Популярные с режиссёром");
        long filmId = createFilm("Популярный фильм", 2008, director);
        like(filmId, createUser());

        JsonNode popular = getJson("/films/popular?count=100");
        JsonNode ours = findById(popular, filmId);

        assertNotNull(ours, "Лайкнутый фильм должен попасть в популярные");
        assertTrue(listContainsId(ours.get("directors"), director));
    }

    @Test
    void deleteDirector_filmsRemainWithoutThatDirector() throws Exception {
        long director = createDirector("Уходящий режиссёр");
        long filmId = createFilm("Фильм переживёт режиссёра", 2007, director);

        mockMvc.perform(delete("/directors/{id}", director))
                .andExpect(status().isOk());

        JsonNode film = getJson("/films/" + filmId);
        JsonNode directors = film.get("directors");
        assertTrue(directors == null || !listContainsId(directors, director));
    }

    @Test
    void deleteFilm_directorLinksCleared() throws Exception {
        long director = createDirector("Режиссёр переживает фильм");
        long filmId = createFilm("Фильм на удаление", 2006, director);

        mockMvc.perform(delete("/films/{id}", filmId))
                .andExpect(status().isOk());

        JsonNode films = getJson("/films/director/" + director + "?sortBy=year");
        assertFalse(listContainsId(films, filmId));
    }

    private long createDirector(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createFilm(String name, int year, long... directorIds) throws Exception {
        MvcResult result = mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(filmBody(null, name, year, directorIds)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void putFilm(long id, String name, int year, long... directorIds) throws Exception {
        mockMvc.perform(put("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(filmBody(id, name, year, directorIds)))
                .andExpect(status().isOk());
    }

    private String filmBody(Long id, String name, int year, long... directorIds) {
        StringBuilder directorsJson = new StringBuilder();
        for (int i = 0; i < directorIds.length; i++) {
            if (i > 0) directorsJson.append(", ");
            directorsJson.append("{\"id\": ").append(directorIds[i]).append("}");
        }
        String idPart = id == null ? "" : "\"id\": " + id + ", ";
        return String.format("{%s\"name\": \"%s\", \"description\": \"описание\", " +
                        "\"releaseDate\": \"%d-01-01\", \"duration\": 90, \"mpa\": {\"id\": 1}, " +
                        "\"directors\": [%s]}",
                idPart, name, year, directorsJson);
    }

    private long createUser() throws Exception {
        long n = userCounter.incrementAndGet();
        MvcResult result = mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"email\": \"user%d@test.ru\", \"login\": \"user%d\", " +
                                        "\"name\": \"Тестер %d\", \"birthday\": \"1990-01-01\"}", n, n, n)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void like(long filmId, long userId) throws Exception {
        mockMvc.perform(put("/films/{id}/like/{userId}", filmId, userId))
                .andExpect(status().isOk());
    }

    private JsonNode getJson(String url) throws Exception {
        MvcResult result = mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode findById(JsonNode array, long id) {
        for (JsonNode node : array) {
            if (node.has("id") && node.get("id").asLong() == id) {
                return node;
            }
        }
        return null;
    }

    private boolean listContainsId(JsonNode array, long id) {
        return findById(array, id) != null;
    }
}

package ru.yandex.practicum.filmorate.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@AutoConfigureMockMvc
class SearchHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String RUN = String.valueOf(System.currentTimeMillis());
    private static final AtomicLong COUNTER = new AtomicLong();

    private static String tag() {
        return RUN + "-" + COUNTER.incrementAndGet();
    }

    @Test
    void search_byTitle_substringCaseInsensitive() throws Exception {
        String tag = tag();
        createFilm("Крадущийся тигр " + tag);
        createFilm("Совершенно другое кино " + tag);

        JsonNode result = search("КРАДУЩИЙСЯ ТИГР " + tag, "title");

        assertEquals(1, result.size());
        assertEquals("Крадущийся тигр " + tag, result.get(0).get("name").asText());
    }

    @Test
    void search_byDirector_substring() throws Exception {
        String tag = tag();
        long nolan = createDirector("Кристофер Нолан " + tag);
        createFilmWithDirectors("Фильм " + tag, nolan);

        long tarantino = createDirector("Квентин Тарантино " + tag);
        createFilmWithDirectors("Другой фильм " + tag, tarantino);

        JsonNode result = search("нолан " + tag, "director");

        assertEquals(1, result.size());
        assertEquals("Фильм " + tag, result.get(0).get("name").asText());
    }

    @Test
    void search_byBothFields_filmAppearsOnce() throws Exception {
        String tag = tag();
        createFilm("Крадущийся тигр " + tag);
        long jr = createDirector("Крадов Младший " + tag);
        createFilmWithDirectors("Обычный фильм " + tag, jr);
        long krado = createDirector("Крадов " + tag);
        createFilmWithDirectors("Крадущийся в ночи " + tag, krado);

        JsonNode result = search(tag, "director,title");

        assertEquals(3, result.size());
    }

    @Test
    void search_byBothFields_severalMatchingDirectors_noDuplicates() throws Exception {
        String tag = tag();
        long d1 = createDirector("Смирнов " + tag);
        long d2 = createDirector("Смирнова " + tag);
        createFilmWithDirectors("Фильм двух режиссёров " + tag, d1, d2);

        JsonNode result = search("смирнов", "director");

        assertEquals(1, result.size());
    }


    @Test
    void search_sortedByLikesDescending() throws Exception {
        String tag = tag();
        long withTwoLikes = createFilm(tag + " Топовый фильм");
        long withOneLike = createFilm(tag + " Топовый фильм второй");

        like(withOneLike, createUser());
        like(withTwoLikes, createUser());
        like(withTwoLikes, createUser());

        JsonNode result = search(tag, "title");

        assertEquals(2, result.size());
        assertEquals(withTwoLikes, result.get(0).get("id").asLong());
        assertEquals(withOneLike, result.get(1).get("id").asLong());
    }

    @Test
    void search_emptyResult_returns200WithEmptyArray() throws Exception {
        mockMvc.perform(get("/films/search")
                        .param("query", "несуществующееслово" + tag())
                        .param("by", "title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void search_blankQuery_returns400() throws Exception {
        mockMvc.perform(get("/films/search")
                        .param("query", "   ")
                        .param("by", "title"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_missingQuery_returns400() throws Exception {
        mockMvc.perform(get("/films/search")
                        .param("by", "title"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_missingBy_returns400() throws Exception {
        mockMvc.perform(get("/films/search")
                        .param("query", "крад"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_invalidBy_returns400() throws Exception {
        mockMvc.perform(get("/films/search")
                        .param("query", "крад")
                        .param("by", "genre"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void director_films_withoutSortBy_shouldReturn400() throws Exception {
        String tag = tag();
        long director = createDirector("Режиссёр по умолчанию " + tag);

        createFilmWithDirectors(tag + " Дефолтный фильм", director);

        mockMvc.perform(get("/films/director/{id}", director))
                .andExpect(status().isBadRequest());
    }

    @Test
    void director_films_sortByInUpperCase_isAccepted() throws Exception {
        String tag = tag();
        long director = createDirector("Режиссёр регистрозависимый " + tag);
        createFilmWithDirectors(tag + " Регистр фильм", director);

        mockMvc.perform(get("/films/director/{id}", director).param("sortBy", "YEAR"))
                .andExpect(status().isOk());
    }

    @Test
    void director_films_blankSortBy_shouldReturn400() throws Exception {
        String tag = tag();
        long director = createDirector("Режиссёр пустой сортировки " + tag);

        createFilmWithDirectors(tag + " Пустой фильм", director);

        mockMvc.perform(get("/films/director/{id}", director).param("sortBy", ""))
                .andExpect(status().isBadRequest());
    }


    @Test
    void getByDirectorWithoutSortByShouldReturn400() throws Exception {
        String directorJson = "{\"name\":\"Смирнов\"}";

        String body = mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(directorJson))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        int directorId = JsonPath.read(body, "$.id");

        mockMvc.perform(get("/films/director/" + directorId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_percentSignIsLiteral_notWildcard() throws Exception {
        String tag = tag();
        long literal = createFilm("Фильм 100% " + tag);
        createFilm("Фильм 100 рублей " + tag);

        JsonNode result = search("100%", "title");

        assertEquals(1, result.size());
        assertEquals(literal, result.get(0).get("id").asLong());
    }

    @Test
    void search_underscoreIsLiteral_notWildcard() throws Exception {
        String tag = tag();
        long literal = createFilm("Игра_слов " + tag);
        createFilm("Игра слов " + tag);

        JsonNode result = search("Игра_слов", "title");

        assertEquals(1, result.size());
        assertEquals(literal, result.get(0).get("id").asLong());
    }

    @Test
    void search_backslashIsSearchedLiterally() throws Exception {
        String tag = tag();
        long literal = createFilm("Путь \\\\ " + tag);

        JsonNode result = search("\\", "title");

        assertEquals(1, result.size());
        assertEquals(literal, result.get(0).get("id").asLong());
    }


    private JsonNode search(String query, String by) throws Exception {
        MvcResult result = mockMvc.perform(get("/films/search")
                        .param("query", query)
                        .param("by", by))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private long createFilm(String name) throws Exception {
        return createFilmWithDirectors(name);
    }

    private long createDirector(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();
    }

    private long createFilmWithDirectors(String name, Long... directorIds) throws Exception {
        StringBuilder directors = new StringBuilder();
        for (int i = 0; i < directorIds.length; i++) {
            if (i > 0) {
                directors.append(", ");
            }
            directors.append("{\"id\": ").append(directorIds[i]).append("}");
        }
        MvcResult result = mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"name\": \"%s\", \"description\": \"описание\", "
                                        + "\"releaseDate\": \"2000-01-01\", \"duration\": 90, "
                                        + "\"mpa\": {\"id\": 1}, \"directors\": [%s]}",
                                name, directors)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();
    }

    private long createUser() throws Exception {
        String tag = tag();
        MvcResult result = mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"email\": \"search-%s@test.ru\", \"login\": \"s-%s\", "
                                        + "\"name\": \"Тестер\", \"birthday\": \"1990-01-01\"}",
                                tag, tag)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();
    }

    private void like(long filmId, long userId) throws Exception {
        mockMvc.perform(put("/films/{id}/like/{userId}", filmId, userId))
                .andExpect(status().isOk());
    }
}

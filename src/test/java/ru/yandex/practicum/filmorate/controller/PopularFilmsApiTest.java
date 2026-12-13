package ru.yandex.practicum.filmorate.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PopularFilmsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void shouldFilterPopularFilmsByGenreAndYear() throws Exception {
        long drama2014 = createFilm("Драма 2014", "2014-01-01", 2);
        long drama2020 = createFilm("Драма 2020", "2020-01-01", 2);
        long comedy2020 = createFilm("Комедия 2020", "2020-01-01", 1);

        mockMvc.perform(get("/films/popular")
                        .param("genreId", "2")
                        .param("year", "2020"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(drama2020));

        mockMvc.perform(get("/films/popular")
                        .param("genreId", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(drama2014))
                .andExpect(jsonPath("$[1].id").value(drama2020));

        mockMvc.perform(get("/films/popular")
                        .param("year", "2020"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(drama2020))
                .andExpect(jsonPath("$[1].id").value(comedy2020));

        mockMvc.perform(get("/films/popular")
                        .param("count", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void shouldRejectInvalidFilterParameters() throws Exception {
        mockMvc.perform(get("/films/popular")
                        .param("genreId", "-1"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/films/popular")
                        .param("year", "-2020"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/films/popular")
                        .param("count", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectYearGreaterThan9999() throws Exception {
        mockMvc.perform(get("/films/popular")
                        .param("year", "10000"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnEmptyListForYear9999() throws Exception {
        mockMvc.perform(get("/films/popular")
                        .param("year", "9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private long createFilm(String name, String date, long genreId) {
        jdbc.update(
                """
                        INSERT INTO films
                            (name, description, release_date, duration, mpa_id)
                        VALUES (?, ?, ?, ?, ?)
                        """,
                name,
                "Тестовое описание",
                Date.valueOf(date),
                100,
                1L
        );

        Long id = jdbc.queryForObject(
                "SELECT id FROM films WHERE name = ?",
                Long.class,
                name
        );

        jdbc.update(
                "INSERT INTO film_genres (film_id, genre_id) VALUES (?, ?)",
                id,
                genreId
        );

        return id;
    }
}
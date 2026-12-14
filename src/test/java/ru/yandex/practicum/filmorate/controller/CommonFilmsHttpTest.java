package ru.yandex.practicum.filmorate.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class CommonFilmsHttpTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldReturnBadRequestWhenUserIdIsMissing() throws Exception {
        mockMvc.perform(get("/films/common?friendId=2"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnBadRequestWhenFriendIdIsMissing() throws Exception {
        mockMvc.perform(get("/films/common?userId=1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400ForZeroUserId() throws Exception {
        mockMvc.perform(get("/films/common?userId=0&friendId=2"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400ForNegativeUserId() throws Exception {
        mockMvc.perform(get("/films/common?userId=-1&friendId=2"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400ForZeroFriendId() throws Exception {
        mockMvc.perform(get("/films/common?userId=1&friendId=0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400ForNegativeFriendId() throws Exception {
        mockMvc.perform(get("/films/common?userId=1&friendId=-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn404WhenFriendDoesNotExist() throws Exception {
        long userId = createUser("anna");

        mockMvc.perform(get("/films/common")
                        .param("userId", Long.toString(userId))
                        .param("friendId", Long.toString(Long.MAX_VALUE)))
                .andExpect(status().isNotFound());
    }

    private long createUser(String login) throws Exception {
        byte[] response = mockMvc.perform(post("/users")
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(Map.of(
                                "email", login + "@example.com",
                                "login", login,
                                "birthday", "2000-01-10"
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        return objectMapper.readTree(response).get("id").asLong();
    }

    @Test
    void shouldReturnEmptyListWhenUsersHaveNoCommonLikes() throws Exception {
        long userId = createUser("anna");
        long friendId = createUser("boris");
        mockMvc.perform(get("/films/common")
                    .param("userId", Long.toString(userId))
                    .param("friendId", Long.toString(friendId)))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void shouldSortCommonFilmsByPopularityAndExcludeFilmAfterUnlike() throws Exception {
        long userId = createUser("anna");
        long friendId = createUser("boris");
        long thirdUserId = createUser("ivan");
        long filmA = createFilm("Фильм A");
        long filmB = createFilm("Фильм B");

        String likeUrl = "/films/{filmId}/like/{userId}";

        mockMvc.perform(put(likeUrl, filmA, userId)).andExpect(status().isOk());
        mockMvc.perform(put(likeUrl, filmA, friendId)).andExpect(status().isOk());
        mockMvc.perform(put(likeUrl, filmB, userId)).andExpect(status().isOk());
        mockMvc.perform(put(likeUrl, filmB, friendId)).andExpect(status().isOk());
        mockMvc.perform(put(likeUrl, filmB, thirdUserId)).andExpect(status().isOk());

        mockMvc.perform(get("/films/common")
                        .param("userId", Long.toString(userId))
                        .param("friendId", Long.toString(friendId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(filmB))
                .andExpect(jsonPath("$[1].id").value(filmA));

        mockMvc.perform(delete(likeUrl, filmB, friendId)).andExpect(status().isOk());

        mockMvc.perform(get("/films/common")
                        .param("userId", Long.toString(userId))
                        .param("friendId", Long.toString(friendId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(filmA));
    }

    private long createFilm(String name) throws Exception {
        byte[] response = mockMvc.perform(post("/films")
                        .contentType(APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(Map.of(
                                "name", name,
                                "description", "Фильм для проверки общих лайков",
                                "releaseDate", "2000-01-01",
                                "duration", 90,
                                "mpa", Map.of("id", 1)
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        return objectMapper.readTree(response).get("id").asLong();
    }
}

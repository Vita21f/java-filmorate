package ru.yandex.practicum.filmorate.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecommendationsHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldReturnBadRequestWhenUserIdIsZero() throws Exception {
        mockMvc.perform(get("/users/0/recommendations"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnBadRequestWhenUserIdIsNegative() throws Exception {
        mockMvc.perform(get("/users/-1/recommendations"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundWhenUserDoesNotExist() throws Exception {
        mockMvc.perform(get("/users/9223372036854775807/recommendations"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnEmptyListWhenUserHasNoLikes() throws Exception {
        byte[] response = mockMvc.perform(post("/users")
                        .contentType(APPLICATION_JSON)
                        .content("""
                            {
                              "email": "recommendations@example.com",
                              "login": "recommendations-user",
                              "birthday": "2000-01-10"
                            }
                            """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        long userId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/users/{id}/recommendations", userId))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}

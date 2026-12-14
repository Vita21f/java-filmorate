package ru.yandex.practicum.filmorate.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@Transactional
@SpringBootTest
@AutoConfigureMockMvc
class DirectorControllerHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void create_shouldReturn200AndId_whenNameIsValid() throws Exception {
        mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Christopher Nolan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Christopher Nolan"));
    }

    @Test
    void create_shouldReturn400_whenNameIsEmpty() throws Exception {
        mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_shouldReturn400_whenNameIsMissing() throws Exception {
        mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_shouldReturn400_whenNameIsBlank() throws Exception {
        mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_shouldReturn400_whenJsonIsMalformed() throws Exception {
        mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_shouldReturn400_whenIdIsMissing() throws Exception {
        mockMvc.perform(put("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Christopher Nolan\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_shouldReturn200WithNewName_whenIdIsValid() throws Exception {
        long id = createDirector("Старое имя");

        mockMvc.perform(put("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": " + id + ", \"name\": \"Новое имя\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Новое имя"));
    }

    @Test
    void update_shouldReturn404_whenIdIsUnknown() throws Exception {
        mockMvc.perform(put("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": 999999, \"name\": \"Кто-то\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_shouldReturn200_whenIdExists() throws Exception {
        long id = createDirector("Quentin Tarantino");

        mockMvc.perform(get("/directors/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Quentin Tarantino"));
    }

    @Test
    void getById_shouldReturn404_whenIdIsUnknown() throws Exception {
        mockMvc.perform(get("/directors/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_shouldReturn400_whenIdIsNotNumber() throws Exception {
        mockMvc.perform(get("/directors/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getById_shouldReturn400_whenIdIsNegative() throws Exception {
        mockMvc.perform(get("/directors/-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findAll_shouldContainCreatedDirector() throws Exception {
        long id = createDirector("Denis Villeneuve");

        mockMvc.perform(get("/directors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").exists());
    }

    @Test
    void delete_shouldRemoveDirector_andSubsequentGetReturns404() throws Exception {
        long id = createDirector("На удаление");

        mockMvc.perform(delete("/directors/{id}", id))
                .andExpect(status().isOk());

        mockMvc.perform(get("/directors/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void createdIdsShouldBeUnique() throws Exception {
        long first = createDirector("Первый");
        long second = createDirector("Второй");

        assertNotEquals(first, second);
    }

    private long createDirector(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    @Test
    void updateDirector_negativeId_returns400() throws Exception {
        mockMvc.perform(put("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": -1, \"name\": \"Нолан\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateDirector_zeroId_returns400() throws Exception {
        mockMvc.perform(put("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": 0, \"name\": \"Нолан\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateDirector_nonexistentId_returns404() throws Exception {
        mockMvc.perform(put("/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": 999999, \"name\": \"Нолан\"}"))
                .andExpect(status().isNotFound());
    }

}

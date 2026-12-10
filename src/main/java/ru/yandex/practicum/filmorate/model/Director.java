package ru.yandex.practicum.filmorate.model;

import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(of = "id")
public class Director {
    @Positive
    private Long id;
    private String name;

    public Director() {
    }

    public Director(Long id, String name) {
        this.id = id;
        this.name = name;
    }
}

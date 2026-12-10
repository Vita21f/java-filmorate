package ru.yandex.practicum.filmorate.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.service.FilmService;

import java.util.Collection;

@Slf4j
@RestController
@Validated
@RequestMapping("/films")
public class FilmController {
    private final FilmService filmService;

    @Autowired
    public FilmController(FilmService filmService) {
        this.filmService = filmService;
    }

    @GetMapping
    public Collection<Film> findAll() {
        return filmService.findAll();
    }

    @GetMapping("/{id}")
    public Film getById(@PathVariable @Positive Long id) {
        return filmService.getById(id);
    }

    @GetMapping("/popular")
    public Collection<Film> getPopular(@Positive @RequestParam(defaultValue = "10") int count) {
        return filmService.getPopular(count);
    }

    @PostMapping
    public Film create(@Valid @RequestBody Film film) {
        log.info("Новый фильм для добавления: {}", film);
        Film created = filmService.create(film);
        log.info("Фильм успешно добавлен: {}", created);
        return created;
    }

    @PutMapping
    public Film update(@Valid @RequestBody Film newFilm) {
        log.info("Новый фильм для обновления: {}", newFilm);
        Film updated = filmService.update(newFilm);
        log.info("Фильм успешно обновлен: {}", updated);
        return updated;
    }

    @PutMapping("/{id}/like/{userId}")
    public void addLike(@PathVariable  @Positive Long id, @PathVariable  @Positive Long userId) {
        filmService.addLike(id, userId);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable  @Positive Long id) {
        filmService.delete(id);
    }

    @DeleteMapping("/{id}/like/{userId}")
    public void removeLike(@PathVariable  @Positive Long id, @PathVariable  @Positive Long userId) {
        filmService.removeLike(id, userId);
    }

    @GetMapping("/common")
    public Collection<Film> getCommonFilms(
            @RequestParam long userId,
            @RequestParam long friendId) {
        return filmService.getCommonFilms(userId, friendId);
    }

    @GetMapping("/director/{directorId}")
    public Collection<Film> getByDirector(
            @PathVariable @Positive Long directorId,
            @RequestParam(required = false) String sortBy
    ) {
        return filmService.getByDirector(directorId, sortBy);
    }

}


package ru.yandex.practicum.filmorate.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.service.*;
import ru.yandex.practicum.filmorate.storage.feed.FeedDbStorage;
import ru.yandex.practicum.filmorate.storage.film.InMemoryFilmStorage;
import ru.yandex.practicum.filmorate.storage.user.InMemoryUserStorage;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FilmControllerTest {
    private FilmController controller;

    @BeforeEach
    void beforeEach() {
        MpaService mpaService = mock(MpaService.class);
        GenreService genreService = mock(GenreService.class);
        DirectorService directorService = mock(DirectorService.class);

        Mpa mpa = new Mpa();
        mpa.setId(1L);
        mpa.setName("G");

        when(mpaService.getById(1L)).thenReturn(mpa);

        InMemoryFilmStorage filmStorage = new InMemoryFilmStorage();

        controller = new FilmController(
                new FilmService(
                        filmStorage,
                        new UserService(new InMemoryUserStorage(), filmStorage, mock(FeedDbStorage.class)),
                        mpaService,
                        genreService,
                        directorService,
                        mock(FeedDbStorage.class)
                )
        );
    }


    @Test
    void create_shouldCreateFilm_whenDescriptionIs200Chars() {
        Film film = validFilm();

        film.setDescription("a".repeat(200));
        controller.create(film);

        assertEquals(1, controller.findAll().size());
    }

    @Test
    void create_shouldCreateFilm_whenDescriptionIsNull() {
        Film film = validFilm();

        film.setDescription(null);
        controller.create(film);

        assertEquals(1, controller.findAll().size());
    }

    @Test
    void create_shouldThrow_whenReleaseDateIsBeforeDateOfFirstFilm() {
        Film film = validFilm();

        film.setReleaseDate(LocalDate.of(1895, 12, 27));

        assertThrows(ValidationException.class, () -> controller.create(film));
    }

    @Test
    void create_shouldCreateFilm_whenReleaseDateIsDateOfFirstFilm() {
        Film film = validFilm();

        film.setReleaseDate(LocalDate.of(1895, 12, 28));
        controller.create(film);

        assertEquals(1, controller.findAll().size());
    }

    @Test
    void create_shouldCreateFilm_whenValidData() {
        Film film = validFilm();

        controller.create(film);

        assertEquals(1, controller.findAll().size());
    }

    @Test
    void update_shouldThrow_whenIdIsNull() {
        controller.create(validFilm());
        Film film = validFilm();

        assertThrows(ValidationException.class, () -> controller.update(film));
    }

    @Test
    void update_shouldThrow_whenIdIsNotFound() {
        controller.create(validFilm());
        Film film = validFilm();
        film.setId(999L);

        assertThrows(NotFoundException.class, () -> controller.update(film));
    }

    @Test
    void update_shouldUpdateFilm_whenNewFilmIsValid() {
        Film created = controller.create(validFilm());

        Film newFilm = validFilm();
        newFilm.setId(created.getId());
        newFilm.setName("другое название");

        Film updated = controller.update(newFilm);

        assertEquals("другое название", updated.getName());
        assertEquals(1, controller.findAll().size());
    }

    private Film validFilm() {
        Film film = new Film();

        film.setName("фильм");
        film.setDescription("описание");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(100);

        Mpa mpa = new Mpa();
        mpa.setId(1L);
        film.setMpa(mpa);

        return film;
    }
}

package ru.yandex.practicum.filmorate.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Director;
import ru.yandex.practicum.filmorate.model.FeedEvent.EventType;
import ru.yandex.practicum.filmorate.model.FeedEvent.Operation;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.storage.feed.FeedDbStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;

import java.time.LocalDate;
import java.util.Collection;

@Service
public class FilmService {
    private static final LocalDate DATE_OF_FIRST_FILM = LocalDate.of(1895, 12, 28);
    private final FilmStorage filmStorage;
    private final UserService userService;
    private final MpaService mpaService;
    private final GenreService genreService;
    private final DirectorService directorService;
    private final FeedDbStorage feedStorage;

    @Autowired
    public FilmService(
            @Qualifier("filmDbStorage") FilmStorage filmStorage,
            UserService userService,
            MpaService mpaService,
            GenreService genreService,
            DirectorService directorService,
            FeedDbStorage feedStorage
    ) {
        this.filmStorage = filmStorage;
        this.userService = userService;
        this.mpaService = mpaService;
        this.genreService = genreService;
        this.directorService = directorService;
        this.feedStorage = feedStorage;
    }

    public Collection<Film> findAll() {
        return filmStorage.findAll();
    }

    public Film getById(Long id) {
        return filmStorage.findById(id)
                .orElseThrow(() -> new NotFoundException("Фильм с id = " + id + " не найден"));
    }

    public Film create(Film film) {
        validate(film);
        return filmStorage.create(film);
    }

    public Film update(Film newFilm) {
        if (newFilm.getId() == null) {
            throw new ValidationException("Поле id обязательно для обновления");
        }
        validate(newFilm);
        Film oldFilm = getById(newFilm.getId());

        oldFilm.setName(newFilm.getName());
        oldFilm.setDescription(newFilm.getDescription());
        oldFilm.setReleaseDate(newFilm.getReleaseDate());
        oldFilm.setDuration(newFilm.getDuration());
        oldFilm.setMpa(newFilm.getMpa());

        oldFilm.getGenres().clear();
        oldFilm.getGenres().addAll(newFilm.getGenres());
        oldFilm.getDirectors().clear();
        oldFilm.getDirectors().addAll(newFilm.getDirectors());


        return filmStorage.update(oldFilm);
    }

    @Transactional
    public void addLike(Long filmId, Long userId) {
        getById(filmId);
        userService.getById(userId);

        if (filmStorage.addLike(filmId, userId)) {
            feedStorage.record(userId, EventType.LIKE, Operation.ADD, filmId);
        }
    }

    @Transactional
    public void removeLike(Long filmId, Long userId) {
        getById(filmId);
        userService.getById(userId);

        if (filmStorage.removeLike(filmId, userId)) {
            feedStorage.record(userId, EventType.LIKE, Operation.REMOVE, filmId);
        }
    }

    public Collection<Film> getPopular(int count) {
        return getPopular(count, null, null);
    }

    public Collection<Film> getPopular(
            int count,
            Integer genreId,
            Integer year
    ) {
        if (count < 0) {
            throw new ValidationException(
                    "Количество фильмов не может быть отрицательным"
            );
        }

        if (genreId != null && genreId <= 0) {
            throw new ValidationException(
                    "Идентификатор жанра должен быть положительным"
            );
        }

        if (year != null && year <= 0) {
            throw new ValidationException(
                    "Год выпуска должен быть положительным"
            );
        }

        return filmStorage.findPopular(count, genreId, year);
    }

    public void delete(Long id) {
        getById(id);
        filmStorage.delete(id);
    }

    private void validate(Film film) {
        if (film.getReleaseDate() != null && film.getReleaseDate().isBefore(DATE_OF_FIRST_FILM)) {
            throw new ValidationException("Дата релиза должна быть не ранее выпуска первого фильма в истории");
        }

        if (film.getMpa() == null || film.getMpa().getId() == null) {
            throw new ValidationException(
                    "Необходимо указать идентификатор рейтинга"
            );
        }

        mpaService.getById(film.getMpa().getId());

        for (Genre genre : film.getGenres()) {
            if (genre == null || genre.getId() == null) {
                throw new ValidationException(
                        "Необходимо указать идентификатор жанра"
                );
            }

            genreService.getById(genre.getId());
        }

        for (Director director : film.getDirectors()) {
            if (director == null || director.getId() == null) {
                throw new ValidationException("Необходимо указать идентификатор режиссёра");
            }

            directorService.getById(director.getId());
        }

    }

    public Collection<Film> getCommonFilms(long userId, long friendId) {
        userService.getById(userId);
        userService.getById(friendId);
        return filmStorage.findCommonFilms(userId, friendId);
    }

    public Collection<Film> getByDirector(Long directorId, String sortBy) {
        directorService.getById(directorId);

        if (sortBy == null || sortBy.isBlank()) {
            throw new ValidationException("Параметр sortBy обязателен: year или likes");
        }
        String effectiveSortBy = sortBy.toLowerCase();
        if (!"year".equals(effectiveSortBy) && !"likes".equals(effectiveSortBy)) {
            throw new ValidationException("sortBy может принимать значения: year или likes");
        }

        return filmStorage.findFilmsByDirector(directorId, effectiveSortBy);
    }


    public Collection<Film> search(String query, boolean byTitle, boolean byDirector) {
        return filmStorage.search(query, byTitle, byDirector);
    }

}

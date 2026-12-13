package ru.yandex.practicum.filmorate.storage.film;

import ru.yandex.practicum.filmorate.model.Film;

import java.util.Collection;
import java.util.Optional;

public interface FilmStorage {
    Collection<Film> findAll();

    Film create(Film film);

    Film update(Film film);

    Optional<Film> findById(Long id);

    void delete(Long id);

    boolean addLike(Long filmId, Long userId);

    boolean removeLike(Long filmId, Long userId);

    default Collection<Film> findPopular(int count) {
        return findPopular(count, null, null);
    }

    Collection<Film> findPopular(int count, Integer genreId, Integer year);

    Collection<Film> findRecommendations(Long id);

    Collection<Film> findCommonFilms(long userId, long friendId);

    Collection<Film> findFilmsByDirector(Long directorId, String sortBy);

    Collection<Film> search(String query, boolean byTitle, boolean byDirector);

}

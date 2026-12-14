package ru.yandex.practicum.filmorate.storage.film;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Film;

import java.util.*;

@Component
public class InMemoryFilmStorage implements FilmStorage {
    private final Map<Long, Film> films = new HashMap<>();
    private long nextId = 0;

    @Override
    public Collection<Film> findAll() {
        return List.copyOf(films.values());
    }

    @Override
    public Collection<Film> findRecommendations(Long id) {
        Collection<Film> films = findAll();
        Map<Long, Integer> commonLikes = new HashMap<>();

        for (Film film : films) {
            if (film.getLikes().contains(id)) {
                for (Long userId : film.getLikes()) {
                    if (!id.equals(userId)) {
                        commonLikes.merge(userId, 1, Integer::sum);
                    }
                }
            }
        }

        if (commonLikes.isEmpty()) {
            return List.of();
        }

        int maxCommonLikes = Collections.max(commonLikes.values());

        return films.stream()
                .filter(film -> !film.getLikes().contains(id))
                .filter(film -> film.getLikes().stream()
                        .anyMatch(userId -> commonLikes.getOrDefault(userId, 0) == maxCommonLikes))
                .sorted(Comparator.comparing(Film::getId))
                .toList();
    }

    @Override
    public Film create(Film film) {
        film.setId(getNextId());
        films.put(film.getId(), film);
        return film;
    }

    @Override
    public Film update(Film film) {
        films.put(film.getId(), film);
        return film;
    }

    @Override
    public Optional<Film> findById(Long id) {
        return Optional.ofNullable(films.get(id));
    }

    @Override
    public void delete(Long id) {
        films.remove(id);
    }

    private long getNextId() {
        return ++nextId;
    }

    @Override
    public boolean addLike(Long filmId, Long userId) {
        Film film = findById(filmId)
                .orElseThrow(() ->
                        new NotFoundException(
                                "Фильм с id = " + filmId + " не найден"
                        )
                );

        return film.getLikes().add(userId);
    }

    @Override
    public boolean removeLike(Long filmId, Long userId) {
        Film film = findById(filmId)
                .orElseThrow(() ->
                        new NotFoundException(
                                "Фильм с id = " + filmId + " не найден"
                        )
                );

        return film.getLikes().remove(userId);
    }

    @Override
    public Collection<Film> findPopular(
            int count,
            Integer genreId,
            Integer year
    ) {
        return films.values().stream()
                .filter(film -> genreId == null
                        || film.getGenres().stream()
                        .anyMatch(genre -> Long.valueOf(genreId.longValue())
                                .equals(genre.getId())))
                .filter(film -> year == null
                        || (film.getReleaseDate() != null
                        && year.equals(film.getReleaseDate().getYear())))
                .sorted(
                        Comparator.comparingInt(
                                        (Film film) -> film.getLikes().size()
                                )
                                .reversed()
                                .thenComparing(Film::getId)
                )
                .limit(count)
                .toList();
    }

    @Override
    public Collection<Film> findCommonFilms(long userId, long friendId) {
        return findAll().stream()
                .filter(film -> film.getLikes().contains(userId)
                        && film.getLikes().contains(friendId))
                .sorted(Comparator.comparingInt((Film film) -> film.getLikes().size())
                        .reversed()
                        .thenComparing(Film::getId))
                .toList();
    }

    public Collection<Film> findFilmsByDirector(Long directorId, String sortBy) {
        Comparator<Film> comparator = "year".equals(sortBy)
                ? Comparator.comparing(Film::getReleaseDate).thenComparing(Film::getId)
                : Comparator.comparingInt((Film film) -> film.getLikes().size())
                .reversed()
                .thenComparing(Film::getId);

        return films.values().stream()
                .filter(film -> film.getDirectors().stream()
                        .anyMatch(director -> directorId.equals(director.getId())))
                .sorted(comparator)
                .toList();
    }

    @Override
    public Collection<Film> search(String query, boolean byTitle, boolean byDirector) {
        String lowerQuery = query.toLowerCase();

        return films.values().stream()
                .filter(film -> {
                    boolean matchesTitle = byTitle && film.getName() != null
                            && film.getName().toLowerCase().contains(lowerQuery);

                    boolean matchesDirector = byDirector && film.getDirectors().stream()
                            .anyMatch(director -> director.getName() != null
                                    && director.getName().toLowerCase().contains(lowerQuery));

                    return matchesTitle || matchesDirector;
                })
                .sorted(
                        Comparator.comparingInt((Film film) -> film.getLikes().size())
                                .reversed()
                                .thenComparing(Film::getId)
                )
                .toList();
    }


}

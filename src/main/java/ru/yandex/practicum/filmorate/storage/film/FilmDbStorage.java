package ru.yandex.practicum.filmorate.storage.film;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.mapper.FilmRowMapper;
import ru.yandex.practicum.filmorate.mapper.GenreRowMapper;
import ru.yandex.practicum.filmorate.model.Director;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import java.sql.PreparedStatement;
import java.sql.Types;
import java.util.*;

@Repository
public class FilmDbStorage implements FilmStorage {

    private static final String SELECT_FILMS = """
            SELECT
                f.id,
                f.name,
                f.description,
                f.release_date,
                f.duration,
                m.id AS mpa_id,
                m.name AS mpa_name
            FROM films AS f
            JOIN mpa AS m ON f.mpa_id = m.id
            """;

    private final JdbcTemplate jdbc;
    private final FilmRowMapper mapper;
    private final GenreRowMapper genreMapper;

    public FilmDbStorage(
            JdbcTemplate jdbc,
            FilmRowMapper mapper,
            GenreRowMapper genreMapper
    ) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.genreMapper = genreMapper;
    }

    @Override
    public Collection<Film> findAll() {
        String sql = SELECT_FILMS + " ORDER BY f.id";

        List<Film> films = jdbc.query(sql, mapper);
        loadRelations(films);

        return films;
    }

    @Override
    public Optional<Film> findById(Long id) {
        String sql = SELECT_FILMS + " WHERE f.id = ?";

        Film film;

        try {
            film = jdbc.queryForObject(sql, mapper, id);
        } catch (EmptyResultDataAccessException exception) {
            return Optional.empty();
        }

        if (film == null) {
            return Optional.empty();
        }

        loadRelations(List.of(film));

        return Optional.of(film);
    }

    @Override
    @Transactional
    public Film create(Film film) {
        String sql = """
                INSERT INTO films (
                    name,
                    description,
                    release_date,
                    duration,
                    mpa_id
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement statement =
                    connection.prepareStatement(sql, new String[]{"id"});

            statement.setString(1, film.getName());
            statement.setString(2, film.getDescription());
            statement.setObject(3, film.getReleaseDate(), Types.DATE);
            statement.setInt(4, film.getDuration());
            statement.setLong(5, film.getMpa().getId());

            return statement;
        }, keyHolder);

        Number generatedId = keyHolder.getKey();

        if (generatedId == null) {
            throw new IllegalStateException(
                    "База данных не вернула ID созданного фильма"
            );
        }

        Long filmId = generatedId.longValue();

        saveGenres(filmId, film.getGenres());
        saveFilmDirectors(filmId, film.getDirectors());

        film.setId(filmId);

        return findById(filmId)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Не удалось прочитать созданный фильм с id = " + filmId
                        )
                );
    }

    @Override
    @Transactional
    public Film update(Film film) {
        String sql = """
                UPDATE films
                SET name = ?,
                    description = ?,
                    release_date = ?,
                    duration = ?,
                    mpa_id = ?
                WHERE id = ?
                """;

        int updatedRows = jdbc.update(
                sql,
                film.getName(),
                film.getDescription(),
                film.getReleaseDate(),
                film.getDuration(),
                film.getMpa().getId(),
                film.getId()
        );

        if (updatedRows == 0) {
            throw new NotFoundException(
                    "Фильм с id = " + film.getId() + " не найден"
            );
        }

        jdbc.update(
                "DELETE FROM film_genres WHERE film_id = ?",
                film.getId()
        );

        saveGenres(film.getId(), film.getGenres());

        jdbc.update(
                "DELETE FROM film_directors WHERE film_id = ?",
                film.getId()
        );

        saveFilmDirectors(film.getId(), film.getDirectors());

        return findById(film.getId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Не удалось прочитать обновлённый фильм с id = "
                                        + film.getId()
                        )
                );
    }

    @Override
    public void delete(Long id) {
        String sql = "DELETE FROM films WHERE id = ?";
        jdbc.update(sql, id);
    }

    @Override
    public boolean addLike(Long filmId, Long userId) {
        String sql = """
            MERGE INTO likes AS target
            USING (VALUES (CAST(? AS BIGINT), CAST(? AS BIGINT))) AS incoming(film_id, user_id)
            ON target.film_id = incoming.film_id AND target.user_id = incoming.user_id
            WHEN NOT MATCHED THEN
                INSERT (film_id, user_id) VALUES (incoming.film_id, incoming.user_id)
            """;

        return jdbc.update(sql, filmId, userId) == 1;
    }

    @Override
    public boolean removeLike(Long filmId, Long userId) {
        String sql = """
                DELETE FROM likes
                WHERE film_id = ? AND user_id = ?
                """;

        return jdbc.update(sql, filmId, userId) == 1;
    }

    @Override
    public Collection<Film> findPopular(
            int count,
            Integer genreId,
            Integer year
    ) {
        StringBuilder sql = new StringBuilder(SELECT_FILMS);

        sql.append("""
            LEFT JOIN (
                SELECT film_id, COUNT(*) AS likes_count
                FROM likes
                GROUP BY film_id
            ) AS popularity ON popularity.film_id = f.id
            WHERE 1 = 1
            """);

        List<Object> parameters = new ArrayList<>();

        if (genreId != null) {
            sql.append("""
                AND EXISTS (
                    SELECT 1
                    FROM film_genres AS fg
                    WHERE fg.film_id = f.id
                      AND fg.genre_id = ?
                )
                """);

            parameters.add(genreId);
        }

        if (year != null) {
            sql.append("""
                AND EXTRACT(YEAR FROM f.release_date) = ?
                """);

            parameters.add(year);
        }

        sql.append("""
            ORDER BY COALESCE(popularity.likes_count, 0) DESC,
                     f.id ASC
            LIMIT ?
            """);

        parameters.add(count);

        List<Film> films = jdbc.query(
                sql.toString(),
                mapper,
                parameters.toArray()
        );

        loadRelations(films);

        return films;
    }

    @Override
    public Collection<Film> findRecommendations(Long id) {
        String sql = """
                WITH ranked_users AS (
                    SELECT peer.user_id,
                           DENSE_RANK() OVER (ORDER BY COUNT(*) DESC) AS place
                    FROM likes AS mine
                    JOIN likes AS peer ON peer.film_id = mine.film_id
                    WHERE mine.user_id = ?
                      AND peer.user_id <> mine.user_id
                    GROUP BY peer.user_id
                ),
                recommended_films AS (
                    SELECT DISTINCT candidate.film_id
                    FROM ranked_users AS ranked
                    JOIN likes AS candidate ON candidate.user_id = ranked.user_id
                    WHERE ranked.place = 1
                )
                """ + SELECT_FILMS + """
                JOIN recommended_films AS rec ON rec.film_id = f.id
                LEFT JOIN likes AS own_like ON own_like.film_id = f.id AND own_like.user_id = ?
                WHERE own_like.film_id IS NULL
                ORDER BY f.id
                """;

        List<Film> films = jdbc.query(sql, mapper, id, id);
        loadRelations(films);
        return films;
    }

    private void saveGenres(Long filmId, Collection<Genre> genres) {
        String sql = """
                INSERT INTO film_genres (film_id, genre_id)
                VALUES (?, ?)
                """;

        for (Genre genre : genres) {
            jdbc.update(sql, filmId, genre.getId());
        }
    }

    private void saveFilmDirectors(Long filmId, Collection<Director> directors) {
        String sql = """
                INSERT INTO film_directors (film_id, director_id)
                VALUES (?, ?)
                """;

        for (Director director : directors) {
            jdbc.update(sql, filmId, director.getId());
        }
    }

    private void loadRelations(Collection<Film> films) {
        if (films.isEmpty()) {
            return;
        }

        Map<Long, Film> filmsById = new HashMap<>();

        for (Film film : films) {
            film.getGenres().clear();
            film.getLikes().clear();
            film.getDirectors().clear();
            filmsById.put(film.getId(), film);
        }

        String placeholders = String.join(
                ", ",
                Collections.nCopies(filmsById.size(), "?")
        );

        Object[] filmIds = filmsById.keySet().toArray();

        String genresSql = """
                SELECT fg.film_id, g.id, g.name
                FROM film_genres AS fg
                JOIN genres AS g ON fg.genre_id = g.id
                WHERE fg.film_id IN (%s)
                ORDER BY fg.film_id, g.id
                """.formatted(placeholders);

        jdbc.query(genresSql, (RowCallbackHandler) rs -> {
            Long filmId = rs.getLong("film_id");
            Genre genre = genreMapper.mapRow(rs, 0);

            filmsById.get(filmId).getGenres().add(genre);
        }, filmIds);

        String likesSql = """
                SELECT film_id, user_id
                FROM likes
                WHERE film_id IN (%s)
                """.formatted(placeholders);

        jdbc.query(likesSql, (RowCallbackHandler) rs -> {
            Long filmId = rs.getLong("film_id");
            Long userId = rs.getLong("user_id");

            filmsById.get(filmId).getLikes().add(userId);
        }, filmIds);

        String directorsSql = """
                SELECT fd.film_id, d.id, d.name
                FROM film_directors AS fd
                JOIN directors AS d ON fd.director_id = d.id
                WHERE fd.film_id IN (%s)
                ORDER BY fd.film_id, d.id
                """.formatted(placeholders);

        jdbc.query(directorsSql, (RowCallbackHandler) rs -> {
            Long filmId = rs.getLong("film_id");
            Director director = new Director(rs.getLong("id"), rs.getString("name"));

            filmsById.get(filmId).getDirectors().add(director);
        }, filmIds);
    }

    @Override
    public Collection<Film> findCommonFilms(long userId, long friendId) {
        String sql = SELECT_FILMS + """
                JOIN likes AS first_like ON first_like.film_id = f.id AND first_like.user_id = ?
                JOIN likes AS second_like ON second_like.film_id = f.id AND second_like.user_id = ?
                JOIN (
                    SELECT film_id, COUNT(*) AS likes_count
                    FROM likes
                    GROUP BY film_id
                ) AS popularity ON popularity.film_id = f.id
                ORDER BY popularity.likes_count DESC, f.id ASC
                """;

        List<Film> films = jdbc.query(sql, mapper, userId, friendId);
        loadRelations(films);
        return films;
    }

    public Collection<Film> findFilmsByDirector(Long directorId, String sortBy) {
        String orderBy;

        if ("year".equals(sortBy)) {
            orderBy = "f.release_date, f.id";
        } else {
            orderBy = "COALESCE(popularity.likes_count, 0) DESC, f.id";
        }

        String sql = SELECT_FILMS + """
                JOIN film_directors AS fd ON fd.film_id = f.id
                LEFT JOIN (
                    SELECT film_id, COUNT(*) AS likes_count
                    FROM likes
                    GROUP BY film_id
                ) AS popularity ON popularity.film_id = f.id
                WHERE fd.director_id = ?
                ORDER BY """ + " " + orderBy;

        List<Film> films = jdbc.query(sql, mapper, directorId);
        loadRelations(films);

        return films;
    }

    @Override
    public Collection<Film> search(String query, boolean byTitle, boolean byDirector) {
        String pattern = "%" + escapeLike(query) + "%";
        List<Object> params = new ArrayList<>();

        String where;
        if (byTitle && byDirector) {
            where = """
                    WHERE (
                        LOWER(f.name) LIKE LOWER(?) ESCAPE '\\'
                        OR EXISTS (
                            SELECT 1
                            FROM film_directors AS fd
                            JOIN directors AS d ON d.id = fd.director_id
                            WHERE fd.film_id = f.id AND LOWER(d.name) LIKE LOWER(?) ESCAPE '\\'
                        )
                    )
                    """;
            params.add(pattern);
            params.add(pattern);
        } else if (byTitle) {
            where = """
                    WHERE LOWER(f.name) LIKE LOWER(?) ESCAPE '\\'
                    """;
            params.add(pattern);
        } else {
            where = """
                    WHERE EXISTS (
                        SELECT 1
                        FROM film_directors AS fd
                        JOIN directors AS d ON d.id = fd.director_id
                        WHERE fd.film_id = f.id AND LOWER(d.name) LIKE LOWER(?) ESCAPE '\\'
                    )
                    """;
            params.add(pattern);
        }

        String sql = SELECT_FILMS + """
                LEFT JOIN (
                    SELECT film_id, COUNT(*) AS likes_count
                    FROM likes
                    GROUP BY film_id
                ) AS popularity ON popularity.film_id = f.id
                """ + where + """
                ORDER BY COALESCE(popularity.likes_count, 0) DESC, f.id ASC
                """;

        List<Film> films = jdbc.query(sql, mapper, params.toArray());
        loadRelations(films);

        return films;
    }

    private String escapeLike(String query) {
        return query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
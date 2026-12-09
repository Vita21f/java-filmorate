package ru.yandex.practicum.filmorate.storage.review;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.mapper.ReviewRowMapper;
import ru.yandex.practicum.filmorate.model.Review;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

@Repository
public class ReviewDbStorage implements ReviewStorage {

    private static final String SELECT_REVIEWS = """
            SELECT
                r.review_id,
                r.content,
                r.is_positive,
                r.user_id,
                r.film_id,
                COALESCE(v.useful, 0) AS useful
            FROM reviews AS r
            LEFT JOIN (
                SELECT review_id, SUM(rating) AS useful
                FROM review_ratings
                GROUP BY review_id
            ) AS v ON v.review_id = r.review_id
            """;

    private final JdbcTemplate jdbc;
    private final ReviewRowMapper mapper;

    public ReviewDbStorage(JdbcTemplate jdbc, ReviewRowMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public Review create(Review review) {
        String sql = """
                INSERT INTO reviews
                    (content, is_positive, user_id, film_id)
                VALUES (?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    sql, new String[]{"review_id"}
            );

            statement.setString(1, review.getContent());
            statement.setBoolean(2, review.getIsPositive());
            statement.setLong(3, review.getUserId());
            statement.setLong(4, review.getFilmId());

            return statement;
        }, keyHolder);

        Number id = keyHolder.getKey();

        if (id == null) {
            throw new IllegalStateException(
                    "База данных не вернула ID отзыва"
            );
        }

        return findById(id.longValue()).orElseThrow();
    }

    @Override
    public Review update(Review review) {
        String sql = """
                UPDATE reviews
                SET content = ?, is_positive = ?
                WHERE review_id = ?
                """;

        int updated = jdbc.update(
                sql,
                review.getContent(),
                review.getIsPositive(),
                review.getReviewId()
        );

        if (updated == 0) {
            throw new NotFoundException("Отзыв не найден");
        }

        return findById(review.getReviewId()).orElseThrow();
    }

    @Override
    public Optional<Review> findById(Long id) {
        String sql = SELECT_REVIEWS + " WHERE r.review_id = ?";

        try {
            return Optional.ofNullable(
                    jdbc.queryForObject(sql, mapper, id)
            );
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<Review> findAll(Long filmId, int count) {
        String sql = SELECT_REVIEWS
                + (filmId == null ? "" : " WHERE r.film_id = ?")
                + " ORDER BY useful DESC, r.review_id ASC LIMIT ?";

        if (filmId == null) {
            return jdbc.query(sql, mapper, count);
        }

        return jdbc.query(sql, mapper, filmId, count);
    }

    @Override
    public void delete(Long id) {
        jdbc.update("DELETE FROM reviews WHERE review_id = ?", id);
    }

    @Override
    public void setRating(Long reviewId, Long userId, int rating) {
        String sql = """
                MERGE INTO review_ratings
                    (review_id, user_id, rating)
                KEY (review_id, user_id)
                VALUES (?, ?, ?)
                """;

        jdbc.update(sql, reviewId, userId, rating);
    }

    @Override
    public void removeRating(Long reviewId, Long userId, int rating) {
        String sql = """
                DELETE FROM review_ratings
                WHERE review_id = ?
                  AND user_id = ?
                  AND rating = ?
                """;

        jdbc.update(sql, reviewId, userId, rating);
    }
}
package ru.yandex.practicum.filmorate.storage.review;

import ru.yandex.practicum.filmorate.model.Review;

import java.util.List;
import java.util.Optional;

public interface ReviewStorage {

    Review create(Review review);

    Review update(Review review);

    Optional<Review> findById(Long id);

    List<Review> findAll(Long filmId, int count);

    void delete(Long id);

    void setRating(Long reviewId, Long userId, int rating);

    void removeRating(Long reviewId, Long userId, int rating);
}
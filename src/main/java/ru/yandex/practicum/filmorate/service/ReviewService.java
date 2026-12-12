package ru.yandex.practicum.filmorate.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Review;
import ru.yandex.practicum.filmorate.storage.review.ReviewStorage;

import java.util.List;

@Service
public class ReviewService {

    private final ReviewStorage reviewStorage;
    private final UserService userService;
    private final FilmService filmService;

    public ReviewService(
            ReviewStorage reviewStorage,
            UserService userService,
            FilmService filmService
    ) {
        this.reviewStorage = reviewStorage;
        this.userService = userService;
        this.filmService = filmService;
    }

    public Review create(Review review) {
        validateContent(review);

        if (review.getUserId() == null || review.getFilmId() == null) {
            throw new ValidationException(
                    "Необходимо указать автора и фильм"
            );
        }

        userService.getById(review.getUserId());
        filmService.getById(review.getFilmId());

        return reviewStorage.create(review);
    }

    public Review update(Review review) {
        if (review.getReviewId() == null) {
            throw new ValidationException(
                    "Для обновления нужен reviewId"
            );
        }

        validateContent(review);
        getById(review.getReviewId());

        return reviewStorage.update(review);
    }

    public Review getById(Long id) {
        return reviewStorage.findById(id)
                .orElseThrow(() -> new NotFoundException(
                        "Отзыв с id = " + id + " не найден"
                ));
    }

    public List<Review> findAll(Long filmId, int count) {
        if (count <= 0) {
            throw new ValidationException(
                    "Количество отзывов должно быть положительным"
            );
        }

        if (filmId != null && filmId <= 0) {
            throw new ValidationException(
                    "Идентификатор фильма должен быть положительным"
            );
        }

        return reviewStorage.findAll(filmId, count);
    }

    @Transactional
    public void delete(Long id) {
        getById(id);
        reviewStorage.delete(id);
    }

    @Transactional
    public void addLike(Long reviewId, Long userId) {
        setRating(reviewId, userId, 1);
    }

    @Transactional
    public void addDislike(Long reviewId, Long userId) {
        setRating(reviewId, userId, -1);
    }

    @Transactional
    public void removeLike(Long reviewId, Long userId) {
        removeRating(reviewId, userId, 1);
    }

    @Transactional
    public void removeDislike(Long reviewId, Long userId) {
        removeRating(reviewId, userId, -1);
    }

    private void setRating(Long reviewId, Long userId, int rating) {
        getById(reviewId);
        userService.getById(userId);

        reviewStorage.setRating(reviewId, userId, rating);
    }

    private void removeRating(Long reviewId, Long userId, int rating) {
        getById(reviewId);
        userService.getById(userId);

        reviewStorage.removeRating(reviewId, userId, rating);
    }

    private void validateContent(Review review) {
        if (review.getContent() == null
                || review.getContent().isBlank()) {
            throw new ValidationException(
                    "Содержание отзыва не может быть пустым"
            );
        }

        if (review.getIsPositive() == null) {
            throw new ValidationException(
                    "Необходимо указать isPositive"
            );
        }
    }
}
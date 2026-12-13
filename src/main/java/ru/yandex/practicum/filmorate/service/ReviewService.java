package ru.yandex.practicum.filmorate.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Review;
import ru.yandex.practicum.filmorate.storage.review.ReviewStorage;
import ru.yandex.practicum.filmorate.model.FeedEvent.EventType;
import ru.yandex.practicum.filmorate.model.FeedEvent.Operation;
import ru.yandex.practicum.filmorate.storage.feed.FeedDbStorage;

import java.util.List;

@Service
public class ReviewService {

    private final ReviewStorage reviewStorage;
    private final UserService userService;
    private final FilmService filmService;
    private final FeedDbStorage feedStorage;

    public ReviewService(
            ReviewStorage reviewStorage,
            UserService userService,
            FilmService filmService,
            FeedDbStorage feedStorage
    ) {
        this.reviewStorage = reviewStorage;
        this.userService = userService;
        this.filmService = filmService;
        this.feedStorage = feedStorage;
    }

    @Transactional
    public Review create(Review review) {
        validateContent(review);

        if (review.getUserId() == null || review.getFilmId() == null) {
            throw new ValidationException(
                    "Необходимо указать автора и фильм"
            );
        }

        userService.getById(review.getUserId());
        filmService.getById(review.getFilmId());

        Review savedReview = reviewStorage.create(review);

        feedStorage.record(
                savedReview.getUserId(),
                EventType.REVIEW,
                Operation.ADD,
                savedReview.getReviewId()
        );

        return savedReview;
    }

    @Transactional
    public Review update(Review review) {
        if (review.getReviewId() == null) {
            throw new ValidationException(
                    "Для обновления нужен reviewId"
            );
        }

        validateContent(review);
        getById(review.getReviewId());

        Review updatedReview = reviewStorage.update(review);

        feedStorage.record(
                updatedReview.getUserId(),
                EventType.REVIEW,
                Operation.UPDATE,
                updatedReview.getReviewId()
        );

        return updatedReview;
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
        Review review = getById(id);

        reviewStorage.delete(id);

        feedStorage.record(
                review.getUserId(),
                EventType.REVIEW,
                Operation.REMOVE,
                review.getReviewId()
        );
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
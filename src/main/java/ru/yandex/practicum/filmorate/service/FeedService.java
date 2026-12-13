package ru.yandex.practicum.filmorate.service;

import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.FeedEvent;
import ru.yandex.practicum.filmorate.storage.feed.FeedDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import java.util.List;

@Service
public class FeedService {

    private final FeedDbStorage feedStorage;
    private final UserDbStorage userStorage;

    public FeedService(FeedDbStorage feedStorage, UserDbStorage userStorage) {
        this.feedStorage = feedStorage;
        this.userStorage = userStorage;
    }

    public List<FeedEvent> getFeed(long userId) {
        if (userId <= 0) {
            throw new ValidationException("Идентификатор пользователя должен быть положительным");
        }

        if (!userStorage.existsById(userId)) {
            throw new NotFoundException("Пользователь с id = " + userId + " не найден");
        }

        return feedStorage.findByUserId(userId);
    }
}
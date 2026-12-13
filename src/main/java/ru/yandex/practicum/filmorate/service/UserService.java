package ru.yandex.practicum.filmorate.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.feed.FeedDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;
import ru.yandex.practicum.filmorate.model.FeedEvent.EventType;
import ru.yandex.practicum.filmorate.model.FeedEvent.Operation;

import java.util.Collection;

@Service
public class UserService {
    private final UserStorage userStorage;
    private final FilmStorage filmStorage;
    private final FeedDbStorage feedStorage;

    @Autowired
    public UserService(
            @Qualifier("userDbStorage") UserStorage userStorage,
            @Qualifier("filmDbStorage") FilmStorage filmStorage,
            FeedDbStorage feedStorage
    ) {
        this.userStorage = userStorage;
        this.filmStorage = filmStorage;
        this.feedStorage = feedStorage;
    }

    public Collection<User> findAll() {
        return userStorage.findAll();
    }

    public User getById(Long id) {
        return userStorage.findById(id)
                .orElseThrow(() -> new NotFoundException("Пользователь с id = " + id + " не найден"));
    }

    public User create(User user) {
        user.setName(getDisplayName(user));
        return userStorage.create(user);
    }

    public User update(User newUser) {
        if (newUser.getId() == null) {
            throw new ValidationException("Поле id обязательно для обновления");
        }

        User oldUser = getById(newUser.getId());

        oldUser.setEmail(newUser.getEmail());
        oldUser.setLogin(newUser.getLogin());
        oldUser.setBirthday(newUser.getBirthday());
        oldUser.setName(getDisplayName(newUser));
        return userStorage.update(oldUser);
    }

    @Transactional
    public void addFriend(Long userId, Long friendId) {
        if (userId.equals(friendId)) {
            throw new ValidationException(
                    "Нельзя добавить самого себя в друзья"
            );
        }

        getById(userId);
        getById(friendId);

        if (userStorage.addFriend(userId, friendId)) {
            feedStorage.record(userId, EventType.FRIEND, Operation.ADD, friendId);
        }
    }

    @Transactional
    public void removeFriend(Long userId, Long friendId) {
        getById(userId);
        getById(friendId);

        if (userStorage.removeFriend(userId, friendId)) {
            feedStorage.record(userId, EventType.FRIEND, Operation.REMOVE, friendId);
        }
    }

    public Collection<User> getFriends(Long userId) {
        checkUserExists(userId);

        return userStorage.findFriends(userId);
    }

    public Collection<User> getCommonFriends(Long userId, Long otherId) {
        checkUserExists(userId);
        checkUserExists(otherId);

        return userStorage.findCommonFriends(userId, otherId);
    }

    private void checkUserExists(Long id) {
        if (!userStorage.existsById(id)) {
            throw new NotFoundException(
                    "Пользователь с id = " + id + " не найден"
            );
        }
    }

    public void delete(Long id) {
        getById(id);
        userStorage.delete(id);
    }

    private String getDisplayName(User user) {
        if (user.getName() == null || user.getName().isBlank()) {
            return user.getLogin();
        }
        return user.getName();
    }

    public Collection<Film> getRecommendations(Long id) {
        if (id <= 0) {
            throw new ValidationException("ID пользователя должен быть положительным");
        }
        getById(id);
        return filmStorage.findRecommendations(id);
    }
}

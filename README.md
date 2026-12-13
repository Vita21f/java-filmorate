# Filmorate

Filmorate - REST API для поиска фильмов и обмена впечатлениями. Пользователи могут добавлять друзей, ставить лайки, писать отзывы и получать рекомендации на основе общих вкусов

## Запуск

Для сборки нужны JDK 21 и Maven. Выполните команды из корня проекта

```shell
mvn clean verify
mvn spring-boot:run
```

После запуска откройте [список жанров](http://localhost:8080/genres), чтобы проверить доступность API. Справочник жанров заполняется при старте, поэтому запрос работает и на новой базе

Приложение использует Spring Boot, Spring JDBC и файловую базу H2. Профиль `test` использует отдельную H2 в памяти

## Основные запросы

Все пути указаны относительно `http://localhost:8080`

| Метод и путь | Назначение |
|---|---|
| `GET /films/popular?count=10&genreId=2&year=2020` | Популярные фильмы по числу лайков. Жанр и год можно указать вместе, по отдельности или пропустить |
| `GET /films/search?query=крад&by=title,director` | Поиск по подстроке без учёта регистра. Параметр `by` принимает `title`, `director` или оба значения через запятую |
| `GET /films/director/1?sortBy=year` | Фильмы режиссёра. Обязательная сортировка по году (`year`) или лайкам (`likes`) |
| `GET /films/common?userId=1&friendId=2` | Фильмы, которые понравились обоим пользователям, в порядке убывания популярности |
| `GET /users/1/recommendations` | Фильмы от пользователей с наибольшим числом общих лайков. Уже понравившиеся фильмы исключаются |
| `GET /users/1/feed` | Действия пользователя от ранних к поздним |
| `GET /reviews?filmId=1&count=10` | Отзывы по убыванию полезности. Без `filmId` возвращаются отзывы обо всех фильмах |

Для популярных фильмов и отзывов значение `count` по умолчанию равно 10. Для фильтра `year` допустимы целые числа от 1 до 9999

### Фильмы, пользователи и режиссёры

Для ресурсов `/films`, `/users` и `/directors` доступны одинаковые операции

| Метод | Путь на примере фильмов | Операция |
|---|---|---|
| GET | `/films` | Получить список |
| GET | `/films/{id}` | Получить запись по ID |
| POST | `/films` | Создать запись |
| PUT | `/films` | Обновить запись с ID из тела запроса |
| DELETE | `/films/{id}` | Удалить запись |

Справочники жанров и рейтингов MPA доступны по `GET /genres` и `GET /mpa`. Чтобы получить одну запись, добавьте к пути `/{id}`

### Дружба, лайки и отзывы

| Путь | Методы и действие |
|---|---|
| `/users/{id}/friends/{friendId}` | PUT - добавить друга, DELETE - удалить |
| `/users/{id}/friends` | GET - получить список друзей |
| `/users/{id}/friends/common/{otherId}` | GET - получить общих друзей |
| `/films/{id}/like/{userId}` | PUT - поставить лайк, DELETE - снять |
| `/reviews` | POST - создать отзыв, PUT - изменить |
| `/reviews/{id}` | GET - получить отзыв, DELETE - удалить |
| `/reviews/{id}/like/{userId}` | PUT - отметить отзыв полезным, DELETE - снять отметку |
| `/reviews/{id}/dislike/{userId}` | PUT - отметить отзыв бесполезным, DELETE - снять отметку |

## Схема базы данных

![Схема базы данных Filmorate](docs/filmorate.png)

### Как хранятся данные

- У каждого фильма один рейтинг MPA. Таблицы `film_genres` и `film_directors` связывают фильмы с жанрами и режиссёрами
- Дружба направленная. Строка в `friendship` добавляет `friend_id` в список друзей `user_id`. При взаимном добавлении обе записи переходят из `PENDING` в `CONFIRMED`. При удалении одной связи обратная снова становится `PENDING`
- Составной ключ `likes` разрешает один лайк на пару «фильм - пользователь». Каждый успешный PUT лайка создаёт событие в ленте, включая повторный запрос. Снятие лайка создаёт событие только при удалении существующей записи
- Поле `reviews.is_positive` отражает отношение автора к фильму. Полезность отзыва рассчитывается как сумма оценок из `review_ratings`. Каждый пользователь может оставить одну оценку на отзыв, +1 или -1
- В `feed_events` поле `user_id` указывает автора действия. Значение `entity_id` зависит от типа события - ID фильма для `LIKE`, друга для `FRIEND` и отзыва для `REVIEW`. Время хранится в миллисекундах Unix. При совпадении времени порядок задаёт `event_id`

<details>
<summary>Исходник схемы для dbdiagram.io (DBML)</summary>

```dbml
Table mpa {
  id bigint [pk]
  name varchar [not null]
}
Table genres {
  id bigint [pk]
  name varchar [not null]
}
Table users {
  id bigint [pk, increment]
  email varchar [not null]
  login varchar [not null]
  name varchar
  birthday date
}
Table films {
  id bigint [pk, increment]
  name varchar [not null]
  description varchar(200)
  release_date date [not null]
  duration int [not null]
  mpa_id bigint [not null, ref: > mpa.id]
}
Table friendship {
  user_id bigint [not null, ref: > users.id]
  friend_id bigint [not null, ref: > users.id]
  status varchar [not null]

  indexes {
    (user_id, friend_id) [pk]
  }
}
Table likes {
  film_id bigint [not null, ref: > films.id]
  user_id bigint [not null, ref: > users.id]

  indexes {
    (film_id, user_id) [pk]
  }
}
Table film_genres {
  film_id bigint [not null, ref: > films.id]
  genre_id bigint [not null, ref: > genres.id]

  indexes {
    (film_id, genre_id) [pk]
  }
}
Table directors {
  id int [pk, increment]
  name varchar(255) [not null]
}
Table film_directors {
  film_id int [not null, ref: > films.id]
  director_id int [not null, ref: > directors.id]

  indexes {
    (film_id, director_id) [pk]
  }
}
Table reviews {
  review_id bigint [pk, increment]
  content clob [not null]
  is_positive boolean [not null]
  user_id bigint [not null, ref: > users.id]
  film_id bigint [not null, ref: > films.id]
}
Table review_ratings {
  review_id bigint [not null, ref: > reviews.review_id]
  user_id bigint [not null, ref: > users.id]
  rating smallint [not null]

  indexes {
    (review_id, user_id) [pk]
  }
}
Table feed_events {
  event_id bigint [pk, increment]
  occurred_at bigint [not null]
  user_id bigint [not null, ref: > users.id]
  event_type varchar(10) [not null]
  operation varchar(10) [not null]
  entity_id bigint [not null]

  indexes {
    (user_id, occurred_at, event_id) [name: 'idx_feed_user_time']
  }
}
```

</details>

## Обновление локальной базы

По умолчанию H2 сохраняет данные в `./db/filmorate.mv.db` относительно рабочего каталога приложения

1. Остановите приложение и сохраните резервную копию каталога `db`
2. Запустите обновлённое приложение из того же рабочего каталога
3. Проверьте ранее созданные фильмы, пользователей и их связи через API

При переходе с версии с семью таблицами [schema.sql](src/main/resources/schema.sql) создаёт пять новых таблиц и индекс ленты. Отдельные скрипты миграции для этого перехода не нужны. При каждом запуске [data.sql](src/main/resources/data.sql) обновляет справочники жанров и рейтингов MPA
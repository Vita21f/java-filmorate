package ru.yandex.practicum.filmorate.storage.director;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Director;

import java.sql.PreparedStatement;
import java.util.Collection;
import java.util.Optional;

@Repository
public class DirectorDbStorage implements DirectorStorage {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Director> MAPPER = (rs, rowNum) ->
            new Director(rs.getLong("id"), rs.getString("name"));

    public DirectorDbStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Collection<Director> findAll() {
        String sql = "SELECT id, name FROM directors ORDER BY id";
        return jdbc.query(sql, MAPPER);
    }

    @Override
    public Optional<Director> findById(Long id) {
        String sql = "SELECT id, name FROM directors WHERE id = ?";
        try {
            return Optional.ofNullable(jdbc.queryForObject(sql, MAPPER, id));
        } catch (EmptyResultDataAccessException exception) {
            return Optional.empty();
        }
    }

    @Override
    public Director create(Director director) {
        String sql = "INSERT INTO directors (name) VALUES (?)";

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement statement =
                    connection.prepareStatement(sql, new String[]{"id"});

            statement.setString(1, director.getName());

            return statement;
        }, keyHolder);

        director.setId(keyHolder.getKey().longValue());

        return director;
    }

    @Override
    public Director update(Director director) {
        String sql = "UPDATE directors SET name = ? WHERE id = ?";

        int updatedRows = jdbc.update(sql, director.getName(), director.getId());

        if (updatedRows == 0) {
            throw new NotFoundException(
                    "Режиссёр с id = " + director.getId() + " не найден"
            );
        }

        return director;
    }

    @Override
    public void delete(Long id) {
        jdbc.update("DELETE FROM directors WHERE id = ?", id);
    }
}

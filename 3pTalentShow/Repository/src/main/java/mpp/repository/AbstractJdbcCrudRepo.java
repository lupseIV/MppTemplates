package mpp.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Plain JDBC implementation of CrudRepository.
 * Use this instead of AbstractHibernateCrudRepo when the exam forbids ORM
 * or when you need full control over SQL.
 *
 * HOW TO USE — extend per entity and implement the abstract methods:
 *
 *   public class PlayerRepo extends AbstractJdbcCrudRepo<Player, Long> {
 *
 *       @Override protected String getTableName()  { return "players"; }
 *       @Override protected String getIdColumn()   { return "id"; }
 *       @Override protected Long   getId(Player p) { return p.getId(); }
 *
 *       @Override
 *       protected String getInsertSql() {
 *           return "INSERT INTO players (username, password) VALUES (?, ?)";
 *       }
 *       @Override
 *       protected void setInsertParams(PreparedStatement ps, Player p) throws SQLException {
 *           ps.setString(1, p.getUsername());
 *           ps.setString(2, p.getPassword());
 *       }
 *
 *       @Override
 *       protected String getUpdateSql() {
 *           return "UPDATE players SET username=?, password=? WHERE id=?";
 *       }
 *       @Override
 *       protected void setUpdateParams(PreparedStatement ps, Player p) throws SQLException {
 *           ps.setString(1, p.getUsername());
 *           ps.setString(2, p.getPassword());
 *           ps.setLong(3, p.getId());
 *       }
 *
 *       @Override
 *       protected Player mapRow(ResultSet rs) throws SQLException {
 *           Player p = new Player();
 *           p.setId(rs.getLong("id"));
 *           p.setUsername(rs.getString("username"));
 *           p.setPassword(rs.getString("password"));
 *           return p;
 *       }
 *
 *       // Custom query beyond CRUD:
 *       public Optional<Player> findByUsername(String username) {
 *           String sql = "SELECT * FROM players WHERE username = ?";
 *           try (Connection c = JdbcUtils.getConnection();
 *                PreparedStatement ps = c.prepareStatement(sql)) {
 *               ps.setString(1, username);
 *               ResultSet rs = ps.executeQuery();
 *               return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
 *           } catch (SQLException e) {
 *               throw new RuntimeException("findByUsername failed", e);
 *           }
 *       }
 *   }
 *
 * @param <T>  entity type
 * @param <ID> primary key type (Long for most exams)
 */
public abstract class AbstractJdbcCrudRepo<T, ID extends Serializable>
        implements CrudRepository<T, ID> {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    // -------------------------------------------------------------------------
    // Abstract methods — implement these in each concrete repo
    // -------------------------------------------------------------------------

    /** Table name, e.g. "players", "games" */
    protected abstract String getTableName();

    /** Primary key column name, e.g. "id" */
    protected abstract String getIdColumn();

    /** Extract the ID from an entity instance */
    protected abstract ID getId(T entity);

    /** INSERT SQL with ? placeholders — generated key is retrieved automatically */
    protected abstract String getInsertSql();

    /** Set INSERT PreparedStatement parameters in the same order as getInsertSql() */
    protected abstract void setInsertParams(PreparedStatement ps, T entity) throws SQLException;

    /** UPDATE SQL with ? placeholders — ID must be the last parameter */
    protected abstract String getUpdateSql();

    /** Set UPDATE PreparedStatement parameters in the same order as getUpdateSql() */
    protected abstract void setUpdateParams(PreparedStatement ps, T entity) throws SQLException;

    /** Map a ResultSet row to an entity instance */
    protected abstract T mapRow(ResultSet rs) throws SQLException;

    // -------------------------------------------------------------------------
    // CrudRepository implementation
    // -------------------------------------------------------------------------

    @Override
    public T save(T entity) {
        log.debug("Saving to {}: {}", getTableName(), entity);
        String sql = getInsertSql();
        try (Connection c = JdbcUtils.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            setInsertParams(ps, entity);
            ps.executeUpdate();
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) {
                log.debug("Generated key: {}", keys.getObject(1));
            }
            return entity;
        } catch (SQLException e) {
            log.error("Save failed on {}", getTableName(), e);
            throw new RuntimeException("Save failed", e);
        }
    }

    @Override
    public Optional<T> findById(ID id) {
        log.debug("Finding {} by {}={}", getTableName(), getIdColumn(), id);
        String sql = "SELECT * FROM " + getTableName() + " WHERE " + getIdColumn() + " = ?";
        try (Connection c = JdbcUtils.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, id);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
        } catch (SQLException e) {
            log.error("FindById failed on {}", getTableName(), e);
            throw new RuntimeException("FindById failed", e);
        }
    }

    @Override
    public List<T> findAll() {
        log.debug("Finding all from {}", getTableName());
        String sql = "SELECT * FROM " + getTableName();
        try (Connection c = JdbcUtils.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ResultSet rs = ps.executeQuery();
            List<T> results = new ArrayList<>();
            while (rs.next()) {
                results.add(mapRow(rs));
            }
            log.debug("Found {} rows in {}", results.size(), getTableName());
            return results;
        } catch (SQLException e) {
            log.error("FindAll failed on {}", getTableName(), e);
            throw new RuntimeException("FindAll failed", e);
        }
    }

    @Override
    public void update(T entity) {
        log.debug("Updating {} id={}", getTableName(), getId(entity));
        try (Connection c = JdbcUtils.getConnection();
             PreparedStatement ps = c.prepareStatement(getUpdateSql())) {
            setUpdateParams(ps, entity);
            int rows = ps.executeUpdate();
            log.debug("Updated {} row(s) in {}", rows, getTableName());
        } catch (SQLException e) {
            log.error("Update failed on {}", getTableName(), e);
            throw new RuntimeException("Update failed", e);
        }
    }

    @Override
    public void delete(ID id) {
        log.debug("Deleting {} {}={}", getTableName(), getIdColumn(), id);
        String sql = "DELETE FROM " + getTableName() + " WHERE " + getIdColumn() + " = ?";
        try (Connection c = JdbcUtils.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, id);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                log.warn("Delete matched 0 rows in {} for {}={}", getTableName(), getIdColumn(), id);
            } else {
                log.debug("Deleted {} row(s) from {}", rows, getTableName());
            }
        } catch (SQLException e) {
            log.error("Delete failed on {}", getTableName(), e);
            throw new RuntimeException("Delete failed", e);
        }
    }
}

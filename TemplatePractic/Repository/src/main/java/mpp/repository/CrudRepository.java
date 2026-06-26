package mpp.repository;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;

/**
 * Generic CRUD contract. Implement directly for mock/in-memory repos,
 * or extend AbstractHibernateCrudRepo for Hibernate-backed persistence.
 *
 * @param <T>  entity type
 * @param <ID> primary key type (must be Serializable)
 */
public interface CrudRepository<T, ID extends Serializable> {

    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    void update(T entity);

    void delete(ID id);
}

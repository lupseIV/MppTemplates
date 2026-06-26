package mpp.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import mpp.model.Identifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;

/**
 * Base CRUD repo using Spring-managed EntityManager.
 * No manual sessions, no manual transactions — @Transactional on the service layer handles it.
 */
public abstract class AbstractHibernateCrudRepo<T extends Identifiable<ID>, ID extends Serializable>
        implements CrudRepository<T, ID> {

    protected final Logger log = LoggerFactory.getLogger(getClass());
    private final Class<T> type;

    @PersistenceContext
    protected EntityManager em;

    protected AbstractHibernateCrudRepo(Class<T> type) {
        this.type = type;
    }

    @Override
    public T save(T entity) {
        if (entity.getId() == null) {
            em.persist(entity);
            return entity;
        } else {
            return em.merge(entity);
        }
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(em.find(type, id));
    }

    @Override
    public List<T> findAll() {
        return em.createQuery("from " + type.getSimpleName(), type).getResultList();
    }

    @Override
    public void update(T entity) {
        em.merge(entity);
    }

    @Override
    public void delete(ID id) {
        T entity = em.find(type, id);
        if (entity != null) em.remove(entity);
    }
}

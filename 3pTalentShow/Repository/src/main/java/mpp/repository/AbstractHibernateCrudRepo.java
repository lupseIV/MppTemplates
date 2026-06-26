package mpp.repository;

import org.hibernate.Session;
import org.hibernate.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;

/**
 * Hibernate-backed implementation of CrudRepository.
 * Each operation opens its own session and transaction, then closes them.
 *
 * Extend this class for each entity repo and add custom HQL/Criteria queries:
 *
 *   public class GameRepo extends AbstractHibernateCrudRepo<Game, Long> {
 *       public GameRepo() { super(Game.class); }
 *
 *       public List<Game> findByStatus(String status) {
 *           try (Session s = getSession()) {
 *               return s.createQuery("from Game g where g.status = :s", Game.class)
 *                       .setParameter("s", status).list();
 *           }
 *       }
 *   }
 *
 * @param <T>  entity type
 * @param <ID> primary key type
 */
public abstract class AbstractHibernateCrudRepo<T, ID extends Serializable>
        implements CrudRepository<T, ID> {

    protected final Logger log = LoggerFactory.getLogger(getClass());
    private final Class<T> type;

    protected AbstractHibernateCrudRepo(Class<T> type) {
        this.type = type;
    }

    /** Convenience method for read-only operations — no transaction needed. */
    protected Session getSession() {
        return HibernateUtils.getSessionFactory().openSession();
    }

    @Override
    public T save(T entity) {
        log.debug("Saving {}", entity);
        Transaction tx = null;
        try (Session s = getSession()) {
            tx = s.beginTransaction();
            s.persist(entity);
            tx.commit();
            log.debug("Saved {}", entity);
            return entity;
        } catch (Exception e) {
            if (tx != null) tx.rollback();
            log.error("Error saving entity", e);
            throw new RuntimeException("Save failed", e);
        }
    }

    @Override
    public Optional<T> findById(ID id) {
        log.debug("Finding {} by id={}", type.getSimpleName(), id);
        try (Session s = getSession()) {
            return Optional.ofNullable(s.get(type, id));
        } catch (Exception e) {
            log.error("Error finding {} by id={}", type.getSimpleName(), id, e);
            throw new RuntimeException("FindById failed", e);
        }
    }

    @Override
    public List<T> findAll() {
        log.debug("Finding all {}", type.getSimpleName());
        try (Session s = getSession()) {
            return s.createQuery("from " + type.getSimpleName(), type).list();
        } catch (Exception e) {
            log.error("Error finding all {}", type.getSimpleName(), e);
            throw new RuntimeException("FindAll failed", e);
        }
    }

    @Override
    public void update(T entity) {
        log.debug("Updating {}", entity);
        Transaction tx = null;
        try (Session s = getSession()) {
            tx = s.beginTransaction();
            s.merge(entity);
            tx.commit();
            log.debug("Updated {}", entity);
        } catch (Exception e) {
            if (tx != null) tx.rollback();
            log.error("Error updating entity", e);
            throw new RuntimeException("Update failed", e);
        }
    }

    @Override
    public void delete(ID id) {
        log.debug("Deleting {} id={}", type.getSimpleName(), id);
        Transaction tx = null;
        try (Session s = getSession()) {
            tx = s.beginTransaction();
            T entity = s.get(type, id);
            if (entity != null) {
                s.remove(entity);
                log.debug("Deleted {} id={}", type.getSimpleName(), id);
            } else {
                log.warn("Delete skipped — {} id={} not found", type.getSimpleName(), id);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx != null) tx.rollback();
            log.error("Error deleting {} id={}", type.getSimpleName(), id, e);
            throw new RuntimeException("Delete failed", e);
        }
    }
}

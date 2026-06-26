package mpp.repository.impl;

import mpp.model.Organizer;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.OrganizerRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class OrganizerHibernateRepo extends AbstractHibernateCrudRepo<Organizer, Long>
    implements OrganizerRepository {

    public OrganizerHibernateRepo() {
        super(Organizer.class);
    }

    @Override
    public Optional<Organizer> findByUsername(String username) {
        log.info("Finding Organizer by username {}", username);
        try{
            return Optional.of(em.createQuery("select o from Organizer o where username = :username", Organizer.class)
                    .setParameter("username", username)
                    .getSingleResult());

        } catch (Exception e) {
            log.error("Error finding Organizer by username {}: {}", username, e.getMessage());
            return Optional.empty();
        }
    }
}

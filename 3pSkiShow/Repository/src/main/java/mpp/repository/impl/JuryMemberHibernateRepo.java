package mpp.repository.impl;

import mpp.model.JuryMember;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.JuryMemberRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JuryMemberHibernateRepo extends AbstractHibernateCrudRepo<JuryMember, Long>
    implements JuryMemberRepository {

    public JuryMemberHibernateRepo() {
        super(JuryMember.class);
    }

    @Override
    public Optional<JuryMember> findByUsername(String username) {
        log.debug("Finding jury member by username: {}", username);
        try {
            return Optional.of(em.createQuery(
                    "SELECT jm FROM JuryMember jm WHERE jm.username = :username", JuryMember.class)
                    .setParameter("username", username)
                    .getSingleResult());
        } catch (Exception e) {
            log.error("Eroare gasire memebru juriu {}",e.getMessage());
            return Optional.empty();
        }
    }
}

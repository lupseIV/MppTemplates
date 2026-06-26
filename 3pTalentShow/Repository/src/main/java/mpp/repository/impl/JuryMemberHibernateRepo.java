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
        try (var s = getSession()) {
            var result = s.createQuery("from JuryMember j where j.username = :u", JuryMember.class)
                    .setParameter("u", username)
                    .uniqueResult();
            return Optional.ofNullable(result);
        }
    }
}

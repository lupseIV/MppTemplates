package mpp.repository.impl;

import mpp.model.Grade;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.GradeRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class GradeHibernateRepo extends AbstractHibernateCrudRepo<Grade, Long>
        implements GradeRepository {

    public GradeHibernateRepo() {
        super(Grade.class);
    }

    @Override
    public List<Grade> findByJuryMemberId(Long juryMemberId) {
        try (var s = getSession()) {
            return s.createQuery(
                "from Grade g where g.juryMember.id = :jid", Grade.class)
                .setParameter("jid", juryMemberId)
                .list();
        }
    }

    @Override
    public List<Grade> findByParticipantId(Long participantId) {
        try (var s = getSession()) {
            return s.createQuery(
                "from Grade g where g.participant.id = :pid", Grade.class)
                .setParameter("pid", participantId)
                .list();
        }
    }

    @Override
    public boolean existsByJuryMemberIdAndParticipantId(Long juryMemberId, Long participantId) {
        try (var s = getSession()) {
            Long count = s.createQuery(
                "select count(g) from Grade g where g.juryMember.id = :jid and g.participant.id = :pid",
                Long.class)
                .setParameter("jid", juryMemberId)
                .setParameter("pid", participantId)
                .uniqueResult();
            return count != null && count > 0;
        }
    }
}

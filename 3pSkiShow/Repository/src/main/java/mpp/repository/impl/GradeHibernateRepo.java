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
    public Long findParticipantScore(Long id) {
        Long result = em.createQuery(
                        "SELECT SUM(g.grade) FROM Grade g WHERE g.participant.id = :id", Long.class)
                .setParameter("id", id)
                .getSingleResult();
        return result != null ? result : 0L;
    }

    @Override
    public boolean isParticipantJumpFullyGraded(Long id) {
        Long count = em.createQuery(
                        "SELECT COUNT(g) FROM Grade g WHERE g.participant.id = :id", Long.class)
                .setParameter("id", id)
                .getSingleResult();
        return count != null && count > 0 && count % 3 == 0;
    }

    @Override
    public boolean isParticipantGradedByJury(Long id, String username) {
        // Count how many grades this jury member already gave this participant
        Long juryCount = em.createQuery(
                        "SELECT COUNT(g) FROM Grade g WHERE g.participant.id = :id AND g.juryMember.username = :username",
                        Long.class)
                .setParameter("id", id)
                .setParameter("username", username)
                .getSingleResult();

        // Count total grades for this participant to determine current jump
        Long totalCount = em.createQuery(
                        "SELECT COUNT(g) FROM Grade g WHERE g.participant.id = :id", Long.class)
                .setParameter("id", id)
                .getSingleResult();

        // Jump 1: total 0-2 grades, jury member should have 0
        // Jump 2: total 3-5 grades, jury member should have 1
        int currentJump = (totalCount != null && totalCount >= 3) ? 2 : 1;
        long expectedGrades = currentJump - 1; // 0 for jump 1, 1 for jump 2
        return juryCount != null && juryCount > expectedGrades;
    }
}

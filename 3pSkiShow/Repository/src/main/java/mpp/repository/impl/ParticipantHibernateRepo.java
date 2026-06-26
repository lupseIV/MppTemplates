package mpp.repository.impl;

import mpp.model.GradingStatus;
import mpp.model.Participant;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.ParticipantRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ParticipantHibernateRepo extends AbstractHibernateCrudRepo<Participant, Long>
implements ParticipantRepository {

    public ParticipantHibernateRepo() {
        super(Participant.class);
    }

    @Override
    public List<Participant> findByStatus(String status) {
        return em.createQuery("SELECT p FROM Participant p WHERE p.gradingStatus = :status", Participant.class)
                .setParameter("status", GradingStatus.valueOf(status))
                .getResultList();
    }
}

package mpp.repository.impl;

import mpp.model.Participant;
import mpp.repository.AbstractHibernateCrudRepo;
import mpp.repository.ParticipantRepository;
import org.springframework.stereotype.Repository;

@Repository
public class ParticipantHibernateRepo extends AbstractHibernateCrudRepo<Participant, Long>
    implements ParticipantRepository {

    public ParticipantHibernateRepo() {
        super(Participant.class);
    }

}

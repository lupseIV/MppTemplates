package mpp.repository;

import mpp.model.Participant;

import java.util.List;

public interface ParticipantRepository extends CrudRepository<Participant, Long> {

    List<Participant> findByStatus(String status);

}

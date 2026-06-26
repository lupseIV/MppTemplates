package mpp.repository;

import mpp.model.Grade;

import java.util.List;

public interface GradeRepository extends CrudRepository<Grade, Long> {

    List<Grade> findByJuryMemberId(Long juryMemberId);

    List<Grade> findByParticipantId(Long participantId);

    boolean existsByJuryMemberIdAndParticipantId(Long juryMemberId, Long participantId);
}

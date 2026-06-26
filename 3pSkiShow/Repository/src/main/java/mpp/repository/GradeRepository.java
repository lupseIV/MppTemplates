package mpp.repository;

import mpp.model.Grade;

import java.util.List;

public interface GradeRepository extends CrudRepository<Grade, Long> {

   public Long findParticipantScore(Long id);

   public boolean isParticipantJumpFullyGraded(Long id);

   public boolean isParticipantGradedByJury(Long id, String username);
}

package mpp.repository;

import mpp.model.JuryMember;

import java.util.Optional;

public interface JuryMemberRepository extends CrudRepository<JuryMember, Long>{
    Optional<JuryMember> findByUsername(String username);
}

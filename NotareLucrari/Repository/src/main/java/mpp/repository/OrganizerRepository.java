package mpp.repository;

import mpp.model.Organizer;

import java.util.Optional;

public interface OrganizerRepository extends CrudRepository<Organizer, Long> {
    Optional<Organizer> findByUsername(String username);
}

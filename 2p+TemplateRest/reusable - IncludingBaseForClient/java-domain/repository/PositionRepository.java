package mpp.repository;

import mpp.model.Position;

import java.util.List;

public interface PositionRepository extends CrudRepository<Position, Long> {

    /** All positions in a game — for game review / REST endpoints */
    List<Position> findByGameId(Long gameId);

    /** Positions by owner — traps (owner="trap"), player objects (owner="ana"), etc. */
    List<Position> findByGameIdAndOwner(Long gameId, String owner);
}

package mpp.repository;

import mpp.model.ConfigItem;

import java.util.List;

public interface ConfigItemRepository extends CrudRepository<ConfigItem, Long> {

    /** All config items for a game — words, letters, patterns, values */
    List<ConfigItem> findByGameId(Long gameId);

    /** Config items by owner — "server" items, specific player items, etc. */
    List<ConfigItem> findByGameIdAndOwner(Long gameId, String owner);

    /** Unused items for an owner — for dealing/distributing items */
    List<ConfigItem> findUnusedByGameIdAndOwner(Long gameId, String owner);
}

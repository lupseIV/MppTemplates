package mpp.repository;

import mpp.model.ConfigItem;

import java.util.List;

public interface ConfigItemRepository extends CrudRepository<ConfigItem,Long> {
    /** All config items for a game — words, letters, patterns, values */
    List<ConfigItem> findByGameId(Long gameId);
}

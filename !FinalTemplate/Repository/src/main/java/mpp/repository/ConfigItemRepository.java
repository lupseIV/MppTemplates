package mpp.repository;

import mpp.model.ConfigItem;

import java.util.List;
import java.util.Optional;

public interface ConfigItemRepository extends CrudRepository<ConfigItem,Long> {
    // Requirement 6: Check if a category exists or fetch it to append/validate answers
    Optional<ConfigItem> findByCategoryOrType(String categoryOrType);

    // Subject 1 (Requirement 1 & 3): Fetch random configurations from a selected set
    List<ConfigItem> findByCategoryOrTypeIn(List<String> categories);
}

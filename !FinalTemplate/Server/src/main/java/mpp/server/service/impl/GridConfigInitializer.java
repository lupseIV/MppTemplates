package mpp.server.service.impl;

import mpp.model.ConfigItem;
import mpp.repository.ConfigItemRepository;
import mpp.server.service.ConfigInitializer;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class GridConfigInitializer implements ConfigInitializer {

    private final ConfigItemRepository configItemRepository;

    public GridConfigInitializer(ConfigItemRepository configItemRepository) {
        this.configItemRepository = configItemRepository;
    }

    @Override
    public List<ConfigItem> generateConfigChoices(int size) {
        List<ConfigItem> allConfigs = configItemRepository.findAll();
        if (allConfigs.isEmpty()) {
            return List.of();
        }
        // Filter elements matching vector pattern configurations
        Collections.shuffle(allConfigs);
        return allConfigs.stream().limit(size).collect(Collectors.toList());
    }
}
package mpp.server.service.impl;

import mpp.model.ConfigItem;
import mpp.repository.ConfigItemRepository;
import mpp.server.service.ConfigInitializer;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Primary // Marks this as default variant, or remove if choosing Profile-based wiring
public class CountryConfigInitializer implements ConfigInitializer {

    private final ConfigItemRepository configItemRepository;

    public CountryConfigInitializer(ConfigItemRepository configItemRepository) {
        this.configItemRepository = configItemRepository;
    }

    @Override
    public List<ConfigItem> generateConfigChoices(int size) {
        // Fetch all assets from database
        List<ConfigItem> allItems = configItemRepository.findAll();
        if (allItems.isEmpty()) {
            return List.of();
        }
        // Shuffle to satisfy 'aleator' (random collection picking) rule
        Collections.shuffle(allItems);
        return allItems.stream().limit(size).collect(Collectors.toList());
    }
}
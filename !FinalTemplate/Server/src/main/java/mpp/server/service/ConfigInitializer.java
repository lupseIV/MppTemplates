package mpp.server.service;

import mpp.model.ConfigItem;

import java.util.List;
//TODO create implementations

public interface ConfigInitializer {
    // Selects M configuration choices or grids from the DB to present to players
    List<ConfigItem> generateConfigChoices(int size);
}
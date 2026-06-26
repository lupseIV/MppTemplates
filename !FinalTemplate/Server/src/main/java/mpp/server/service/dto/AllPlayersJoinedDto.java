package mpp.server.service.dto;

import mpp.model.ConfigItem;

import java.util.List;

// 1 broadcast cu lista de config de ales si cu cine trebuie sa aleaga config
public record AllPlayersJoinedDto(
        Long gameId,
        List<ConfigItem> configItems,
        String configPicker // pt a sti jucatorii care sa faca urmatoare miscare de alege config sau daca nu trebuie ales muta
) {
}

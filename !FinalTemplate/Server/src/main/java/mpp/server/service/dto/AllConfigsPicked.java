package mpp.server.service.dto;

import mpp.model.ConfigItem;

import java.util.List;

// 1 brodcast dupa ce se alege config pentru joc
// ce contine config ales sau configuri
public record AllConfigsPicked(
        List<ConfigItem> configs //lista de configuratii alese de un player sau doar una daca alege doar una
) {
}

package mpp.server.service.dto;

import java.util.List;
import java.util.Map;

public record Configs(
        Map<String, List<Integer>> configs
) {
}

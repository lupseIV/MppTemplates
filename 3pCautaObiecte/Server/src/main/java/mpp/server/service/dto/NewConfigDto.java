package mpp.server.service.dto;


import java.util.List;

public record NewConfigDto(
        String username,
        List<Integer> positions
) { }

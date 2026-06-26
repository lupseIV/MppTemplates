package mpp.server.service.dto;

import mpp.model.Round;

import java.util.List;

//la game finish broadcast de n GameFinish events
public record GameFinish(
        String payloadFor,
        List<Round> roundsWon, // by player with username username
        String winner,
        Integer winnerPoints
) {
}

package com.krikbuzz.dto;

import java.util.List;

public record LeaderboardResponse(
        String matchId,
        List<LeaderboardEntryDto> leaderboard
) {}

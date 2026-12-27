package com.krikbuzz.dto;

import com.krikbuzz.entity.MatchStatus;
import java.time.Instant;
import java.util.List;

public record MatchSummaryDto(
        String id,
        String title,
        String teamA,
        String teamB,
        String venue,
        MatchStatus status,
        int totalOvers,
        int currentInnings,
        String battingTeam,
        String bowlingTeam,
        int runs,
        int wickets,
        int legalBalls,
        String overs,
        double runRate,
        int extras,
        int currentOverNumber,
        int lastSeq,
        List<BatsmanStatsDto> currentBatsmen,
        BowlerStatsDto currentBowler,
        List<BallDto> recentBalls,
        List<BallDto> commentary,
        boolean simulatorRunning,
        Instant updatedAt
) {}

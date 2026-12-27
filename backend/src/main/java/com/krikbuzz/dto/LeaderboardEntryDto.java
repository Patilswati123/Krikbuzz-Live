package com.krikbuzz.dto;

public record LeaderboardEntryDto(
        int rank,
        Long userId,
        String name,
        int totalPoints,
        int correctPredictions,
        int totalPredictions
) {}

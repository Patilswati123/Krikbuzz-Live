package com.krikbuzz.dto;

public record BowlerStatsDto(
        String name,
        String overs,
        int legalBalls,
        int runsConceded,
        int wickets,
        double economy
) {}

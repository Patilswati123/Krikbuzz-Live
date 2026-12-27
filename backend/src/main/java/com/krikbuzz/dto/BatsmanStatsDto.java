package com.krikbuzz.dto;

public record BatsmanStatsDto(
        String name,
        int runs,
        int balls,
        int fours,
        int sixes,
        double strikeRate,
        boolean onStrike
) {}

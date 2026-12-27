package com.krikbuzz.dto;

public record SimulateResponse(
        String matchId,
        boolean simulatorRunning,
        boolean alreadyRunning,
        String action,
        int lastSeq,
        String message
) {}

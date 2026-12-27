package com.krikbuzz.dto;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import java.time.Instant;

public record BallDto(
        Long id,
        String matchId,
        int seq,
        int innings,
        int over,
        int ballInOver,
        String overLabel,
        String batsman,
        String nonStriker,
        String bowler,
        int runsOffBat,
        int extraRuns,
        int totalRuns,
        ExtraType extraType,
        boolean legalBall,
        boolean wicket,
        String wicketType,
        String dismissedBatsman,
        String displayToken,
        int scoreRuns,
        int scoreWickets,
        String scoreOvers,
        String commentary,
        Instant createdAt
) {
    public static BallDto from(Ball ball) {
        return new BallDto(
                ball.getId(),
                ball.getMatch().getId(),
                ball.getSeq(),
                ball.getInningsNumber(),
                ball.getOverNumber(),
                ball.getBallInOver(),
                ball.getOverLabel(),
                ball.getBatsman(),
                ball.getNonStriker(),
                ball.getBowler(),
                ball.getRunsOffBat(),
                ball.getExtraRuns(),
                ball.getTotalRuns(),
                ball.getExtraType(),
                ball.isLegalBall(),
                ball.isWicket(),
                ball.getWicketType(),
                ball.getDismissedBatsman(),
                ball.getDisplayToken(),
                ball.getScoreRuns(),
                ball.getScoreWickets(),
                ball.getScoreOvers(),
                ball.getCommentary(),
                ball.getCreatedAt()
        );
    }
}

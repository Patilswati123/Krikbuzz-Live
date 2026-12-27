package com.krikbuzz.dto;

import com.krikbuzz.entity.Prediction;
import com.krikbuzz.entity.PredictionBucket;
import java.time.Instant;

public record PredictionDto(
        Long id,
        String matchId,
        Long userId,
        int innings,
        int over,
        PredictionBucket bucket,
        Integer actualRuns,
        PredictionBucket actualBucket,
        int points,
        boolean correct,
        boolean scored,
        Instant createdAt,
        Instant scoredAt
) {
    public static PredictionDto from(Prediction p) {
        return new PredictionDto(
                p.getId(),
                p.getMatch().getId(),
                p.getUser().getId(),
                p.getInningsNumber(),
                p.getOverNumber(),
                p.getBucket(),
                p.getActualRuns(),
                p.getActualBucket(),
                p.getPoints(),
                p.isCorrect(),
                p.isScored(),
                p.getCreatedAt(),
                p.getScoredAt()
        );
    }
}

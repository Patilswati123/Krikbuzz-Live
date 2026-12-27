package com.krikbuzz.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PredictionBucket {
    ZERO_TO_FIVE("0-5", 0),
    SIX_TO_TEN("6-10", 1),
    ELEVEN_PLUS("11+", 2);

    private final String label;
    private final int order;

    PredictionBucket(String label, int order) {
        this.label = label;
        this.order = order;
    }

    @JsonValue
    public String getLabel() {
        return label;
    }

    public int getOrder() {
        return order;
    }

    @JsonCreator
    public static PredictionBucket fromLabel(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Prediction bucket is required");
        }
        String normalized = value.trim();
        for (PredictionBucket bucket : values()) {
            if (bucket.label.equalsIgnoreCase(normalized) || bucket.name().equalsIgnoreCase(normalized)) {
                return bucket;
            }
        }
        throw new IllegalArgumentException("Invalid prediction bucket '" + value + "'. Allowed values: 0-5, 6-10, 11+");
    }

    public static PredictionBucket fromRuns(int runs) {
        if (runs <= 5) {
            return ZERO_TO_FIVE;
        }
        if (runs <= 10) {
            return SIX_TO_TEN;
        }
        return ELEVEN_PLUS;
    }

    public int scoreAgainst(PredictionBucket actual) {
        int diff = Math.abs(this.order - actual.order);
        if (diff == 0) {
            return 10;
        }
        if (diff == 1) {
            return 3;
        }
        return 0;
    }
}

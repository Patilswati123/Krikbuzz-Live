package com.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "predictions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_prediction_user_match_innings_over",
            columnNames = {"user_id", "match_id", "innings_number", "over_number"}
        )
    },
    indexes = {
        @Index(name = "idx_predictions_match_innings_over", columnList = "match_id, innings_number, over_number"),
        @Index(name = "idx_predictions_match_user", columnList = "match_id, user_id")
    }
)
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "bucket", nullable = false, length = 20)
    private PredictionBucket bucket;

    @Column(name = "actual_runs")
    private Integer actualRuns;

    @Enumerated(EnumType.STRING)
    @Column(name = "actual_bucket", length = 20)
    private PredictionBucket actualBucket;

    @Column(name = "points", nullable = false)
    private int points = 0;

    @Column(name = "is_correct", nullable = false)
    private boolean correct = false;

    @Column(name = "is_scored", nullable = false)
    private boolean scored = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "scored_at")
    private Instant scoredAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Prediction() {}

    public Prediction(User user, Match match, int inningsNumber, int overNumber, PredictionBucket bucket) {
        this.user = user;
        this.match = match;
        this.inningsNumber = inningsNumber;
        this.overNumber = overNumber;
        this.bucket = bucket;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }

    public int getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }

    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }

    public PredictionBucket getBucket() { return bucket; }
    public void setBucket(PredictionBucket bucket) { this.bucket = bucket; }

    public Integer getActualRuns() { return actualRuns; }
    public void setActualRuns(Integer actualRuns) { this.actualRuns = actualRuns; }

    public PredictionBucket getActualBucket() { return actualBucket; }
    public void setActualBucket(PredictionBucket actualBucket) { this.actualBucket = actualBucket; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }

    public boolean isCorrect() { return correct; }
    public void setCorrect(boolean correct) { this.correct = correct; }

    public boolean isScored() { return scored; }
    public void setScored(boolean scored) { this.scored = scored; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getScoredAt() { return scoredAt; }
    public void setScoredAt(Instant scoredAt) { this.scoredAt = scoredAt; }
}

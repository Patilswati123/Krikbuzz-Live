package com.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "balls",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_balls_match_seq", columnNames = {"match_id", "seq"})
    },
    indexes = {
        @Index(name = "idx_balls_match_seq", columnList = "match_id, seq"),
        @Index(name = "idx_balls_match_innings_over", columnList = "match_id, innings_number, over_number")
    }
)
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "innings_id", nullable = false)
    private Innings innings;

    @Column(name = "seq", nullable = false)
    private int seq;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "ball_in_over", nullable = false)
    private int ballInOver;

    @Column(nullable = false, length = 100)
    private String batsman;

    @Column(name = "non_striker", nullable = false, length = 100)
    private String nonStriker;

    @Column(nullable = false, length = 100)
    private String bowler;

    @Column(name = "runs_off_bat", nullable = false)
    private int runsOffBat = 0;

    @Column(name = "extra_runs", nullable = false)
    private int extraRuns = 0;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", nullable = false, length = 20)
    private ExtraType extraType = ExtraType.NONE;

    @Column(name = "is_legal_ball", nullable = false)
    private boolean legalBall = true;

    @Column(name = "is_wicket", nullable = false)
    private boolean wicket = false;

    @Column(name = "wicket_type", length = 40)
    private String wicketType;

    @Column(name = "dismissed_batsman", length = 100)
    private String dismissedBatsman;

    @Column(name = "score_runs", nullable = false)
    private int scoreRuns = 0;

    @Column(name = "score_wickets", nullable = false)
    private int scoreWickets = 0;

    @Column(name = "score_overs", nullable = false, length = 16)
    private String scoreOvers = "0.0";

    @Column(columnDefinition = "TEXT")
    private String commentary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Ball() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }

    public Innings getInnings() { return innings; }
    public void setInnings(Innings innings) { this.innings = innings; }

    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }

    public int getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }

    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }

    public int getBallInOver() { return ballInOver; }
    public void setBallInOver(int ballInOver) { this.ballInOver = ballInOver; }

    public String getBatsman() { return batsman; }
    public void setBatsman(String batsman) { this.batsman = batsman; }

    public String getNonStriker() { return nonStriker; }
    public void setNonStriker(String nonStriker) { this.nonStriker = nonStriker; }

    public String getBowler() { return bowler; }
    public void setBowler(String bowler) { this.bowler = bowler; }

    public int getRunsOffBat() { return runsOffBat; }
    public void setRunsOffBat(int runsOffBat) { this.runsOffBat = runsOffBat; }

    public int getExtraRuns() { return extraRuns; }
    public void setExtraRuns(int extraRuns) { this.extraRuns = extraRuns; }

    public int getTotalRuns() { return totalRuns; }
    public void setTotalRuns(int totalRuns) { this.totalRuns = totalRuns; }

    public ExtraType getExtraType() { return extraType; }
    public void setExtraType(ExtraType extraType) { this.extraType = extraType; }

    public boolean isLegalBall() { return legalBall; }
    public void setLegalBall(boolean legalBall) { this.legalBall = legalBall; }

    public boolean isWicket() { return wicket; }
    public void setWicket(boolean wicket) { this.wicket = wicket; }

    public String getWicketType() { return wicketType; }
    public void setWicketType(String wicketType) { this.wicketType = wicketType; }

    public String getDismissedBatsman() { return dismissedBatsman; }
    public void setDismissedBatsman(String dismissedBatsman) { this.dismissedBatsman = dismissedBatsman; }

    public int getScoreRuns() { return scoreRuns; }
    public void setScoreRuns(int scoreRuns) { this.scoreRuns = scoreRuns; }

    public int getScoreWickets() { return scoreWickets; }
    public void setScoreWickets(int scoreWickets) { this.scoreWickets = scoreWickets; }

    public String getScoreOvers() { return scoreOvers; }
    public void setScoreOvers(String scoreOvers) { this.scoreOvers = scoreOvers; }

    public String getCommentary() { return commentary; }
    public void setCommentary(String commentary) { this.commentary = commentary; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public String getOverLabel() {
        return (overNumber - 1) + "." + ballInOver;
    }

    public String getDisplayToken() {
        if (wicket) {
            return "W";
        }
        if (extraType == ExtraType.WIDE) {
            return totalRuns > 1 ? totalRuns + "Wd" : "Wd";
        }
        if (extraType == ExtraType.NO_BALL) {
            return totalRuns > 1 ? totalRuns + "Nb" : "Nb";
        }
        if (extraType == ExtraType.BYE) {
            return totalRuns + "B";
        }
        if (extraType == ExtraType.LEG_BYE) {
            return totalRuns + "Lb";
        }
        return String.valueOf(runsOffBat);
    }
}

package com.krikbuzz.service;

import com.krikbuzz.dto.*;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.Match;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class ScoreboardService {

    public static String formatOvers(int legalBalls) {
        int completedOvers = Math.max(0, legalBalls) / 6;
        int ballsInOver = Math.max(0, legalBalls) % 6;
        return completedOvers + "." + ballsInOver;
    }

    public static double calculateRunRate(int runs, int legalBalls) {
        if (legalBalls <= 0) {
            return 0.0;
        }
        double overs = legalBalls / 6.0;
        return BigDecimal.valueOf(runs / overs)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public static double calculateStrikeRate(int runs, int ballsFaced) {
        if (ballsFaced <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf((runs * 100.0) / ballsFaced)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public MatchSummaryDto buildSummary(Match match, Innings innings, List<Ball> inningsBalls, boolean simulatorRunning) {
        int runs = innings != null ? innings.getRuns() : 0;
        int wickets = innings != null ? innings.getWickets() : 0;
        int legalBalls = innings != null ? innings.getLegalBalls() : 0;

        int extras = 0;
        Map<String, int[]> batsmanAcc = new LinkedHashMap<>(); // [runs, balls, fours, sixes]
        Map<String, int[]> bowlerAcc = new LinkedHashMap<>();  // [legalBalls, runsConceded, wickets]

        String strikerName = null;
        String nonStrikerName = null;
        String currentBowlerName = null;

        for (Ball b : inningsBalls) {
            extras += b.getExtraRuns();

            int[] bStat = batsmanAcc.computeIfAbsent(b.getBatsman(), k -> new int[4]);
            bStat[0] += b.getRunsOffBat();
            // Wides do not count as balls faced by the batsman.
            if (b.getExtraType() != ExtraType.WIDE) {
                bStat[1] += 1;
            }
            if (b.getRunsOffBat() == 4) {
                bStat[2] += 1;
            } else if (b.getRunsOffBat() == 6) {
                bStat[3] += 1;
            }

            int[] bwStat = bowlerAcc.computeIfAbsent(b.getBowler(), k -> new int[3]);
            if (b.isLegalBall()) {
                bwStat[0] += 1;
            }
            // Byes and leg byes are not charged against the bowler.
            if (b.getExtraType() != ExtraType.BYE && b.getExtraType() != ExtraType.LEG_BYE) {
                bwStat[1] += b.getTotalRuns();
            }
            if (b.isWicket() && !"Run Out".equalsIgnoreCase(b.getWicketType())) {
                bwStat[2] += 1;
            }

            strikerName = b.getBatsman();
            nonStrikerName = b.getNonStriker();
            currentBowlerName = b.getBowler();
        }

        List<BatsmanStatsDto> currentBatsmen = new ArrayList<>();
        if (strikerName != null) {
            currentBatsmen.add(toBatsmanDto(strikerName, batsmanAcc.get(strikerName), true));
        }
        if (nonStrikerName != null && !nonStrikerName.equals(strikerName)) {
            currentBatsmen.add(toBatsmanDto(nonStrikerName, batsmanAcc.getOrDefault(nonStrikerName, new int[4]), false));
        }

        BowlerStatsDto currentBowler = null;
        if (currentBowlerName != null) {
            int[] bw = bowlerAcc.getOrDefault(currentBowlerName, new int[3]);
            currentBowler = new BowlerStatsDto(
                    currentBowlerName,
                    formatOvers(bw[0]),
                    bw[0],
                    bw[1],
                    bw[2],
                    calculateRunRate(bw[1], bw[0])
            );
        }

        // Last 6 balls in chronological order for recent-six strip
        int totalInningsBalls = inningsBalls.size();
        List<BallDto> recentBalls = inningsBalls.subList(Math.max(0, totalInningsBalls - 6), totalInningsBalls)
                .stream()
                .map(BallDto::from)
                .toList();

        // Latest 20 balls newest-first for commentary feed
        List<BallDto> commentary = new ArrayList<>();
        for (int i = totalInningsBalls - 1; i >= Math.max(0, totalInningsBalls - 20); i--) {
            commentary.add(BallDto.from(inningsBalls.get(i)));
        }

        int currentOverNumber = (legalBalls / 6) + 1;

        return new MatchSummaryDto(
                match.getId(),
                match.getTitle(),
                match.getTeamA(),
                match.getTeamB(),
                match.getVenue(),
                match.getStatus(),
                match.getTotalOvers(),
                match.getCurrentInnings(),
                match.getBattingTeam(),
                match.getBowlingTeam(),
                runs,
                wickets,
                legalBalls,
                formatOvers(legalBalls),
                calculateRunRate(runs, legalBalls),
                extras,
                currentOverNumber,
                match.getLastSeq(),
                currentBatsmen,
                currentBowler,
                recentBalls,
                commentary,
                simulatorRunning,
                match.getUpdatedAt()
        );
    }

    public List<BatsmanStatsDto> calculateAllBatsmen(List<Ball> inningsBalls) {
        Map<String, int[]> batsmanAcc = new LinkedHashMap<>();
        String striker = inningsBalls.isEmpty() ? null : inningsBalls.get(inningsBalls.size() - 1).getBatsman();
        for (Ball b : inningsBalls) {
            int[] st = batsmanAcc.computeIfAbsent(b.getBatsman(), k -> new int[4]);
            st[0] += b.getRunsOffBat();
            if (b.getExtraType() != ExtraType.WIDE) {
                st[1] += 1;
            }
            if (b.getRunsOffBat() == 4) st[2] += 1;
            if (b.getRunsOffBat() == 6) st[3] += 1;
        }
        return batsmanAcc.entrySet().stream()
                .map(e -> toBatsmanDto(e.getKey(), e.getValue(), e.getKey().equals(striker)))
                .sorted(Comparator.comparingInt(BatsmanStatsDto::runs).reversed())
                .toList();
    }

    public List<BowlerStatsDto> calculateAllBowlers(List<Ball> inningsBalls) {
        Map<String, int[]> bowlerAcc = new LinkedHashMap<>();
        for (Ball b : inningsBalls) {
            int[] st = bowlerAcc.computeIfAbsent(b.getBowler(), k -> new int[3]);
            if (b.isLegalBall()) st[0] += 1;
            if (b.getExtraType() != ExtraType.BYE && b.getExtraType() != ExtraType.LEG_BYE) st[1] += b.getTotalRuns();
            if (b.isWicket() && !"Run Out".equalsIgnoreCase(b.getWicketType())) st[2] += 1;
        }
        return bowlerAcc.entrySet().stream()
                .map(e -> new BowlerStatsDto(
                        e.getKey(),
                        formatOvers(e.getValue()[0]),
                        e.getValue()[0],
                        e.getValue()[1],
                        e.getValue()[2],
                        calculateRunRate(e.getValue()[1], e.getValue()[0])
                ))
                .sorted(Comparator.comparingInt(BowlerStatsDto::wickets).reversed()
                        .thenComparingDouble(BowlerStatsDto::economy))
                .toList();
    }

    private BatsmanStatsDto toBatsmanDto(String name, int[] acc, boolean onStrike) {
        return new BatsmanStatsDto(
                name,
                acc[0],
                acc[1],
                acc[2],
                acc[3],
                calculateStrikeRate(acc[0], acc[1]),
                onStrike
        );
    }
}

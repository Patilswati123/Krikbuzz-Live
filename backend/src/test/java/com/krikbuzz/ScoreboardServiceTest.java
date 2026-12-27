package com.krikbuzz;

import com.krikbuzz.dto.BatsmanStatsDto;
import com.krikbuzz.dto.MatchSummaryDto;
import com.krikbuzz.entity.*;
import com.krikbuzz.service.ScoreboardService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScoreboardServiceTest {

    private final ScoreboardService scoreboardService = new ScoreboardService();

    @Test
    void formatsOversUsingOnlyLegalBalls() {
        assertThat(ScoreboardService.formatOvers(0)).isEqualTo("0.0");
        assertThat(ScoreboardService.formatOvers(1)).isEqualTo("0.1");
        assertThat(ScoreboardService.formatOvers(5)).isEqualTo("0.5");
        assertThat(ScoreboardService.formatOvers(6)).isEqualTo("1.0");
        assertThat(ScoreboardService.formatOvers(13)).isEqualTo("2.1");
    }

    @Test
    void calculatesRunRateCorrectly() {
        assertThat(ScoreboardService.calculateRunRate(10, 0)).isEqualTo(0.0);
        assertThat(ScoreboardService.calculateRunRate(12, 6)).isEqualTo(12.0);
        assertThat(ScoreboardService.calculateRunRate(10, 12)).isEqualTo(5.0);
        assertThat(ScoreboardService.calculateRunRate(11, 3)).isEqualTo(22.0);
    }

    @Test
    void excludesWidesAndNoBallsFromLegalBallsAndBallsFaced() {
        Match match = new Match("demo", "IND vs AUS", "India", "Australia", "Mumbai", 20);
        Innings innings = new Innings(match, 1, "India", "Australia");

        Ball b1 = makeBall(match, innings, 1, 1, 1, "Rohit Sharma", "Virat Kohli", "Mitchell Starc", 4, 0, ExtraType.NONE, false);
        Ball b2 = makeBall(match, innings, 2, 1, 2, "Rohit Sharma", "Virat Kohli", "Mitchell Starc", 0, 1, ExtraType.WIDE, false);
        Ball b3 = makeBall(match, innings, 3, 1, 2, "Rohit Sharma", "Virat Kohli", "Mitchell Starc", 1, 1, ExtraType.NO_BALL, false);
        Ball b4 = makeBall(match, innings, 4, 1, 2, "Virat Kohli", "Rohit Sharma", "Mitchell Starc", 0, 0, ExtraType.NONE, true);

        innings.setRuns(7);
        innings.setWickets(1);
        innings.setLegalBalls(2);

        MatchSummaryDto summary = scoreboardService.buildSummary(match, innings, List.of(b1, b2, b3, b4), true);

        assertThat(summary.runs()).isEqualTo(7);
        assertThat(summary.wickets()).isEqualTo(1);
        assertThat(summary.legalBalls()).isEqualTo(2);
        assertThat(summary.overs()).isEqualTo("0.2");
        assertThat(summary.extras()).isEqualTo(2);
        assertThat(summary.recentBalls()).hasSize(4);

        List<BatsmanStatsDto> batsmen = scoreboardService.calculateAllBatsmen(List.of(b1, b2, b3, b4));
        BatsmanStatsDto rohit = batsmen.stream().filter(b -> b.name().equals("Rohit Sharma")).findFirst().orElseThrow();
        assertThat(rohit.runs()).isEqualTo(5);
        assertThat(rohit.balls()).isEqualTo(2); // wide excluded, no-ball included
        assertThat(rohit.fours()).isEqualTo(1);
    }

    private Ball makeBall(
            Match match,
            Innings innings,
            int seq,
            int over,
            int ballInOver,
            String batsman,
            String nonStriker,
            String bowler,
            int runsOffBat,
            int extraRuns,
            ExtraType extraType,
            boolean wicket
    ) {
        Ball b = new Ball();
        b.setId((long) seq);
        b.setMatch(match);
        b.setInnings(innings);
        b.setSeq(seq);
        b.setInningsNumber(1);
        b.setOverNumber(over);
        b.setBallInOver(ballInOver);
        b.setBatsman(batsman);
        b.setNonStriker(nonStriker);
        b.setBowler(bowler);
        b.setRunsOffBat(runsOffBat);
        b.setExtraRuns(extraRuns);
        b.setTotalRuns(runsOffBat + extraRuns);
        b.setExtraType(extraType);
        b.setLegalBall(extraType.isLegalDelivery());
        b.setWicket(wicket);
        if (wicket) {
            b.setWicketType("Bowled");
            b.setDismissedBatsman(batsman);
        }
        return b;
    }
}

package com.krikbuzz.simulator;

import com.krikbuzz.dto.BallDto;
import com.krikbuzz.dto.MatchSummaryDto;
import com.krikbuzz.entity.*;
import com.krikbuzz.exception.ResourceNotFoundException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.PredictionRepository;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.service.ScoreboardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Random;

@Service
public class BallPersistenceService {

    public record DeliveryOutcome(
            BallDto ball,
            MatchSummaryDto scoreboard,
            Long ballId,
            boolean resetOccurred
    ) {}

    private static final List<String> INDIA_BATTERS = List.of(
            "Rohit Sharma", "Virat Kohli", "Shubman Gill", "Suryakumar Yadav",
            "KL Rahul", "Hardik Pandya", "Ravindra Jadeja", "Rishabh Pant",
            "Axar Patel", "Jasprit Bumrah", "Mohammed Siraj"
    );

    private static final List<String> AUS_BATTERS = List.of(
            "Travis Head", "David Warner", "Mitchell Marsh", "Steve Smith",
            "Glenn Maxwell", "Marcus Stoinis", "Josh Inglis", "Pat Cummins",
            "Mitchell Starc", "Adam Zampa", "Josh Hazlewood"
    );

    private static final List<String> INDIA_BOWLERS = List.of(
            "Jasprit Bumrah", "Mohammed Siraj", "Arshdeep Singh", "Hardik Pandya", "Kuldeep Yadav"
    );

    private static final List<String> AUS_BOWLERS = List.of(
            "Mitchell Starc", "Pat Cummins", "Josh Hazlewood", "Adam Zampa", "Glenn Maxwell"
    );

    private static final List<String> WICKET_TYPES = List.of("Caught", "Bowled", "LBW", "Run Out");

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final PredictionRepository predictionRepository;
    private final PredictionService predictionService;
    private final ScoreboardService scoreboardService;
    private final Random random = new SecureRandom();

    public BallPersistenceService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            PredictionRepository predictionRepository,
            PredictionService predictionService,
            ScoreboardService scoreboardService
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.predictionRepository = predictionRepository;
        this.predictionService = predictionService;
        this.scoreboardService = scoreboardService;
    }

    @Transactional
    public Match ensureDemoMatchExists(String matchId) {
        return matchRepository.findById(matchId).orElseGet(() -> {
            Match match = new Match(
                    matchId,
                    "IND vs AUS - Live T20 Showcase",
                    "India",
                    "Australia",
                    "Wankhede Stadium, Mumbai",
                    20
            );
            Match saved = matchRepository.save(match);
            Innings first = new Innings(saved, 1, saved.getTeamA(), saved.getTeamB());
            inningsRepository.save(first);
            return saved;
        });
    }

    @Transactional
    public DeliveryOutcome recordNextDelivery(String matchId, boolean simulatorRunning) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));

        Innings innings = inningsRepository
                .findByMatchIdAndInningsNumber(matchId, match.getCurrentInnings())
                .orElseGet(() -> inningsRepository.save(
                        new Innings(match, match.getCurrentInnings(), match.getBattingTeam(), match.getBowlingTeam())
                ));

        // If current innings already finished, transition to innings 2 or reset the demo match cleanly.
        if (innings.isCompleted() || innings.getWickets() >= 10 || innings.getLegalBalls() >= match.getTotalOvers() * 6) {
            if (match.getCurrentInnings() == 1) {
                innings.setCompleted(true);
                inningsRepository.save(innings);

                match.setCurrentInnings(2);
                match.setBattingTeam(match.getTeamB());
                match.setBowlingTeam(match.getTeamA());
                matchRepository.save(match);

                innings = inningsRepository
                        .findByMatchIdAndInningsNumber(matchId, 2)
                        .orElseGet(() -> inningsRepository.save(
                                new Innings(match, 2, match.getBattingTeam(), match.getBowlingTeam())
                        ));
            } else {
                MatchSummaryDto resetBoard = resetMatchState(matchId, simulatorRunning);
                return new DeliveryOutcome(null, resetBoard, null, true);
            }
        }

        List<Ball> existingBalls = ballRepository.findByMatchIdAndInningsNumberOrderBySeqAsc(matchId, innings.getInningsNumber());
        List<String> battingLineup = innings.getBattingTeam().equals(match.getTeamA()) ? INDIA_BATTERS : AUS_BATTERS;
        List<String> bowlingUnit = innings.getBowlingTeam().equals(match.getTeamA()) ? INDIA_BOWLERS : AUS_BOWLERS;

        String striker;
        String nonStriker;
        if (existingBalls.isEmpty()) {
            striker = battingLineup.get(0);
            nonStriker = battingLineup.get(1);
        } else {
            Ball prev = existingBalls.get(existingBalls.size() - 1);
            striker = prev.getBatsman();
            nonStriker = prev.getNonStriker();

            if (prev.isWicket()) {
                int nextIdx = Math.min(innings.getWickets() + 1, battingLineup.size() - 1);
                String newBatter = battingLineup.get(nextIdx);
                if (prev.getBatsman().equals(prev.getDismissedBatsman())) {
                    striker = newBatter;
                } else {
                    nonStriker = newBatter;
                }
            } else {
                int rotateRuns = (prev.getExtraType() == ExtraType.BYE || prev.getExtraType() == ExtraType.LEG_BYE)
                        ? prev.getExtraRuns()
                        : prev.getRunsOffBat();
                if (rotateRuns % 2 == 1) {
                    String tmp = striker;
                    striker = nonStriker;
                    nonStriker = tmp;
                }
            }

            // Rotate strike when the previous delivery ended a legal over.
            if (prev.isLegalBall() && prev.getBallInOver() == 6) {
                String tmp = striker;
                striker = nonStriker;
                nonStriker = tmp;
            }
        }

        int currentLegalBalls = innings.getLegalBalls();
        int overNumber = (currentLegalBalls / 6) + 1;
        String bowler = bowlingUnit.get((overNumber - 1) % bowlingUnit.size());

        // Generate realistic T20 outcome
        int roll = random.nextInt(100);
        ExtraType extraType = ExtraType.NONE;
        int runsOffBat = 0;
        int extraRuns = 0;
        boolean wicket = false;
        String wicketType = null;
        String dismissedBatsman = null;

        if (roll < 24) {
            runsOffBat = 0;
        } else if (roll < 56) {
            runsOffBat = 1;
        } else if (roll < 69) {
            runsOffBat = 2;
        } else if (roll < 71) {
            runsOffBat = 3;
        } else if (roll < 82) {
            runsOffBat = 4;
        } else if (roll < 89) {
            runsOffBat = 6;
        } else if (roll < 93) {
            extraType = ExtraType.WIDE;
            extraRuns = random.nextInt(10) == 0 ? 2 : 1;
        } else if (roll < 95) {
            extraType = ExtraType.NO_BALL;
            extraRuns = 1;
            runsOffBat = random.nextBoolean() ? 1 : 0;
        } else if (roll < 96) {
            extraType = ExtraType.BYE;
            extraRuns = 1;
        } else if (roll < 97) {
            extraType = ExtraType.LEG_BYE;
            extraRuns = 1;
        } else {
            wicket = true;
            wicketType = WICKET_TYPES.get(random.nextInt(WICKET_TYPES.size()));
            dismissedBatsman = striker;
        }

        boolean legalBall = extraType.isLegalDelivery();
        int totalRuns = runsOffBat + extraRuns;
        int nextSeq = Math.max(match.getLastSeq(), ballRepository.findMaxSeqByMatchId(matchId)) + 1;
        int newLegalBalls = currentLegalBalls + (legalBall ? 1 : 0);
        int ballInOver = legalBall ? (((newLegalBalls - 1) % 6) + 1) : ((currentLegalBalls % 6) + 1);

        int newRuns = innings.getRuns() + totalRuns;
        int newWickets = innings.getWickets() + (wicket ? 1 : 0);
        String newOvers = ScoreboardService.formatOvers(newLegalBalls);

        innings.setRuns(newRuns);
        innings.setWickets(newWickets);
        innings.setLegalBalls(newLegalBalls);
        if (newWickets >= 10 || newLegalBalls >= match.getTotalOvers() * 6) {
            innings.setCompleted(true);
        }
        inningsRepository.save(innings);

        match.setLastSeq(nextSeq);
        match.setStatus(MatchStatus.LIVE);
        matchRepository.save(match);

        Ball ball = new Ball();
        ball.setMatch(match);
        ball.setInnings(innings);
        ball.setSeq(nextSeq);
        ball.setInningsNumber(innings.getInningsNumber());
        ball.setOverNumber(overNumber);
        ball.setBallInOver(ballInOver);
        ball.setBatsman(striker);
        ball.setNonStriker(nonStriker);
        ball.setBowler(bowler);
        ball.setRunsOffBat(runsOffBat);
        ball.setExtraRuns(extraRuns);
        ball.setTotalRuns(totalRuns);
        ball.setExtraType(extraType);
        ball.setLegalBall(legalBall);
        ball.setWicket(wicket);
        ball.setWicketType(wicketType);
        ball.setDismissedBatsman(dismissedBatsman);
        ball.setScoreRuns(newRuns);
        ball.setScoreWickets(newWickets);
        ball.setScoreOvers(newOvers);
        ball.setCommentary(null); // Populated asynchronously by Gemini CommentaryService

        Ball savedBall = ballRepository.save(ball);

        // Score predictions as soon as an over finishes (6th legal ball).
        if (legalBall && newLegalBalls % 6 == 0) {
            predictionService.scoreOverPredictions(matchId, innings.getInningsNumber(), overNumber);
        }

        existingBalls.add(savedBall);
        MatchSummaryDto summary = scoreboardService.buildSummary(match, innings, existingBalls, simulatorRunning);
        return new DeliveryOutcome(BallDto.from(savedBall), summary, savedBall.getId(), false);
    }

    @Transactional
    public MatchSummaryDto resetMatchState(String matchId, boolean simulatorRunning) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));

        predictionRepository.deleteByMatchId(matchId);
        ballRepository.deleteByMatchId(matchId);
        List<Innings> allInnings = inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId);
        inningsRepository.deleteAll(allInnings);
        // Flush deletes before inserting fresh innings 1 so MySQL unique constraint uk_innings_match_number never collides.
        predictionRepository.flush();
        ballRepository.flush();
        inningsRepository.flush();

        match.setCurrentInnings(1);
        match.setBattingTeam(match.getTeamA());
        match.setBowlingTeam(match.getTeamB());
        match.setLastSeq(0);
        match.setStatus(MatchStatus.LIVE);
        matchRepository.save(match);

        Innings freshInnings = inningsRepository.save(new Innings(match, 1, match.getTeamA(), match.getTeamB()));
        return scoreboardService.buildSummary(match, freshInnings, List.of(), simulatorRunning);
    }
}

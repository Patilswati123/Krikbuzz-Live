package com.krikbuzz.ai;

import com.krikbuzz.dto.AskResponse;
import com.krikbuzz.dto.BatsmanStatsDto;
import com.krikbuzz.dto.BowlerStatsDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.Match;
import com.krikbuzz.exception.ResourceNotFoundException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.ScoreboardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class AskMatchService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final ScoreboardService scoreboardService;
    private final GeminiClient geminiClient;

    public AskMatchService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            ScoreboardService scoreboardService,
            GeminiClient geminiClient
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.scoreboardService = scoreboardService;
        this.geminiClient = geminiClient;
    }

    @Transactional(readOnly = true)
    public AskResponse answerQuestion(String matchId, String question) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));
        Innings innings = inningsRepository
                .findByMatchIdAndInningsNumber(matchId, match.getCurrentInnings())
                .orElse(null);
        List<Ball> balls = innings != null
                ? ballRepository.findByMatchIdAndInningsNumberOrderBySeqAsc(matchId, innings.getInningsNumber())
                : List.of();

        int runs = innings != null ? innings.getRuns() : 0;
        int wickets = innings != null ? innings.getWickets() : 0;
        int legalBalls = innings != null ? innings.getLegalBalls() : 0;
        String overs = ScoreboardService.formatOvers(legalBalls);
        double runRate = ScoreboardService.calculateRunRate(runs, legalBalls);

        List<BatsmanStatsDto> batsmen = scoreboardService.calculateAllBatsmen(balls);
        List<BowlerStatsDto> bowlers = scoreboardService.calculateAllBowlers(balls);
        List<Ball> recent = balls.subList(Math.max(0, balls.size() - 6), balls.size());

        String context = buildContext(match, runs, wickets, overs, runRate, batsmen, bowlers, recent);

        if (geminiClient.isConfigured()) {
            String systemPrompt = """
                    You are Krikbuzz Live's grounded cricket statistics assistant.
                    Answer the user's question using ONLY the verified match facts provided below.
                    STRICT RULES:
                    1. Never invent, estimate, or assume any statistic, player, weather, toss result, pitch report, or historical record not present in the facts.
                    2. If the requested information is not available in the facts below, clearly refuse to guess and state that the data is not available in the current match record.
                    3. Keep the answer concise, factual, and direct (1-3 sentences).
                    """;

            String userPrompt = "MATCH FACTS:\n" + context + "\n\nQUESTION: " + question;
            Optional<String> aiAnswer = geminiClient.generateText(systemPrompt, userPrompt);
            if (aiAnswer.isPresent()) {
                return new AskResponse(aiAnswer.get(), true, "gemini+mysql");
            }
        }

        return new AskResponse(buildDeterministicAnswer(question, match, runs, wickets, overs, runRate, batsmen, bowlers, recent), true, "mysql-fallback");
    }

    private String buildContext(
            Match match,
            int runs,
            int wickets,
            String overs,
            double runRate,
            List<BatsmanStatsDto> batsmen,
            List<BowlerStatsDto> bowlers,
            List<Ball> recent
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Match: ").append(match.getTitle()).append(" (").append(match.getTeamA()).append(" vs ").append(match.getTeamB()).append(")\n");
        sb.append("Venue: ").append(match.getVenue()).append("\n");
        sb.append("Status: ").append(match.getStatus()).append(" | Innings: ").append(match.getCurrentInnings())
                .append(" | Batting: ").append(match.getBattingTeam())
                .append(" | Bowling: ").append(match.getBowlingTeam()).append("\n");
        sb.append("Score: ").append(runs).append("/").append(wickets)
                .append(" in ").append(overs).append(" overs (Run Rate: ").append(runRate).append(")\n");

        if (batsmen.isEmpty()) {
            sb.append("Batsmen stats: No balls bowled yet.\n");
        } else {
            sb.append("Batsmen:\n");
            for (BatsmanStatsDto b : batsmen) {
                sb.append("- ").append(b.name()).append(": ").append(b.runs()).append(" runs (")
                        .append(b.balls()).append(" balls, ").append(b.fours()).append(" fours, ")
                        .append(b.sixes()).append(" sixes, SR ").append(b.strikeRate()).append(")\n");
            }
        }

        if (bowlers.isEmpty()) {
            sb.append("Bowlers stats: No balls bowled yet.\n");
        } else {
            sb.append("Bowlers:\n");
            for (BowlerStatsDto bw : bowlers) {
                sb.append("- ").append(bw.name()).append(": ").append(bw.wickets()).append(" wickets for ")
                        .append(bw.runsConceded()).append(" runs in ").append(bw.overs())
                        .append(" overs (Econ ").append(bw.economy()).append(")\n");
            }
        }

        if (recent.isEmpty()) {
            sb.append("Recent 6 balls: None yet.\n");
        } else {
            String recentStr = recent.stream()
                    .map(b -> b.getOverLabel() + " " + b.getDisplayToken())
                    .collect(Collectors.joining(", "));
            sb.append("Recent 6 balls: ").append(recentStr).append("\n");
        }

        return sb.toString();
    }

    private String buildDeterministicAnswer(
            String question,
            Match match,
            int runs,
            int wickets,
            String overs,
            double runRate,
            List<BatsmanStatsDto> batsmen,
            List<BowlerStatsDto> bowlers,
            List<Ball> recent
    ) {
        String q = question.toLowerCase(Locale.ROOT);

        if (q.contains("top scorer") || q.contains("highest scorer") || q.contains("most runs") || q.contains("leading batter") || q.contains("top batter")) {
            if (batsmen.isEmpty()) {
                return "No balls have been bowled yet, so there is no top scorer data available.";
            }
            BatsmanStatsDto top = batsmen.get(0);
            return String.format("%s is the top scorer with %d runs off %d balls (%d fours, %d sixes, strike rate %.2f).",
                    top.name(), top.runs(), top.balls(), top.fours(), top.sixes(), top.strikeRate());
        }

        if (q.contains("wicket taker") || q.contains("best bowler") || q.contains("most wickets") || q.contains("top bowler")) {
            if (bowlers.isEmpty()) {
                return "No balls have been bowled yet, so bowler statistics are unavailable.";
            }
            BowlerStatsDto top = bowlers.get(0);
            return String.format("%s leads the bowling with %d wicket(s) for %d runs in %s overs (economy %.2f).",
                    top.name(), top.wickets(), top.runsConceded(), top.overs(), top.economy());
        }

        if (q.contains("recent") || q.contains("last 6") || q.contains("last six") || q.contains("last over") || q.contains("recent balls")) {
            if (recent.isEmpty()) {
                return "No deliveries have been recorded yet in this match.";
            }
            String tokens = recent.stream()
                    .map(b -> b.getOverLabel() + ": " + b.getDisplayToken())
                    .collect(Collectors.joining(", "));
            return "The most recent deliveries are: " + tokens + ".";
        }

        if (q.contains("run rate") || q.contains("crr")) {
            return String.format("%s's current run rate is %.2f (%d/%d in %s overs).",
                    match.getBattingTeam(), runRate, runs, wickets, overs);
        }

        if (q.contains("wicket")) {
            return String.format("%s have lost %d wicket(s) so far (current score: %d/%d in %s overs).",
                    match.getBattingTeam(), wickets, runs, wickets, overs);
        }

        if (q.contains("over")) {
            return String.format("The current innings stands at %s overs with %s on %d/%d.",
                    overs, match.getBattingTeam(), runs, wickets);
        }

        if (q.contains("score") || q.contains("total runs") || q.contains("how many runs") || q.contains("summary") || q.contains("status")) {
            return String.format("%s are %d/%d after %s overs (run rate %.2f) against %s.",
                    match.getBattingTeam(), runs, wickets, overs, runRate, match.getBowlingTeam());
        }

        if (q.contains("venue") || q.contains("where") || q.contains("stadium")) {
            return "This match is being played at " + match.getVenue() + ".";
        }

        return "That information is not available in the current live match record. I cannot guess—I can only answer verified stats such as score, total runs, wickets, overs, run rate, top scorer, top bowler, and recent six balls.";
    }
}

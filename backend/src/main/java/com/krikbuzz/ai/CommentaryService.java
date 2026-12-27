package com.krikbuzz.ai;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.websocket.WebSocketEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CommentaryService {

    private static final Logger log = LoggerFactory.getLogger(CommentaryService.class);

    private final GeminiClient geminiClient;
    private final BallRepository ballRepository;
    private final WebSocketEventPublisher eventPublisher;

    public CommentaryService(
            GeminiClient geminiClient,
            BallRepository ballRepository,
            WebSocketEventPublisher eventPublisher
    ) {
        this.geminiClient = geminiClient;
        this.ballRepository = ballRepository;
        this.eventPublisher = eventPublisher;
    }

    @Async("aiExecutor")
    public void generateCommentaryAsync(Long ballId) {
        try {
            Ball ball = ballRepository.findByIdWithMatch(ballId).orElse(null);
            if (ball == null) {
                return;
            }

            String commentary = buildCommentary(ball);
            ball.setCommentary(commentary);
            ballRepository.save(ball);
            eventPublisher.publishCommentary(ball.getMatch().getId(), ball.getSeq(), commentary);
        } catch (Exception ex) {
            log.warn("Async commentary generation failed for ball {}: {}", ballId, ex.getMessage());
        }
    }

    public String buildCommentary(Ball ball) {
        String eventSummary = describeFact(ball);
        if (geminiClient.isConfigured()) {
            String systemPrompt = """
                    You are a live cricket commentator.
                    Write EXACTLY ONE short, vivid commentary sentence (max 22 words).
                    STRICT RULE: Use ONLY the exact ball facts provided. Never invent player statistics, averages, strike rates, records, or shot locations not implied by the outcome.
                    Do not use quotes or markdown.
                    """;
            Optional<String> aiLine = geminiClient.generateText(systemPrompt, eventSummary);
            if (aiLine.isPresent()) {
                return aiLine.get().replaceAll("[\\r\\n]+", " ").trim();
            }
        }
        return buildFallbackCommentary(ball);
    }

    private String describeFact(Ball ball) {
        StringBuilder sb = new StringBuilder();
        sb.append("Ball ").append(ball.getOverLabel())
                .append(" | Bowler: ").append(ball.getBowler())
                .append(" to ").append(ball.getBatsman())
                .append(" | Outcome: ");
        if (ball.isWicket()) {
            sb.append("WICKET (").append(ball.getWicketType() != null ? ball.getWicketType() : "Out").append(")");
        } else if (ball.getExtraType() != ExtraType.NONE) {
            sb.append(ball.getExtraType().name()).append(" (+").append(ball.getTotalRuns()).append(" runs)");
        } else {
            sb.append(ball.getRunsOffBat()).append(ball.getRunsOffBat() == 1 ? " run" : " runs");
        }
        sb.append(" | Score: ").append(ball.getScoreRuns()).append("/").append(ball.getScoreWickets())
                .append(" in ").append(ball.getScoreOvers()).append(" overs.");
        return sb.toString();
    }

    public String buildFallbackCommentary(Ball ball) {
        String prefix = ball.getOverLabel() + " " + ball.getBowler() + " to " + ball.getBatsman() + ": ";
        if (ball.isWicket()) {
            String type = ball.getWicketType() != null ? ball.getWicketType() : "Out";
            return prefix + "OUT! " + type + ". Score moves to " + ball.getScoreRuns() + "/" + ball.getScoreWickets() + ".";
        }
        if (ball.getExtraType() == ExtraType.WIDE) {
            return prefix + "Wide ball, " + ball.getTotalRuns() + " extra run(s) added to the total.";
        }
        if (ball.getExtraType() == ExtraType.NO_BALL) {
            return prefix + "No ball! " + ball.getTotalRuns() + " run(s) scored off the illegal delivery.";
        }
        if (ball.getExtraType() == ExtraType.BYE) {
            return prefix + "Bye, " + ball.getTotalRuns() + " run(s) taken.";
        }
        if (ball.getExtraType() == ExtraType.LEG_BYE) {
            return prefix + "Leg bye, " + ball.getTotalRuns() + " run(s) added.";
        }
        return switch (ball.getRunsOffBat()) {
            case 0 -> prefix + "Dot ball. Solid delivery, no run scored.";
            case 1 -> prefix + "1 run taken, keeps the scoreboard ticking.";
            case 2 -> prefix + "2 runs picked up cleanly.";
            case 3 -> prefix + "3 runs added to the total.";
            case 4 -> prefix + "FOUR! Boundary scored to take the team to " + ball.getScoreRuns() + "/" + ball.getScoreWickets() + ".";
            case 6 -> prefix + "SIX! Maximum hit! Total is now " + ball.getScoreRuns() + "/" + ball.getScoreWickets() + ".";
            default -> prefix + ball.getRunsOffBat() + " runs scored.";
        };
    }
}

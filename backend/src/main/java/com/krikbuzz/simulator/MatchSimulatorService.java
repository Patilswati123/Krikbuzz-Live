package com.krikbuzz.simulator;

import com.krikbuzz.ai.CommentaryService;
import com.krikbuzz.dto.SimulateResponse;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.websocket.WebSocketEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class MatchSimulatorService {

    private static final Logger log = LoggerFactory.getLogger(MatchSimulatorService.class);

    private final BallPersistenceService ballPersistenceService;
    private final WebSocketEventPublisher eventPublisher;
    private final CommentaryService commentaryService;
    private final MatchRepository matchRepository;
    private final String demoMatchId;
    private final boolean simulatorEnabled;

    // Single-instance guards: prevent duplicate simulator loops and overlapping ticks.
    private final AtomicBoolean running;
    private final AtomicBoolean tickInProgress = new AtomicBoolean(false);

    public MatchSimulatorService(
            BallPersistenceService ballPersistenceService,
            WebSocketEventPublisher eventPublisher,
            CommentaryService commentaryService,
            MatchRepository matchRepository,
            @Value("${app.simulator.demo-match-id:demo}") String demoMatchId,
            @Value("${app.simulator.enabled:true}") boolean simulatorEnabled,
            @Value("${app.simulator.auto-start:true}") boolean autoStart
    ) {
        this.ballPersistenceService = ballPersistenceService;
        this.eventPublisher = eventPublisher;
        this.commentaryService = commentaryService;
        this.matchRepository = matchRepository;
        this.demoMatchId = demoMatchId;
        this.simulatorEnabled = simulatorEnabled;
        this.running = new AtomicBoolean(simulatorEnabled && autoStart);
    }

    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:3000}", initialDelay = 2500)
    public void scheduledTick() {
        if (!simulatorEnabled || !running.get()) {
            return;
        }
        generateDeliverySafely(demoMatchId);
    }

    public BallPersistenceService.DeliveryOutcome generateDeliverySafely(String matchId) {
        if (!tickInProgress.compareAndSet(false, true)) {
            log.debug("Skipping overlapping simulator tick for match {}", matchId);
            return null;
        }
        try {
            if (!matchRepository.existsById(matchId)) {
                return null;
            }
            BallPersistenceService.DeliveryOutcome outcome =
                    ballPersistenceService.recordNextDelivery(matchId, running.get());

            if (outcome.resetOccurred()) {
                eventPublisher.publishMatchReset(matchId, outcome.scoreboard());
                return outcome;
            }

            // Broadcast live ball immediately; AI commentary runs asynchronously afterward.
            eventPublisher.publishBall(outcome.ball(), outcome.scoreboard());
            commentaryService.generateCommentaryAsync(outcome.ballId());
            return outcome;
        } catch (Exception ex) {
            log.error("Simulator tick failed for match {}: {}", matchId, ex.getMessage(), ex);
            return null;
        } finally {
            tickInProgress.set(false);
        }
    }

    public SimulateResponse start(String matchId) {
        boolean startedNow = running.compareAndSet(false, true);
        int lastSeq = matchRepository.findById(matchId).map(m -> m.getLastSeq()).orElse(0);
        if (!startedNow) {
            return new SimulateResponse(
                    matchId,
                    true,
                    true,
                    "start",
                    lastSeq,
                    "Simulator is already running; duplicate loop prevented."
            );
        }
        return new SimulateResponse(
                matchId,
                true,
                false,
                "start",
                lastSeq,
                "Simulator started."
        );
    }

    public SimulateResponse stop(String matchId) {
        running.set(false);
        int lastSeq = matchRepository.findById(matchId).map(m -> m.getLastSeq()).orElse(0);
        return new SimulateResponse(
                matchId,
                false,
                false,
                "stop",
                lastSeq,
                "Simulator paused."
        );
    }

    public SimulateResponse step(String matchId) {
        BallPersistenceService.DeliveryOutcome outcome = generateDeliverySafely(matchId);
        int lastSeq = matchRepository.findById(matchId).map(m -> m.getLastSeq()).orElse(0);
        if (outcome == null) {
            return new SimulateResponse(matchId, running.get(), false, "step", lastSeq, "Tick skipped because simulator is busy.");
        }
        return new SimulateResponse(matchId, running.get(), false, "step", lastSeq, "Generated next delivery.");
    }

    public SimulateResponse reset(String matchId) {
        if (!tickInProgress.compareAndSet(false, true)) {
            int lastSeq = matchRepository.findById(matchId).map(m -> m.getLastSeq()).orElse(0);
            return new SimulateResponse(matchId, running.get(), true, "reset", lastSeq, "Reset deferred while tick in progress.");
        }
        try {
            var board = ballPersistenceService.resetMatchState(matchId, running.get());
            eventPublisher.publishMatchReset(matchId, board);
            return new SimulateResponse(matchId, running.get(), false, "reset", 0, "Match reset to 0/0 (0.0 overs).");
        } finally {
            tickInProgress.set(false);
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    public String getDemoMatchId() {
        return demoMatchId;
    }
}

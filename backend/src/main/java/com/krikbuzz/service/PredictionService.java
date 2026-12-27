package com.krikbuzz.service;

import com.krikbuzz.dto.PredictionDto;
import com.krikbuzz.dto.PredictionRequest;
import com.krikbuzz.entity.*;
import com.krikbuzz.exception.BadRequestException;
import com.krikbuzz.exception.ConflictException;
import com.krikbuzz.exception.ResourceNotFoundException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.PredictionRepository;
import com.krikbuzz.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class PredictionService {

    private static final Logger log = LoggerFactory.getLogger(PredictionService.class);

    private final PredictionRepository predictionRepository;
    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final UserRepository userRepository;

    public PredictionService(
            PredictionRepository predictionRepository,
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            UserRepository userRepository
    ) {
        this.predictionRepository = predictionRepository;
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PredictionDto submitPrediction(String matchId, Long userId, PredictionRequest request) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        int inningsNumber = request.innings();
        int overNumber = request.over();

        if (inningsNumber < 1 || inningsNumber > 2) {
            throw new BadRequestException("Innings must be 1 or 2");
        }
        if (overNumber < 1 || overNumber > match.getTotalOvers()) {
            throw new BadRequestException("Over must be between 1 and " + match.getTotalOvers());
        }

        // Lock predictions for past innings or any over that has already started.
        if (inningsNumber < match.getCurrentInnings()) {
            throw new ConflictException("Predictions are locked for completed innings " + inningsNumber);
        }

        if (inningsNumber == match.getCurrentInnings()) {
            Innings currentInnings = inningsRepository
                    .findByMatchIdAndInningsNumber(matchId, inningsNumber)
                    .orElse(null);
            int legalBallsBowled = currentInnings != null ? currentInnings.getLegalBalls() : 0;
            int overStartLegalBalls = (overNumber - 1) * 6;
            if (legalBallsBowled >= overStartLegalBalls) {
                throw new ConflictException(
                        "Predictions are locked for over " + overNumber + " because this over has already started"
                );
            }
        }

        if (predictionRepository.existsByUserIdAndMatchIdAndInningsNumberAndOverNumber(
                userId, matchId, inningsNumber, overNumber)) {
            throw new ConflictException(
                    "You have already submitted a prediction for innings " + inningsNumber + ", over " + overNumber
            );
        }

        Prediction prediction = new Prediction(user, match, inningsNumber, overNumber, request.bucket());
        Prediction saved = predictionRepository.save(prediction);
        return PredictionDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PredictionDto> getUserPredictions(String matchId, Long userId) {
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }
        return predictionRepository.findByMatchIdAndUserIdOrderByInningsNumberAscOverNumberAsc(matchId, userId)
                .stream()
                .map(PredictionDto::from)
                .toList();
    }

    @Transactional
    public int scoreOverPredictions(String matchId, int inningsNumber, int overNumber) {
        List<Prediction> pending = predictionRepository
                .findByMatchIdAndInningsNumberAndOverNumberAndScoredFalse(matchId, inningsNumber, overNumber);
        if (pending.isEmpty()) {
            return 0;
        }

        int actualRuns = ballRepository.sumRunsInOver(matchId, inningsNumber, overNumber);
        PredictionBucket actualBucket = PredictionBucket.fromRuns(actualRuns);
        Instant now = Instant.now();

        for (Prediction prediction : pending) {
            int points = prediction.getBucket().scoreAgainst(actualBucket);
            prediction.setActualRuns(actualRuns);
            prediction.setActualBucket(actualBucket);
            prediction.setPoints(points);
            prediction.setCorrect(points == 10);
            prediction.setScored(true);
            prediction.setScoredAt(now);
        }

        predictionRepository.saveAll(pending);
        log.info("Scored {} predictions for match {} innings {} over {} (runs={}, bucket={})",
                pending.size(), matchId, inningsNumber, overNumber, actualRuns, actualBucket.getLabel());
        return pending.size();
    }
}

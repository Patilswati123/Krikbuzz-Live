package com.krikbuzz.service;

import com.krikbuzz.dto.BallDto;
import com.krikbuzz.dto.BallsResponse;
import com.krikbuzz.dto.MatchSummaryDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.Match;
import com.krikbuzz.exception.ResourceNotFoundException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final ScoreboardService scoreboardService;

    public MatchService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            ScoreboardService scoreboardService
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.scoreboardService = scoreboardService;
    }

    @Transactional(readOnly = true)
    public List<MatchSummaryDto> getAllMatches(boolean simulatorRunning) {
        return matchRepository.findAll().stream()
                .map(match -> buildMatchSummary(match, simulatorRunning && "demo".equals(match.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public MatchSummaryDto getMatchById(String matchId, boolean simulatorRunning) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));
        return buildMatchSummary(match, simulatorRunning);
    }

    @Transactional(readOnly = true)
    public BallsResponse getBallsSince(String matchId, int since) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));
        int safeSince = Math.max(0, since);
        List<BallDto> balls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, safeSince)
                .stream()
                .map(BallDto::from)
                .toList();
        int lastSeq = balls.isEmpty() ? match.getLastSeq() : balls.get(balls.size() - 1).seq();
        return new BallsResponse(balls, lastSeq);
    }

    @Transactional(readOnly = true)
    public MatchSummaryDto buildMatchSummary(Match match, boolean simulatorRunning) {
        Innings innings = inningsRepository
                .findByMatchIdAndInningsNumber(match.getId(), match.getCurrentInnings())
                .orElse(null);
        List<Ball> inningsBalls = innings != null
                ? ballRepository.findByMatchIdAndInningsNumberOrderBySeqAsc(match.getId(), innings.getInningsNumber())
                : List.of();
        return scoreboardService.buildSummary(match, innings, inningsBalls, simulatorRunning);
    }
}

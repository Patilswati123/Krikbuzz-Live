package com.krikbuzz.service;

import com.krikbuzz.dto.LeaderboardEntryDto;
import com.krikbuzz.dto.LeaderboardResponse;
import com.krikbuzz.exception.ResourceNotFoundException;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.PredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class LeaderboardService {

    private final PredictionRepository predictionRepository;
    private final MatchRepository matchRepository;

    public LeaderboardService(PredictionRepository predictionRepository, MatchRepository matchRepository) {
        this.predictionRepository = predictionRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId) {
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }

        List<Object[]> rows = predictionRepository.findLeaderboardRows(matchId);
        List<LeaderboardEntryDto> entries = new ArrayList<>();
        int rank = 1;
        for (Object[] row : rows) {
            Long userId = ((Number) row[0]).longValue();
            String name = (String) row[1];
            int totalPoints = ((Number) row[2]).intValue();
            int correctPredictions = ((Number) row[3]).intValue();
            int totalPredictions = ((Number) row[4]).intValue();

            entries.add(new LeaderboardEntryDto(
                    rank++,
                    userId,
                    name,
                    totalPoints,
                    correctPredictions,
                    totalPredictions
            ));
        }

        return new LeaderboardResponse(matchId, entries);
    }
}

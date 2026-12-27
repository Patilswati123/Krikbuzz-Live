package com.krikbuzz;

import com.krikbuzz.dto.LeaderboardResponse;
import com.krikbuzz.dto.PredictionRequest;
import com.krikbuzz.entity.*;
import com.krikbuzz.exception.ConflictException;
import com.krikbuzz.repository.*;
import com.krikbuzz.service.LeaderboardService;
import com.krikbuzz.service.PredictionService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PredictionAndLeaderboardTest {

    @Test
    void locksPredictionWhenOverHasStarted() {
        PredictionRepository predRepo = mock(PredictionRepository.class);
        MatchRepository matchRepo = mock(MatchRepository.class);
        InningsRepository inningsRepo = mock(InningsRepository.class);
        BallRepository ballRepo = mock(BallRepository.class);
        UserRepository userRepo = mock(UserRepository.class);

        Match match = new Match("demo", "IND vs AUS", "India", "Australia", "Mumbai", 20);
        User user = new User("fan@example.com", "hash", "Fan", Role.FAN);
        user.setId(1L);
        Innings innings = new Innings(match, 1, "India", "Australia");
        innings.setLegalBalls(12); // Over 2 finished, Over 3 has started

        when(matchRepo.findById("demo")).thenReturn(Optional.of(match));
        when(userRepo.findById(1L)).thenReturn(Optional.of(user));
        when(inningsRepo.findByMatchIdAndInningsNumber("demo", 1)).thenReturn(Optional.of(innings));

        PredictionService service = new PredictionService(predRepo, matchRepo, inningsRepo, ballRepo, userRepo);

        assertThatThrownBy(() -> service.submitPrediction("demo", 1L, new PredictionRequest(1, 3, PredictionBucket.SIX_TO_TEN)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("locked");
    }

    @Test
    void rejectsDuplicatePredictionForSameUserAndOver() {
        PredictionRepository predRepo = mock(PredictionRepository.class);
        MatchRepository matchRepo = mock(MatchRepository.class);
        InningsRepository inningsRepo = mock(InningsRepository.class);
        BallRepository ballRepo = mock(BallRepository.class);
        UserRepository userRepo = mock(UserRepository.class);

        Match match = new Match("demo", "IND vs AUS", "India", "Australia", "Mumbai", 20);
        User user = new User("fan@example.com", "hash", "Fan", Role.FAN);
        user.setId(1L);
        Innings innings = new Innings(match, 1, "India", "Australia");
        innings.setLegalBalls(6); // Over 2 in progress; Over 5 is open

        when(matchRepo.findById("demo")).thenReturn(Optional.of(match));
        when(userRepo.findById(1L)).thenReturn(Optional.of(user));
        when(inningsRepo.findByMatchIdAndInningsNumber("demo", 1)).thenReturn(Optional.of(innings));
        when(predRepo.existsByUserIdAndMatchIdAndInningsNumberAndOverNumber(1L, "demo", 1, 5)).thenReturn(true);

        PredictionService service = new PredictionService(predRepo, matchRepo, inningsRepo, ballRepo, userRepo);

        assertThatThrownBy(() -> service.submitPrediction("demo", 1L, new PredictionRequest(1, 5, PredictionBucket.ELEVEN_PLUS)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already submitted");
    }

    @Test
    void scoresOverPredictionsAndBuildsLeaderboardRanks() {
        PredictionRepository predRepo = mock(PredictionRepository.class);
        MatchRepository matchRepo = mock(MatchRepository.class);
        InningsRepository inningsRepo = mock(InningsRepository.class);
        BallRepository ballRepo = mock(BallRepository.class);
        UserRepository userRepo = mock(UserRepository.class);

        Match match = new Match("demo", "IND vs AUS", "India", "Australia", "Mumbai", 20);
        User u1 = new User("a@example.com", "h", "Aarav", Role.FAN);
        u1.setId(1L);
        User u2 = new User("b@example.com", "h", "Diya", Role.FAN);
        u2.setId(2L);
        User u3 = new User("c@example.com", "h", "Kabir", Role.FAN);
        u3.setId(3L);

        Prediction p1 = new Prediction(u1, match, 1, 2, PredictionBucket.SIX_TO_TEN);
        Prediction p2 = new Prediction(u2, match, 1, 2, PredictionBucket.ZERO_TO_FIVE);
        Prediction p3 = new Prediction(u3, match, 1, 2, PredictionBucket.ZERO_TO_FIVE);

        when(predRepo.findByMatchIdAndInningsNumberAndOverNumberAndScoredFalse("demo", 1, 2))
                .thenReturn(List.of(p1, p2, p3));
        when(ballRepo.sumRunsInOver("demo", 1, 2)).thenReturn(8); // Actual bucket = 6-10
        when(predRepo.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        PredictionService predService = new PredictionService(predRepo, matchRepo, inningsRepo, ballRepo, userRepo);
        int scored = predService.scoreOverPredictions("demo", 1, 2);

        assertThat(scored).isEqualTo(3);
        assertThat(p1.getPoints()).isEqualTo(10);
        assertThat(p1.isCorrect()).isTrue();
        assertThat(p2.getPoints()).isEqualTo(3);
        assertThat(p2.isCorrect()).isFalse();

        when(matchRepo.existsById("demo")).thenReturn(true);
        when(predRepo.findLeaderboardRows("demo")).thenReturn(List.of(
                new Object[]{1L, "Aarav", 10L, 1L, 1L},
                new Object[]{2L, "Diya", 3L, 0L, 1L}
        ));

        LeaderboardService lbService = new LeaderboardService(predRepo, matchRepo);
        LeaderboardResponse lb = lbService.getLeaderboard("demo");
        assertThat(lb.leaderboard()).hasSize(2);
        assertThat(lb.leaderboard().get(0).rank()).isEqualTo(1);
        assertThat(lb.leaderboard().get(0).totalPoints()).isEqualTo(10);
        assertThat(lb.leaderboard().get(1).rank()).isEqualTo(2);
        assertThat(lb.leaderboard().get(1).totalPoints()).isEqualTo(3);
    }
}

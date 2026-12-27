package com.krikbuzz;

import com.krikbuzz.ai.AskMatchService;
import com.krikbuzz.ai.GeminiClient;
import com.krikbuzz.dto.AskResponse;
import com.krikbuzz.entity.*;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.ScoreboardService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AskMatchServiceTest {

    @Test
    void answersTopScorerAndRefusesUnavailableQuestionsWithoutHallucinating() {
        MatchRepository matchRepo = mock(MatchRepository.class);
        InningsRepository inningsRepo = mock(InningsRepository.class);
        BallRepository ballRepo = mock(BallRepository.class);
        GeminiClient geminiClient = mock(GeminiClient.class);
        when(geminiClient.isConfigured()).thenReturn(false);

        Match match = new Match("demo", "IND vs AUS", "India", "Australia", "Wankhede Stadium, Mumbai", 20);
        Innings innings = new Innings(match, 1, "India", "Australia");
        innings.setRuns(10);
        innings.setWickets(0);
        innings.setLegalBalls(2);

        Ball b1 = new Ball();
        b1.setMatch(match);
        b1.setInnings(innings);
        b1.setSeq(1);
        b1.setInningsNumber(1);
        b1.setOverNumber(1);
        b1.setBallInOver(1);
        b1.setBatsman("Virat Kohli");
        b1.setNonStriker("Rohit Sharma");
        b1.setBowler("Mitchell Starc");
        b1.setRunsOffBat(6);
        b1.setTotalRuns(6);
        b1.setExtraType(ExtraType.NONE);
        b1.setLegalBall(true);

        Ball b2 = new Ball();
        b2.setMatch(match);
        b2.setInnings(innings);
        b2.setSeq(2);
        b2.setInningsNumber(1);
        b2.setOverNumber(1);
        b2.setBallInOver(2);
        b2.setBatsman("Rohit Sharma");
        b2.setNonStriker("Virat Kohli");
        b2.setBowler("Mitchell Starc");
        b2.setRunsOffBat(4);
        b2.setTotalRuns(4);
        b2.setExtraType(ExtraType.NONE);
        b2.setLegalBall(true);

        when(matchRepo.findById("demo")).thenReturn(Optional.of(match));
        when(inningsRepo.findByMatchIdAndInningsNumber("demo", 1)).thenReturn(Optional.of(innings));
        when(ballRepo.findByMatchIdAndInningsNumberOrderBySeqAsc("demo", 1)).thenReturn(List.of(b1, b2));

        AskMatchService askService = new AskMatchService(
                matchRepo, inningsRepo, ballRepo, new ScoreboardService(), geminiClient
        );

        AskResponse topScorer = askService.answerQuestion("demo", "Who is the top scorer?");
        assertThat(topScorer.grounded()).isTrue();
        assertThat(topScorer.answer()).contains("Virat Kohli").contains("6 runs");

        AskResponse score = askService.answerQuestion("demo", "What is the score?");
        assertThat(score.answer()).contains("10/0").contains("0.2");

        AskResponse unknown = askService.answerQuestion("demo", "What is the weather forecast tomorrow?");
        assertThat(unknown.answer().toLowerCase()).contains("not available");
    }
}

package com.krikbuzz;

import com.krikbuzz.entity.PredictionBucket;
import com.krikbuzz.service.RateLimiterService;
import com.krikbuzz.ai.ModerationService;
import com.krikbuzz.ai.GeminiClient;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class CoreDomainRulesTest {

    @Test
    void predictionBucketScoringMatchesRules() {
        assertThat(PredictionBucket.fromRuns(0)).isEqualTo(PredictionBucket.ZERO_TO_FIVE);
        assertThat(PredictionBucket.fromRuns(5)).isEqualTo(PredictionBucket.ZERO_TO_FIVE);
        assertThat(PredictionBucket.fromRuns(6)).isEqualTo(PredictionBucket.SIX_TO_TEN);
        assertThat(PredictionBucket.fromRuns(10)).isEqualTo(PredictionBucket.SIX_TO_TEN);
        assertThat(PredictionBucket.fromRuns(11)).isEqualTo(PredictionBucket.ELEVEN_PLUS);
        assertThat(PredictionBucket.fromRuns(24)).isEqualTo(PredictionBucket.ELEVEN_PLUS);

        // Exact = 10 points
        assertThat(PredictionBucket.ZERO_TO_FIVE.scoreAgainst(PredictionBucket.ZERO_TO_FIVE)).isEqualTo(10);
        assertThat(PredictionBucket.SIX_TO_TEN.scoreAgainst(PredictionBucket.SIX_TO_TEN)).isEqualTo(10);
        assertThat(PredictionBucket.ELEVEN_PLUS.scoreAgainst(PredictionBucket.ELEVEN_PLUS)).isEqualTo(10);

        // Adjacent = 3 points
        assertThat(PredictionBucket.ZERO_TO_FIVE.scoreAgainst(PredictionBucket.SIX_TO_TEN)).isEqualTo(3);
        assertThat(PredictionBucket.SIX_TO_TEN.scoreAgainst(PredictionBucket.ZERO_TO_FIVE)).isEqualTo(3);
        assertThat(PredictionBucket.SIX_TO_TEN.scoreAgainst(PredictionBucket.ELEVEN_PLUS)).isEqualTo(3);
        assertThat(PredictionBucket.ELEVEN_PLUS.scoreAgainst(PredictionBucket.SIX_TO_TEN)).isEqualTo(3);

        // Non-adjacent = 0 points
        assertThat(PredictionBucket.ZERO_TO_FIVE.scoreAgainst(PredictionBucket.ELEVEN_PLUS)).isEqualTo(0);
        assertThat(PredictionBucket.ELEVEN_PLUS.scoreAgainst(PredictionBucket.ZERO_TO_FIVE)).isEqualTo(0);
    }

    @Test
    void rateLimiterAllowsFiveMessagesInTenSecondsAndBlocksSixth() {
        RateLimiterService limiter = new RateLimiterService(5, 10);
        long baseTime = 1_000_000L;

        for (int i = 0; i < 5; i++) {
            assertThat(limiter.allowMessage(42L, baseTime + i * 1000L)).isTrue();
        }
        // 6th message within 10s window is blocked
        assertThat(limiter.allowMessage(42L, baseTime + 5000L)).isFalse();
        // After window slides past first message, allowed again
        assertThat(limiter.allowMessage(42L, baseTime + 10_001L)).isTrue();
        // Another user is unaffected
        assertThat(limiter.allowMessage(99L, baseTime + 5000L)).isTrue();
    }

    @Test
    void moderationBlocksAbusiveMessagesAndAllowsCricketChat() {
        GeminiClient geminiClient = Mockito.mock(GeminiClient.class);
        when(geminiClient.isConfigured()).thenReturn(false);

        ModerationService moderation = new ModerationService(geminiClient);

        assertThat(moderation.checkMessage("What a fantastic cover drive!").allowed()).isTrue();
        assertThat(moderation.checkMessage("You are an idiot loser").allowed()).isFalse();
        assertThat(moderation.checkMessage("kill yourself").allowed()).isFalse();
    }
}

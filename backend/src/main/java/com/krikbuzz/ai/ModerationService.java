package com.krikbuzz.ai;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class ModerationService {

    public record ModerationResult(boolean allowed, String reason, String engine) {}

    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            Pattern.compile("\\b(idiot|moron|stupid\\s+bitch|bastard|asshole|fuck|fucking|shit|bitch|slut|whore|cunt|dickhead|motherfucker|mf)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(kill\\s+yourself|kys|i\\s+will\\s+kill|die\\s+loser|rape)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(nigger|faggot|retard|chutiya|madarchod|behenchod|bhosdike|harami|gaandu)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(free\\s+crypto|buy\\s+followers|click\\s+here\\s+to\\s+win|telegram\\s+scam)\\b", Pattern.CASE_INSENSITIVE)
    );

    private final GeminiClient geminiClient;

    public ModerationService(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    public ModerationResult checkMessage(String text) {
        if (text == null || text.isBlank()) {
            return new ModerationResult(false, "Empty message is not allowed", "local-filter");
        }

        // Fast local safety filter catches explicit profanity, slurs, threats, and obvious spam immediately.
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(text).find()) {
                return new ModerationResult(false, "Message contains abusive or inappropriate language", "safety-filter");
            }
        }

        if (geminiClient.isConfigured()) {
            String systemPrompt = """
                    You are a strict real-time cricket fan chat moderator.
                    Classify whether the user's message is safe for a family-friendly sports chat.
                    Block hate speech, harassment, slurs, explicit profanity, threats, personal attacks, or spam.
                    Normal cricket banter (e.g., 'What a yorker!', 'Terrible drop!', 'India will win!') is ALLOWED.
                    Reply with EXACTLY one line:
                    ALLOW
                    or
                    BLOCK: <short reason>
                    """;

            Optional<String> verdict = geminiClient.generateText(systemPrompt, "Message: " + text);
            if (verdict.isPresent()) {
                String cleaned = verdict.get().trim();
                if (cleaned.toUpperCase(Locale.ROOT).startsWith("BLOCK")) {
                    String reason = cleaned.contains(":")
                            ? cleaned.substring(cleaned.indexOf(':') + 1).trim()
                            : "Blocked by AI moderation policy";
                    return new ModerationResult(false, reason.isEmpty() ? "Blocked by AI moderation policy" : reason, "gemini");
                }
                if (cleaned.toUpperCase(Locale.ROOT).startsWith("ALLOW")) {
                    return new ModerationResult(true, null, "gemini");
                }
            }
        }

        return new ModerationResult(true, null, "safety-filter");
    }
}

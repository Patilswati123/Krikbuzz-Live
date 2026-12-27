package com.krikbuzz.service;

import com.krikbuzz.ai.ModerationService;
import com.krikbuzz.dto.ChatMessageDto;
import com.krikbuzz.dto.ChatRequest;
import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.User;
import com.krikbuzz.exception.ContentModeratedException;
import com.krikbuzz.exception.RateLimitExceededException;
import com.krikbuzz.exception.ResourceNotFoundException;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.websocket.WebSocketEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final RateLimiterService rateLimiterService;
    private final ModerationService moderationService;
    private final WebSocketEventPublisher eventPublisher;

    public ChatService(
            ChatMessageRepository chatMessageRepository,
            MatchRepository matchRepository,
            UserRepository userRepository,
            RateLimiterService rateLimiterService,
            ModerationService moderationService,
            WebSocketEventPublisher eventPublisher
    ) {
        this.chatMessageRepository = chatMessageRepository;
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.rateLimiterService = rateLimiterService;
        this.moderationService = moderationService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(noRollbackFor = ContentModeratedException.class)
    public ChatMessageDto postMessage(String matchId, Long userId, ChatRequest request) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!rateLimiterService.allowMessage(userId)) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded: maximum " + rateLimiterService.getMaxMessages()
                            + " messages per " + rateLimiterService.getWindowSeconds() + " seconds."
            );
        }

        String text = request.text().trim();
        ModerationService.ModerationResult moderation = moderationService.checkMessage(text);
        if (!moderation.allowed()) {
            // Audit blocked message in DB without broadcasting it to fans.
            ChatMessage blockedRecord = new ChatMessage(
                    match, user, user.getName(), text, true, moderation.reason()
            );
            chatMessageRepository.save(blockedRecord);
            throw new ContentModeratedException(
                    "Message blocked by moderation: " + moderation.reason(),
                    moderation.reason()
            );
        }

        ChatMessage message = new ChatMessage(match, user, user.getName(), text, false, null);
        ChatMessage saved = chatMessageRepository.save(message);
        ChatMessageDto dto = ChatMessageDto.from(saved);
        eventPublisher.publishChat(dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getRecentMessages(String matchId, int limit) {
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }
        int safeLimit = Math.max(1, Math.min(limit, 100));
        List<ChatMessage> rows = chatMessageRepository
                .findByMatchIdAndBlockedFalseOrderByCreatedAtDesc(matchId, PageRequest.of(0, safeLimit));
        List<ChatMessageDto> dtos = new ArrayList<>(rows.stream().map(ChatMessageDto::from).toList());
        Collections.reverse(dtos);
        return dtos;
    }
}

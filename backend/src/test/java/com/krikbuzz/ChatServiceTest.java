package com.krikbuzz;

import com.krikbuzz.ai.ModerationService;
import com.krikbuzz.dto.ChatMessageDto;
import com.krikbuzz.dto.ChatRequest;
import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.exception.ContentModeratedException;
import com.krikbuzz.exception.RateLimitExceededException;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.ChatService;
import com.krikbuzz.service.RateLimiterService;
import com.krikbuzz.websocket.WebSocketEventPublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ChatServiceTest {

    @Test
    void allowsCleanMessageBlocksModeratedMessageWithoutBroadcastAndEnforcesRateLimit() {
        ChatMessageRepository chatRepo = mock(ChatMessageRepository.class);
        MatchRepository matchRepo = mock(MatchRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        ModerationService moderation = mock(ModerationService.class);
        WebSocketEventPublisher publisher = mock(WebSocketEventPublisher.class);
        RateLimiterService limiter = new RateLimiterService(5, 10);

        Match match = new Match("demo", "IND vs AUS", "India", "Australia", "Mumbai", 20);
        User user = new User("fan@example.com", "hash", "Rohan", Role.FAN);
        user.setId(7L);

        when(matchRepo.findById("demo")).thenReturn(Optional.of(match));
        when(userRepo.findById(7L)).thenReturn(Optional.of(user));
        when(chatRepo.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(100L);
            return m;
        });

        ChatService chatService = new ChatService(chatRepo, matchRepo, userRepo, limiter, moderation, publisher);

        // 1. Clean message is saved and broadcast
        when(moderation.checkMessage("Great shot!")).thenReturn(new ModerationService.ModerationResult(true, null, "gemini"));
        ChatMessageDto sent = chatService.postMessage("demo", 7L, new ChatRequest("Great shot!"));
        assertThat(sent.text()).isEqualTo("Great shot!");
        verify(publisher, times(1)).publishChat(any(ChatMessageDto.class));

        // 2. Abusive message is audited as blocked=true, throws 422 exception, and is NOT broadcast
        when(moderation.checkMessage("abusive text"))
                .thenReturn(new ModerationService.ModerationResult(false, "Abusive language", "gemini"));
        assertThatThrownBy(() -> chatService.postMessage("demo", 7L, new ChatRequest("abusive text")))
                .isInstanceOf(ContentModeratedException.class)
                .hasMessageContaining("Abusive language");

        ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(chatRepo, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(1).isBlocked()).isTrue();
        verify(publisher, times(1)).publishChat(any(ChatMessageDto.class));

        // 3. Remaining 3 allowed messages hit the 5-message limit; 6th throws 429
        when(moderation.checkMessage("Go India!")).thenReturn(new ModerationService.ModerationResult(true, null, "gemini"));
        chatService.postMessage("demo", 7L, new ChatRequest("Go India!"));
        chatService.postMessage("demo", 7L, new ChatRequest("Go India!"));
        chatService.postMessage("demo", 7L, new ChatRequest("Go India!"));

        assertThatThrownBy(() -> chatService.postMessage("demo", 7L, new ChatRequest("Go India!")))
                .isInstanceOf(RateLimitExceededException.class);
    }
}

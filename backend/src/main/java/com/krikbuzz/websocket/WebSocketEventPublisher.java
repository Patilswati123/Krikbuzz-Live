package com.krikbuzz.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.dto.BallDto;
import com.krikbuzz.dto.ChatMessageDto;
import com.krikbuzz.dto.MatchSummaryDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class WebSocketEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(WebSocketEventPublisher.class);

    private final MatchWebSocketSessionManager sessionManager;
    private final ObjectMapper objectMapper;

    public WebSocketEventPublisher(MatchWebSocketSessionManager sessionManager, ObjectMapper objectMapper) {
        this.sessionManager = sessionManager;
        this.objectMapper = objectMapper;
    }

    public String serializeBallEvent(BallDto ball, MatchSummaryDto scoreboard) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "ball");
        payload.put("matchId", ball.matchId());
        payload.put("seq", ball.seq());
        payload.put("ball", ball);
        if (scoreboard != null) {
            payload.put("scoreboard", scoreboard);
        }
        return toJson(payload);
    }

    public void publishBall(BallDto ball, MatchSummaryDto scoreboard) {
        String json = serializeBallEvent(ball, scoreboard);
        sessionManager.broadcastBall(ball.matchId(), ball.seq(), json);
    }

    public void publishCommentary(String matchId, int seq, String commentary) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "commentary");
        payload.put("matchId", matchId);
        payload.put("seq", seq);
        payload.put("commentary", commentary);
        sessionManager.broadcastEvent(matchId, toJson(payload));
    }

    public void publishChat(ChatMessageDto chatMessage) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "chat");
        payload.put("matchId", chatMessage.matchId());
        payload.put("message", chatMessage);
        sessionManager.broadcastEvent(chatMessage.matchId(), toJson(payload));
    }

    public void publishMatchReset(String matchId, MatchSummaryDto scoreboard) {
        sessionManager.resetMatchCursors(matchId, ignored -> 0);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "reset");
        payload.put("matchId", matchId);
        payload.put("seq", 0);
        payload.put("scoreboard", scoreboard);
        sessionManager.broadcastEvent(matchId, toJson(payload));
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize WebSocket event", ex);
            throw new IllegalStateException("Failed to serialize WebSocket payload", ex);
        }
    }
}

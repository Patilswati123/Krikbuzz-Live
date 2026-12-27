package com.krikbuzz.websocket;

import com.krikbuzz.dto.BallDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.repository.BallRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.List;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private final MatchWebSocketSessionManager sessionManager;
    private final WebSocketEventPublisher eventPublisher;
    private final BallRepository ballRepository;

    public MatchWebSocketHandler(
            MatchWebSocketSessionManager sessionManager,
            WebSocketEventPublisher eventPublisher,
            BallRepository ballRepository
    ) {
        this.sessionManager = sessionManager;
        this.eventPublisher = eventPublisher;
        this.ballRepository = ballRepository;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String matchId = (String) session.getAttributes().getOrDefault(MatchWebSocketHandshakeInterceptor.ATTR_MATCH_ID, "demo");
        int since = (Integer) session.getAttributes().getOrDefault(MatchWebSocketHandshakeInterceptor.ATTR_SINCE, 0);

        sessionManager.registerAndReplay(session, matchId, since, () -> loadMissedBalls(matchId, since));
    }

    protected List<MatchWebSocketSessionManager.ReplayBall> loadMissedBalls(String matchId, int since) {
        List<Ball> missed = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since);
        return missed.stream()
                .map(ball -> {
                    BallDto dto = BallDto.from(ball);
                    String json = eventPublisher.serializeBallEvent(dto, null);
                    return new MatchWebSocketSessionManager.ReplayBall(dto.seq(), json);
                })
                .toList();
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        if (payload != null && payload.contains("\"ping\"")) {
            session.sendMessage(new TextMessage("{\"type\":\"pong\"}"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String matchId = (String) session.getAttributes().get(MatchWebSocketHandshakeInterceptor.ATTR_MATCH_ID);
        sessionManager.removeSession(matchId, session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        String matchId = (String) session.getAttributes().get(MatchWebSocketHandshakeInterceptor.ATTR_MATCH_ID);
        sessionManager.removeSession(matchId, session.getId());
    }
}

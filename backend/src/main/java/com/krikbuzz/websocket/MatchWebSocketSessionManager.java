package com.krikbuzz.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

@Component
public class MatchWebSocketSessionManager {

    private static final Logger log = LoggerFactory.getLogger(MatchWebSocketSessionManager.class);

    public record ReplayBall(int seq, String jsonPayload) {}

    static final class ClientSessionState {
        final WebSocketSession session;
        final Object sendLock = new Object();
        boolean replaying = true;
        int lastSentSeq;
        final TreeMap<Integer, String> liveBallBuffer = new TreeMap<>();
        final List<String> nonBallBuffer = new ArrayList<>();

        ClientSessionState(WebSocketSession session, int initialSince) {
            this.session = session;
            this.lastSentSeq = initialSince;
        }
    }

    private final ConcurrentHashMap<String, ConcurrentHashMap<String, ClientSessionState>> matchSessions =
            new ConcurrentHashMap<>();

    public void registerAndReplay(
            WebSocketSession session,
            String matchId,
            int since,
            Supplier<List<ReplayBall>> missedBallsLoader
    ) {
        ClientSessionState state = new ClientSessionState(session, since);
        matchSessions
                .computeIfAbsent(matchId, k -> new ConcurrentHashMap<>())
                .put(session.getId(), state);

        try {
            // Load missed balls AFTER registering so concurrent live broadcasts are buffered.
            // Sort a copy because callers (e.g. Stream.toList()) may return an unmodifiable list.
            List<ReplayBall> loaded = missedBallsLoader.get();
            List<ReplayBall> missedBalls = loaded == null
                    ? Collections.emptyList()
                    : loaded.stream()
                            .sorted(Comparator.comparingInt(ReplayBall::seq))
                            .toList();

            log.info("WebSocket session {} connected to match {} (since={}), replaying {} missed ball(s)",
                    session.getId(), matchId, since, missedBalls.size());

            for (ReplayBall replayBall : missedBalls) {
                synchronized (state.sendLock) {
                    if (!state.session.isOpen()) {
                        return;
                    }
                    if (replayBall.seq() > state.lastSentSeq) {
                        sendRaw(state, replayBall.jsonPayload());
                        state.lastSentSeq = replayBall.seq();
                    }
                }
            }

            // Atomically flush any buffered live balls (deduped) and switch session to LIVE mode.
            synchronized (state.sendLock) {
                if (!state.session.isOpen()) {
                    return;
                }
                for (Map.Entry<Integer, String> entry : state.liveBallBuffer.entrySet()) {
                    int seq = entry.getKey();
                    if (seq > state.lastSentSeq) {
                        sendRaw(state, entry.getValue());
                        state.lastSentSeq = seq;
                    }
                }
                state.liveBallBuffer.clear();

                for (String bufferedMessage : state.nonBallBuffer) {
                    sendRaw(state, bufferedMessage);
                }
                state.nonBallBuffer.clear();
                state.replaying = false;
            }
        } catch (Exception ex) {
            log.warn("Error during WebSocket replay for match {} session {}: {}", matchId, session.getId(), ex.getMessage(), ex);
            removeSession(matchId, session.getId());
        }
    }

    public void broadcastBall(String matchId, int seq, String jsonPayload) {
        ConcurrentHashMap<String, ClientSessionState> sessions = matchSessions.get(matchId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (ClientSessionState state : sessions.values()) {
            synchronized (state.sendLock) {
                if (!state.session.isOpen()) {
                    sessions.remove(state.session.getId());
                    continue;
                }
                if (state.replaying) {
                    if (seq > state.lastSentSeq) {
                        state.liveBallBuffer.putIfAbsent(seq, jsonPayload);
                    }
                } else if (seq > state.lastSentSeq) {
                    if (sendRaw(state, jsonPayload)) {
                        state.lastSentSeq = seq;
                    } else {
                        sessions.remove(state.session.getId());
                    }
                }
            }
        }
    }

    public void broadcastEvent(String matchId, String jsonPayload) {
        ConcurrentHashMap<String, ClientSessionState> sessions = matchSessions.get(matchId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (ClientSessionState state : sessions.values()) {
            synchronized (state.sendLock) {
                if (!state.session.isOpen()) {
                    sessions.remove(state.session.getId());
                    continue;
                }
                if (state.replaying) {
                    state.nonBallBuffer.add(jsonPayload);
                } else if (!sendRaw(state, jsonPayload)) {
                    sessions.remove(state.session.getId());
                }
            }
        }
    }

    public void resetMatchCursors(String matchId, Function<Integer, Integer> cursorMapper) {
        ConcurrentHashMap<String, ClientSessionState> sessions = matchSessions.get(matchId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (ClientSessionState state : sessions.values()) {
            synchronized (state.sendLock) {
                state.lastSentSeq = cursorMapper.apply(state.lastSentSeq);
                state.liveBallBuffer.clear();
            }
        }
    }

    public void removeSession(String matchId, String sessionId) {
        if (matchId == null || sessionId == null) {
            return;
        }
        ConcurrentHashMap<String, ClientSessionState> sessions = matchSessions.get(matchId);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                matchSessions.remove(matchId);
            }
        }
    }

    public int getActiveSessionCount(String matchId) {
        ConcurrentHashMap<String, ClientSessionState> sessions = matchSessions.get(matchId);
        return sessions == null ? 0 : sessions.size();
    }

    private boolean sendRaw(ClientSessionState state, String payload) {
        try {
            state.session.sendMessage(new TextMessage(payload));
            return true;
        } catch (IOException | IllegalStateException ex) {
            log.debug("Failed to send WebSocket message to session {}: {}", state.session.getId(), ex.getMessage());
            return false;
        }
    }
}

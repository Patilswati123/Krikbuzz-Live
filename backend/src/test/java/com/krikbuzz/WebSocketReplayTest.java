package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.krikbuzz.dto.BallDto;
import com.krikbuzz.dto.MatchSummaryDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import com.krikbuzz.websocket.MatchWebSocketHandshakeInterceptor;
import com.krikbuzz.websocket.MatchWebSocketSessionManager;
import com.krikbuzz.websocket.MatchWebSocketSessionManager.ReplayBall;
import com.krikbuzz.websocket.WebSocketEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WebSocketReplayTest {

    @Test
    void replaysMissedBallsBeforeLiveMessagesWithoutDuplicatesOrGaps() throws Exception {
        MatchWebSocketSessionManager manager = new MatchWebSocketSessionManager();
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("sess-1");
        when(session.isOpen()).thenReturn(true);

        List<String> received = new CopyOnWriteArrayList<>();
        doAnswer(inv -> {
            TextMessage msg = inv.getArgument(0);
            received.add(msg.getPayload());
            return null;
        }).when(session).sendMessage(any(TextMessage.class));

        manager.registerAndReplay(session, "demo", 2, () -> {
            // Simulate concurrent live deliveries arriving WHILE replay DB query is running!
            manager.broadcastBall("demo", 4, "{\"type\":\"ball\",\"seq\":4}");
            manager.broadcastBall("demo", 5, "{\"type\":\"ball\",\"seq\":5}");
            // Return an UNMODIFIABLE list (just like Stream.toList() in MatchWebSocketHandler)
            return Stream.of(
                    new ReplayBall(4, "{\"type\":\"ball\",\"seq\":4}"),
                    new ReplayBall(3, "{\"type\":\"ball\",\"seq\":3}")
            ).toList();
        });

        assertThat(manager.getActiveSessionCount("demo")).isEqualTo(1);

        // Subsequent live message after replay finishes
        manager.broadcastBall("demo", 6, "{\"type\":\"ball\",\"seq\":6}");
        // Duplicate old seq must be ignored
        manager.broadcastBall("demo", 5, "{\"type\":\"ball\",\"seq\":5}");

        assertThat(received).containsExactly(
                "{\"type\":\"ball\",\"seq\":3}",
                "{\"type\":\"ball\",\"seq\":4}",
                "{\"type\":\"ball\",\"seq\":5}",
                "{\"type\":\"ball\",\"seq\":6}"
        );
    }

    @Test
    void emptyUnmodifiableReplayStillReceivesLiveBalls() throws Exception {
        MatchWebSocketSessionManager manager = new MatchWebSocketSessionManager();
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("sess-empty");
        when(session.isOpen()).thenReturn(true);

        List<String> received = new CopyOnWriteArrayList<>();
        doAnswer(inv -> {
            TextMessage msg = inv.getArgument(0);
            received.add(msg.getPayload());
            return null;
        }).when(session).sendMessage(any(TextMessage.class));

        // Simulates connecting with since=0 when DB has no balls yet (Stream.toList() returns immutable empty list)
        manager.registerAndReplay(session, "demo", 0, () -> Stream.<ReplayBall>empty().toList());

        assertThat(manager.getActiveSessionCount("demo")).isEqualTo(1);

        manager.broadcastBall("demo", 1, "{\"type\":\"ball\",\"seq\":1}");
        manager.broadcastBall("demo", 2, "{\"type\":\"ball\",\"seq\":2}");

        assertThat(received).containsExactly(
                "{\"type\":\"ball\",\"seq\":1}",
                "{\"type\":\"ball\",\"seq\":2}"
        );
    }

    @Test
    void handlerReplaysRealJsonPayloadsInOrderAndPublishesLiveWithScoreboard() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        MatchWebSocketSessionManager sessionManager = new MatchWebSocketSessionManager();
        WebSocketEventPublisher publisher = new WebSocketEventPublisher(sessionManager, objectMapper);
        BallRepository ballRepository = mock(BallRepository.class);
        MatchWebSocketHandler handler = new MatchWebSocketHandler(sessionManager, publisher, ballRepository);

        Match match = new Match("demo", "IND vs AUS", "India", "Australia", "Mumbai", 20);
        Innings innings = new Innings(match, 1, "India", "Australia");

        Ball b1 = makeBall(match, innings, 1, 1, 1, 4);
        Ball b2 = makeBall(match, innings, 2, 1, 2, 1);
        Ball b3 = makeBall(match, innings, 3, 1, 3, 6);

        // Simulate handshake query parsing for ws://localhost:8081/ws?matchId=demo&since=0
        MatchWebSocketHandshakeInterceptor interceptor = new MatchWebSocketHandshakeInterceptor();
        ServerHttpRequest request = mock(ServerHttpRequest.class);
        ServerHttpResponse response = mock(ServerHttpResponse.class);
        when(request.getURI()).thenReturn(URI.create("ws://localhost:8081/ws?matchId=demo&since=0"));
        Map<String, Object> attrs = new HashMap<>();
        assertThat(interceptor.beforeHandshake(request, response, handler, attrs)).isTrue();
        assertThat(attrs.get(MatchWebSocketHandshakeInterceptor.ATTR_MATCH_ID)).isEqualTo("demo");
        assertThat(attrs.get(MatchWebSocketHandshakeInterceptor.ATTR_SINCE)).isEqualTo(0);

        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("sess-full");
        when(session.isOpen()).thenReturn(true);
        when(session.getAttributes()).thenReturn(attrs);

        List<String> received = new CopyOnWriteArrayList<>();
        doAnswer(inv -> {
            TextMessage msg = inv.getArgument(0);
            received.add(msg.getPayload());
            return null;
        }).when(session).sendMessage(any(TextMessage.class));

        // Return unmodifiable Stream.toList() from repository, just like JPA + stream
        when(ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc("demo", 0))
                .thenReturn(Stream.of(b1, b2).toList());

        handler.afterConnectionEstablished(session);
        assertThat(sessionManager.getActiveSessionCount("demo")).isEqualTo(1);

        // Publish live ball #3 with scoreboard
        MatchSummaryDto scoreboard = new MatchSummaryDto(
                "demo", "IND vs AUS", "India", "Australia", "Mumbai", MatchStatus.LIVE,
                20, 1, "India", "Australia", 11, 0, 3, "0.3", 22.0, 0, 1, 3,
                List.of(), null, List.of(), List.of(), true, Instant.now()
        );
        publisher.publishBall(BallDto.from(b3), scoreboard);

        assertThat(received).hasSize(3);

        JsonNode m1 = objectMapper.readTree(received.get(0));
        JsonNode m2 = objectMapper.readTree(received.get(1));
        JsonNode m3 = objectMapper.readTree(received.get(2));

        // Replay balls come first in increasing seq order with type="ball", matchId, integer seq, ball object
        assertThat(m1.get("type").asText()).isEqualTo("ball");
        assertThat(m1.get("matchId").asText()).isEqualTo("demo");
        assertThat(m1.get("seq").isInt()).isTrue();
        assertThat(m1.get("seq").asInt()).isEqualTo(1);
        assertThat(m1.get("ball").isObject()).isTrue();
        assertThat(m1.has("scoreboard")).isFalse();

        assertThat(m2.get("seq").asInt()).isEqualTo(2);

        // Live broadcast arrives after replay and includes scoreboard
        assertThat(m3.get("type").asText()).isEqualTo("ball");
        assertThat(m3.get("matchId").asText()).isEqualTo("demo");
        assertThat(m3.get("seq").isInt()).isTrue();
        assertThat(m3.get("seq").asInt()).isEqualTo(3);
        assertThat(m3.get("ball").isObject()).isTrue();
        assertThat(m3.get("scoreboard").isObject()).isTrue();
        assertThat(m3.get("scoreboard").get("runs").asInt()).isEqualTo(11);
        assertThat(m3.get("scoreboard").get("overs").asText()).isEqualTo("0.3");
    }

    private Ball makeBall(Match match, Innings innings, int seq, int over, int ballInOver, int runs) {
        Ball b = new Ball();
        b.setId((long) seq);
        b.setMatch(match);
        b.setInnings(innings);
        b.setSeq(seq);
        b.setInningsNumber(1);
        b.setOverNumber(over);
        b.setBallInOver(ballInOver);
        b.setBatsman("Virat Kohli");
        b.setNonStriker("Rohit Sharma");
        b.setBowler("Mitchell Starc");
        b.setRunsOffBat(runs);
        b.setExtraRuns(0);
        b.setTotalRuns(runs);
        b.setExtraType(ExtraType.NONE);
        b.setLegalBall(true);
        b.setWicket(false);
        b.setScoreRuns(runs);
        b.setScoreWickets(0);
        b.setScoreOvers("0." + ballInOver);
        return b;
    }
}

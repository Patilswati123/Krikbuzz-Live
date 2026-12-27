package com.krikbuzz;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.ai.AskMatchService;
import com.krikbuzz.ai.ModerationService;
import com.krikbuzz.config.SecurityConfig;
import com.krikbuzz.controller.*;
import com.krikbuzz.dto.*;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.exception.ContentModeratedException;
import com.krikbuzz.exception.GlobalExceptionHandler;
import com.krikbuzz.exception.RateLimitExceededException;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.security.CustomUserDetails;
import com.krikbuzz.security.CustomUserDetailsService;
import com.krikbuzz.security.JwtAuthenticationFilter;
import com.krikbuzz.security.JwtService;
import com.krikbuzz.service.*;
import com.krikbuzz.simulator.MatchSimulatorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        HealthController.class,
        AuthController.class,
        MatchController.class,
        PredictionController.class,
        LeaderboardController.class,
        ChatController.class,
        AskMatchController.class,
        AdminSimulatorController.class
})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
class ApiSecurityAndFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean private CustomUserDetailsService userDetailsService;
    @MockBean private AuthService authService;
    @MockBean private MatchService matchService;
    @MockBean private MatchSimulatorService simulatorService;
    @MockBean private MatchRepository matchRepository;
    @MockBean private PredictionService predictionService;
    @MockBean private LeaderboardService leaderboardService;
    @MockBean private ChatService chatService;
    @MockBean private AskMatchService askMatchService;

    private User makeUser(Long id, String email, String name, Role role) {
        User u = new User(email, "encoded", name, role);
        u.setId(id);
        return u;
    }

    @Test
    void healthEndpointIsPublicAndReturnsOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ok\"}", true));
    }

    @Test
    void signupAndLoginReturnTokenAndUserWithoutPassword() throws Exception {
        UserDto dto = new UserDto(1L, "fan@example.com", "Test Fan", Role.FAN, Instant.now());
        when(authService.signup(any())).thenReturn(new AuthResponse("jwt-token-123", dto));
        when(authService.login(any())).thenReturn(new AuthResponse("jwt-token-456", dto));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@example.com\",\"password\":\"Fan@12345\",\"name\":\"Test Fan\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("jwt-token-123"))
                .andExpect(jsonPath("$.user.email").value("fan@example.com"))
                .andExpect(jsonPath("$.user.name").value("Test Fan"))
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@example.com\",\"password\":\"Fan@12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token-456"))
                .andExpect(jsonPath("$.user.email").value("fan@example.com"))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void duplicateSignupAndInvalidLoginReturn409And401() throws Exception {
        when(authService.signup(any()))
                .thenThrow(new com.krikbuzz.exception.ConflictException("An account with this email already exists"));
        when(authService.login(any()))
                .thenThrow(new org.springframework.security.authentication.BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@example.com\",\"password\":\"Fan@12345\",\"name\":\"Test Fan\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@example.com\",\"password\":\"WrongPass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void protectedEndpointsRejectMissingAndInvalidJwt() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer tampered.invalid.token"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":5,\"bucket\":\"6-10\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hello\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer tampered.invalid.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void simulateEndpointRejectsUnauthenticatedAndFanAndAllowsAdmin() throws Exception {
        User fan = makeUser(10L, "fan@example.com", "Fan User", Role.FAN);
        User admin = makeUser(20L, "admin@example.com", "Admin User", Role.ADMIN);

        when(userDetailsService.loadUserByUsername("fan@example.com")).thenReturn(new CustomUserDetails(fan));
        when(userDetailsService.loadUserByUsername("admin@example.com")).thenReturn(new CustomUserDetails(admin));
        when(matchRepository.existsById("demo")).thenReturn(true);
        when(simulatorService.start("demo")).thenReturn(
                new SimulateResponse("demo", true, true, "start", 5, "Simulator is already running; duplicate loop prevented.")
        );

        String fanToken = jwtService.generateToken(fan);
        String adminToken = jwtService.generateToken(admin);

        // No token -> 401
        mockMvc.perform(post("/api/matches/demo/simulate"))
                .andExpect(status().isUnauthorized());

        // FAN -> 403
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        // ADMIN -> 200
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"start\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyRunning").value(true))
                .andExpect(jsonPath("$.simulatorRunning").value(true));
    }

    @Test
    void liveBallsEndpointReturnsExpectedShape() throws Exception {
        when(matchService.getBallsSince("demo", 2)).thenReturn(new BallsResponse(List.of(), 2));
        mockMvc.perform(get("/api/matches/demo/balls?since=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls").isArray())
                .andExpect(jsonPath("$.lastSeq").value(2));
    }

    @Test
    void chatReturns422WhenBlockedByModerationAnd429WhenRateLimited() throws Exception {
        User fan = makeUser(11L, "chat@example.com", "Chatter", Role.FAN);
        when(userDetailsService.loadUserByUsername("chat@example.com")).thenReturn(new CustomUserDetails(fan));
        String token = jwtService.generateToken(fan);

        when(chatService.postMessage(eq("demo"), eq(11L), any()))
                .thenThrow(new ContentModeratedException("Message blocked by moderation", "Abusive language"))
                .thenThrow(new RateLimitExceededException("Rate limit exceeded"));

        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"bad message\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));

        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"spam\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void askEndpointReturnsGroundedAnswer() throws Exception {
        when(askMatchService.answerQuestion("demo", "Who is the top scorer?"))
                .thenReturn(new AskResponse("Virat Kohli is the top scorer with 24 runs.", true, "gemini+mysql"));

        mockMvc.perform(post("/api/matches/demo/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Who is the top scorer?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Virat Kohli is the top scorer with 24 runs."));
    }
}

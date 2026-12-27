package com.krikbuzz;

import com.krikbuzz.ai.CommentaryService;
import com.krikbuzz.ai.GeminiClient;
import com.krikbuzz.dto.AuthResponse;
import com.krikbuzz.dto.LoginRequest;
import com.krikbuzz.dto.SignupRequest;
import com.krikbuzz.dto.SimulateResponse;
import com.krikbuzz.entity.*;
import com.krikbuzz.exception.ConflictException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.security.CustomUserDetails;
import com.krikbuzz.security.JwtService;
import com.krikbuzz.service.AuthService;
import com.krikbuzz.simulator.BallPersistenceService;
import com.krikbuzz.simulator.MatchSimulatorService;
import com.krikbuzz.websocket.WebSocketEventPublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthAndSimulatorTest {

    @Test
    void signupHashesPasswordWithBcryptAssignsFanRoleAndRejectsDuplicates() {
        UserRepository userRepo = mock(UserRepository.class);
        AuthenticationManager authManager = mock(AuthenticationManager.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService("test-secret-key-that-is-longer-than-32-bytes!", 3600000L);

        when(userRepo.existsByEmailIgnoreCase("fan@example.com")).thenReturn(false).thenReturn(true);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        when(userRepo.save(userCaptor.capture())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(5L);
            return u;
        });

        AuthService authService = new AuthService(userRepo, encoder, jwtService, authManager);
        AuthResponse res = authService.signup(new SignupRequest("fan@example.com", "Fan@12345", "Test Fan"));

        User saved = userCaptor.getValue();
        assertThat(saved.getPasswordHash()).isNotEqualTo("Fan@12345");
        assertThat(encoder.matches("Fan@12345", saved.getPasswordHash())).isTrue();
        assertThat(res.token()).isNotBlank();
        assertThat(jwtService.isTokenValid(res.token())).isTrue();
        assertThat(jwtService.extractEmail(res.token())).isEqualTo("fan@example.com");
        assertThat(jwtService.extractAllClaims(res.token()).get("role", String.class)).isEqualTo("FAN");
        assertThat(res.user().role()).isEqualTo(Role.FAN);
        assertThat(res.user().name()).isEqualTo("Test Fan");

        // Duplicate email (even uppercase) must be rejected
        assertThatThrownBy(() -> authService.signup(new SignupRequest("FAN@EXAMPLE.COM", "Fan@12345", "Duplicate Fan")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginIssuesValidJwtAndJwtServiceRejectsTamperedAndExpiredTokens() {
        UserRepository userRepo = mock(UserRepository.class);
        AuthenticationManager authManager = mock(AuthenticationManager.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService("test-secret-key-that-is-longer-than-32-bytes!", 3600000L);

        User fan = new User("fan@example.com", encoder.encode("Fan@12345"), "Test Fan", Role.FAN);
        fan.setId(12L);
        User admin = new User("admin@example.com", encoder.encode("Admin@12345"), "Admin", Role.ADMIN);
        admin.setId(1L);

        when(userRepo.findByEmailIgnoreCase("fan@example.com")).thenReturn(Optional.of(fan));
        when(authManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken("fan@example.com", null));

        AuthService authService = new AuthService(userRepo, encoder, jwtService, authManager);
        AuthResponse loginRes = authService.login(new LoginRequest("fan@example.com", "Fan@12345"));

        assertThat(loginRes.token()).isNotBlank();
        assertThat(loginRes.user().email()).isEqualTo("fan@example.com");
        assertThat(loginRes.user().role()).isEqualTo(Role.FAN);
        assertThat(jwtService.isTokenValid(loginRes.token())).isTrue();

        // Tampered token rejected
        assertThat(jwtService.isTokenValid(loginRes.token() + "x")).isFalse();
        assertThat(jwtService.isTokenValid("invalid.jwt.token")).isFalse();

        // Expired token rejected
        JwtService expiredJwtService = new JwtService("test-secret-key-that-is-longer-than-32-bytes!", -1000L);
        String expiredToken = expiredJwtService.generateToken(fan);
        assertThat(jwtService.isTokenValid(expiredToken)).isFalse();

        // Authorities reflect exact role
        CustomUserDetails fanDetails = new CustomUserDetails(fan);
        CustomUserDetails adminDetails = new CustomUserDetails(admin);
        assertThat(fanDetails.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_FAN");
        assertThat(adminDetails.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void simulatorPreventsDuplicateLoopsAndCommentaryPersistsAndPublishes() {
        BallPersistenceService bps = mock(BallPersistenceService.class);
        WebSocketEventPublisher publisher = mock(WebSocketEventPublisher.class);
        CommentaryService commentary = mock(CommentaryService.class);
        MatchRepository matchRepo = mock(MatchRepository.class);

        Match demo = new Match("demo", "IND vs AUS", "India", "Australia", "Mumbai", 20);
        demo.setLastSeq(4);
        when(matchRepo.findById("demo")).thenReturn(Optional.of(demo));

        MatchSimulatorService simulator = new MatchSimulatorService(bps, publisher, commentary, matchRepo, "demo", true, false);

        SimulateResponse firstStart = simulator.start("demo");
        assertThat(firstStart.simulatorRunning()).isTrue();
        assertThat(firstStart.alreadyRunning()).isFalse();

        SimulateResponse duplicateStart = simulator.start("demo");
        assertThat(duplicateStart.simulatorRunning()).isTrue();
        assertThat(duplicateStart.alreadyRunning()).isTrue();

        SimulateResponse stopped = simulator.stop("demo");
        assertThat(stopped.simulatorRunning()).isFalse();

        // Commentary fallback uses actual ball facts and saves + publishes asynchronously
        BallRepository ballRepo = mock(BallRepository.class);
        GeminiClient gemini = mock(GeminiClient.class);
        when(gemini.isConfigured()).thenReturn(false);

        Ball b = new Ball();
        b.setId(9L);
        b.setMatch(demo);
        b.setSeq(4);
        b.setOverNumber(1);
        b.setBallInOver(4);
        b.setBatsman("Virat Kohli");
        b.setBowler("Pat Cummins");
        b.setRunsOffBat(4);
        b.setTotalRuns(4);
        b.setExtraType(ExtraType.NONE);
        b.setScoreRuns(18);
        b.setScoreWickets(0);
        b.setScoreOvers("0.4");

        when(ballRepo.findByIdWithMatch(9L)).thenReturn(Optional.of(b));
        when(ballRepo.save(any(Ball.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentaryService realCommentary = new CommentaryService(gemini, ballRepo, publisher);
        realCommentary.generateCommentaryAsync(9L);

        assertThat(b.getCommentary()).contains("Virat Kohli").contains("Pat Cummins").contains("FOUR");
        verify(ballRepo).save(b);
        verify(publisher).publishCommentary("demo", 4, b.getCommentary());
    }
}

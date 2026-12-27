package com.krikbuzz.controller;

import com.krikbuzz.dto.SimulateRequest;
import com.krikbuzz.dto.SimulateResponse;
import com.krikbuzz.exception.ResourceNotFoundException;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.simulator.MatchSimulatorService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}/simulate")
public class AdminSimulatorController {

    private final MatchSimulatorService simulatorService;
    private final MatchRepository matchRepository;

    public AdminSimulatorController(MatchSimulatorService simulatorService, MatchRepository matchRepository) {
        this.simulatorService = simulatorService;
        this.matchRepository = matchRepository;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SimulateResponse> controlSimulator(
            @PathVariable("id") String matchId,
            @RequestBody(required = false) SimulateRequest request
    ) {
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }

        String action = (request != null && request.action() != null && !request.action().isBlank())
                ? request.action().trim().toLowerCase()
                : "start";

        SimulateResponse response = switch (action) {
            case "stop", "pause" -> simulatorService.stop(matchId);
            case "step", "next" -> simulatorService.step(matchId);
            case "reset" -> simulatorService.reset(matchId);
            default -> simulatorService.start(matchId);
        };
        return ResponseEntity.ok(response);
    }

    @GetMapping("/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SimulateResponse> getStatus(@PathVariable("id") String matchId) {
        int lastSeq = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId))
                .getLastSeq();
        return ResponseEntity.ok(new SimulateResponse(
                matchId,
                simulatorService.isRunning(),
                simulatorService.isRunning(),
                "status",
                lastSeq,
                simulatorService.isRunning() ? "Simulator is active." : "Simulator is paused."
        ));
    }
}

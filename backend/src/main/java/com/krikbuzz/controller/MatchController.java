package com.krikbuzz.controller;

import com.krikbuzz.dto.BallsResponse;
import com.krikbuzz.dto.MatchSummaryDto;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.simulator.MatchSimulatorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;
    private final MatchSimulatorService simulatorService;

    public MatchController(MatchService matchService, MatchSimulatorService simulatorService) {
        this.matchService = matchService;
        this.simulatorService = simulatorService;
    }

    @GetMapping
    public ResponseEntity<List<MatchSummaryDto>> listMatches() {
        return ResponseEntity.ok(matchService.getAllMatches(simulatorService.isRunning()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatchSummaryDto> getMatch(@PathVariable String id) {
        boolean running = simulatorService.isRunning() && id.equals(simulatorService.getDemoMatchId());
        return ResponseEntity.ok(matchService.getMatchById(id, running));
    }

    @GetMapping("/{id}/balls")
    public ResponseEntity<BallsResponse> getBallsSince(
            @PathVariable String id,
            @RequestParam(name = "since", defaultValue = "0") int since
    ) {
        return ResponseEntity.ok(matchService.getBallsSince(id, since));
    }
}

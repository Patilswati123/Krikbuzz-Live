package com.krikbuzz.controller;

import com.krikbuzz.dto.PredictionDto;
import com.krikbuzz.dto.PredictionRequest;
import com.krikbuzz.security.CustomUserDetails;
import com.krikbuzz.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}/predictions")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping
    public ResponseEntity<PredictionDto> submitPrediction(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody PredictionRequest request
    ) {
        PredictionDto created = predictionService.submitPrediction(matchId, userDetails.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/me")
    public ResponseEntity<List<PredictionDto>> getMyPredictions(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.ok(predictionService.getUserPredictions(matchId, userDetails.getId()));
    }
}

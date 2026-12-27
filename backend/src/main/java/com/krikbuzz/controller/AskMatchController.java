package com.krikbuzz.controller;

import com.krikbuzz.ai.AskMatchService;
import com.krikbuzz.dto.AskRequest;
import com.krikbuzz.dto.AskResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}/ask")
public class AskMatchController {

    private final AskMatchService askMatchService;

    public AskMatchController(AskMatchService askMatchService) {
        this.askMatchService = askMatchService;
    }

    @PostMapping
    public ResponseEntity<AskResponse> askMatch(
            @PathVariable("id") String matchId,
            @Valid @RequestBody AskRequest request
    ) {
        return ResponseEntity.ok(askMatchService.answerQuestion(matchId, request.question()));
    }
}

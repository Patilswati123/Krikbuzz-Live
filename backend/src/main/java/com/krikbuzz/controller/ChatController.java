package com.krikbuzz.controller;

import com.krikbuzz.dto.ChatMessageDto;
import com.krikbuzz.dto.ChatRequest;
import com.krikbuzz.security.CustomUserDetails;
import com.krikbuzz.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping
    public ResponseEntity<List<ChatMessageDto>> getMessages(
            @PathVariable("id") String matchId,
            @RequestParam(name = "limit", defaultValue = "50") int limit
    ) {
        return ResponseEntity.ok(chatService.getRecentMessages(matchId, limit));
    }

    @PostMapping
    public ResponseEntity<ChatMessageDto> sendMessage(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody ChatRequest request
    ) {
        ChatMessageDto saved = chatService.postMessage(matchId, userDetails.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}

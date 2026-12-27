package com.krikbuzz.dto;

import com.krikbuzz.entity.ChatMessage;
import java.time.Instant;

public record ChatMessageDto(
        Long id,
        String matchId,
        Long userId,
        String senderName,
        String text,
        Instant createdAt
) {
    public static ChatMessageDto from(ChatMessage msg) {
        return new ChatMessageDto(
                msg.getId(),
                msg.getMatch().getId(),
                msg.getUser().getId(),
                msg.getSenderName(),
                msg.getText(),
                msg.getCreatedAt()
        );
    }
}

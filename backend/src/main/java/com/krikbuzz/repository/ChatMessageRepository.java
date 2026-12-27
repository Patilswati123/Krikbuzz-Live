package com.krikbuzz.repository;

import com.krikbuzz.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findByMatchIdAndBlockedFalseOrderByCreatedAtDesc(String matchId, Pageable pageable);

    void deleteByMatchId(String matchId);
}

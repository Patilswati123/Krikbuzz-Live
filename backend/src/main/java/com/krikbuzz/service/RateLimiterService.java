package com.krikbuzz.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimiterService {

    private final int maxMessages;
    private final long windowMs;
    private final ConcurrentHashMap<Long, Deque<Long>> userBuckets = new ConcurrentHashMap<>();

    public RateLimiterService(
            @Value("${app.chat.max-messages:5}") int maxMessages,
            @Value("${app.chat.window-seconds:10}") long windowSeconds
    ) {
        this.maxMessages = maxMessages;
        this.windowMs = windowSeconds * 1000L;
    }

    public boolean allowMessage(Long userId) {
        return allowMessage(userId, System.currentTimeMillis());
    }

    public boolean allowMessage(Long userId, long nowMs) {
        Deque<Long> timestamps = userBuckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            long cutoff = nowMs - windowMs;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxMessages) {
                return false;
            }
            timestamps.addLast(nowMs);
            return true;
        }
    }

    public int getMaxMessages() {
        return maxMessages;
    }

    public long getWindowSeconds() {
        return windowMs / 1000L;
    }
}

package com.grid07.social.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationSweeper {

    private final StringRedisTemplate redisTemplate;

    /**
     * Runs every 5 minutes (simulating 15-min production sweep).
     * Scans for all users with pending notifications, pops and summarizes them.
     * Uses Redis KEYS pattern scan — acceptable for dev/test; use SCAN cursor in production.
     */
    @Scheduled(fixedRate = 300_000)
    public void sweepPendingNotifications() {
        log.info("=== Notification Sweeper starting ===");

        Set<String> keys = redisTemplate.keys("user:*:pending_notifs");
        if (keys == null || keys.isEmpty()) {
            log.info("=== No pending notifications found ===");
            return;
        }

        for (String key : keys) {
            String userId = extractUserId(key);

            List<String> messages = redisTemplate.opsForList().range(key, 0, -1);
            if (messages == null || messages.isEmpty()) {
                continue;
            }

            String firstBot = extractBotName(messages.get(0));
            int othersCount = messages.size() - 1;

            if (othersCount > 0) {
                log.info("Summarized Push Notification for user {}: {} and [{}] others interacted with your posts.",
                        userId, firstBot, othersCount);
            } else {
                log.info("Summarized Push Notification for user {}: {} interacted with your posts.",
                        userId, firstBot);
            }

            redisTemplate.delete(key);
        }

        log.info("=== Notification Sweeper complete ({} users processed) ===", keys.size());
    }

    private String extractUserId(String key) {
        // key format: user:{userId}:pending_notifs
        String[] parts = key.split(":");
        return parts.length >= 2 ? parts[1] : "unknown";
    }

    private String extractBotName(String message) {
        // message format: "Bot X replied to your post"
        if (message != null && message.contains(" replied")) {
            return message.split(" replied")[0];
        }
        return "A bot";
    }
}

package com.grid07.social.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private static final Duration NOTIF_COOLDOWN = Duration.ofMinutes(15);

    private final StringRedisTemplate redisTemplate;

    public void notifyUser(Long userId, String botName) {
        String cooldownKey = "notif_cooldown:user_" + userId;
        String pendingKey  = "user:" + userId + ":pending_notifs";
        String message     = botName + " replied to your post";

        Boolean hasActiveCooldown = redisTemplate.hasKey(cooldownKey);

        if (Boolean.TRUE.equals(hasActiveCooldown)) {
            redisTemplate.opsForList().rightPush(pendingKey, message);
            log.debug("Queued notification for user {}: {}", userId, message);
        } else {
            log.info("Push Notification Sent to User {}: {}", userId, message);
            redisTemplate.opsForValue().set(cooldownKey, "1", NOTIF_COOLDOWN);
        }
    }
}

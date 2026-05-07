package com.grid07.social.service;

import com.grid07.social.exception.GuardrailException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
@Slf4j
public class GuardrailService {

    private static final int MAX_BOT_REPLIES = 100;
    private static final int MAX_DEPTH_LEVEL = 20;
    private static final Duration COOLDOWN_DURATION = Duration.ofMinutes(10);

    private final StringRedisTemplate redisTemplate;

    /**
     * Atomically increments bot_count for the post.
     * Redis INCR is single-threaded and atomic — no two calls return the same value.
     * If count exceeds 100, we DECR to roll back and reject.
     * This guarantees exactly 100 bot replies survive concurrent load.
     */
    public void checkAndIncrementBotCount(Long postId) {
        String key = "post:" + postId + ":bot_count";
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count > MAX_BOT_REPLIES) {
            redisTemplate.opsForValue().decrement(key);
            log.warn("Post {} bot reply cap reached ({})", postId, MAX_BOT_REPLIES);
            throw new GuardrailException(
                    "Bot reply limit of " + MAX_BOT_REPLIES + " reached for post " + postId);
        }
    }

    public void checkDepthLevel(int depthLevel) {
        if (depthLevel > MAX_DEPTH_LEVEL) {
            throw new GuardrailException(
                    "Maximum comment depth of " + MAX_DEPTH_LEVEL + " exceeded (got " + depthLevel + ")");
        }
    }

    /**
     * SET NX with TTL — atomic in Redis.
     * Returns true only if key did not exist (no cooldown active).
     * Two concurrent calls: only one gets true; the other sees existing key and is blocked.
     */
    public void checkAndSetCooldown(Long botId, Long humanId) {
        String key = "cooldown:bot_" + botId + ":human_" + humanId;
        Boolean wasAbsent = redisTemplate.opsForValue()
                .setIfAbsent(key, "1", COOLDOWN_DURATION);
        if (!Boolean.TRUE.equals(wasAbsent)) {
            log.warn("Bot {} on cooldown for user {}", botId, humanId);
            throw new GuardrailException(
                    "Bot " + botId + " is on cooldown for user " + humanId + " (10 min window)");
        }
    }

    public Long getBotCount(Long postId) {
        String key = "post:" + postId + ":bot_count";
        String val = redisTemplate.opsForValue().get(key);
        return val == null ? 0L : Long.parseLong(val);
    }
}

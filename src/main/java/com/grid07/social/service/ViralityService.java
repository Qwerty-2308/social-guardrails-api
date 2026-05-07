package com.grid07.social.service;

import com.grid07.social.enums.InteractionType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ViralityService {

    private final StringRedisTemplate redisTemplate;

    public void updateScore(Long postId, InteractionType type) {
        String key = "post:" + postId + ":virality_score";
        Long newScore = redisTemplate.opsForValue().increment(key, type.getPoints());
        log.info("Post {} virality score updated by {} ({}) -> total: {}",
                postId, type.getPoints(), type.name(), newScore);
    }

    public Long getScore(Long postId) {
        String key = "post:" + postId + ":virality_score";
        String val = redisTemplate.opsForValue().get(key);
        return val == null ? 0L : Long.parseLong(val);
    }
}

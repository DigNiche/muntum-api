package com.digniche.muntum.global.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Refresh 토큰 관리 서비스
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final StringRedisTemplate redisTemplate;
    private static final String PREFIX = "refresh:";
    // TokenIssuer가 토큰을 발급할 때 사용자별 리프레시 토큰을 Redis에 저장한다.
    public void save(UUID userId, String refreshToken, long refreshTokenExpirationTime) {
        redisTemplate.opsForValue()
                .set(PREFIX + userId, refreshToken, refreshTokenExpirationTime, TimeUnit.MILLISECONDS);
    }

    // 조회: 재발급 요청 시 Redis에 저장된 토큰과 비교 : null인 경우 Redis에 토큰 없는=로그아웃 또는 만료된 상태
    public String get(UUID userId) {
        return redisTemplate.opsForValue().get(PREFIX + userId);
    }

    // 삭제: 로그아웃 / Token Rotation 시
    public void delete(UUID userId) {
        redisTemplate.delete(PREFIX + userId);
    }
}